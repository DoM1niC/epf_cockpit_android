// server.js — Express 5 + ws bootstrap.

import 'dotenv/config';
import http from 'node:http';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import express from 'express';

import { api } from './routes.js';
import { scooterNames } from './scooter-names.js';
import { ingestWss } from './ingest.js';
import { liveWss } from './broadcast.js';
import { startMaintenance } from './maintenance.js';
import { db } from './db.js';
import {
  checkIngestAuth, checkViewAuth, requireView,
  ingestAuthEnabled, viewAuthEnabled
} from './auth.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const publicDir = path.resolve(__dirname, '..', 'public');

const PORT = Number.parseInt(process.env.PORT || '8787', 10); // 0 = freier Port (Tests)
const BIND = process.env.BIND_ADDR || '0.0.0.0';

const app = express();
app.disable('x-powered-by');

// Trust the first proxy hop so req.ip / X-Forwarded-* are honoured behind nginx.
app.set('trust proxy', 1);

// Sicherheits-Header. img-src nennt die Kachel-Server der Karten. Inline-Styles
// brauchen Leaflet/uPlot, Inline-Skripte gibt es keine. Fahrten und Standorte
// gehören in keine Suchmaschine, auch wenn die Ansicht ohne Token offen ist.
const CSP = [
  "default-src 'self'",
  "script-src 'self'",
  "style-src 'self' 'unsafe-inline'",
  "img-src 'self' data: https://tile.openstreetmap.org https://*.tile.opentopomap.org https://server.arcgisonline.com",
  "connect-src 'self' ws: wss:",
  "object-src 'none'",
  "base-uri 'none'",
  "form-action 'none'",
  "frame-ancestors 'self'"
].join('; ');
app.use((_req, res, next) => {
  res.set({
    'Content-Security-Policy': CSP,
    'X-Content-Type-Options': 'nosniff',
    'X-Robots-Tag': 'noindex, nofollow'
  });
  next();
});

// Static assets — built Tailwind output, vendor JS/CSS, custom JS.
// Intentionally NOT gated by VIEW_TOKEN — these contain no telemetry, and gating
// them would break the OBS Browser Source caching story. The data behind /api/*
// and /ws/live is what's protected.
//
// Cache-Strategie: eigene Assets (/dist, /css, /js) ohne max-age, nur ETag-
// Revalidation — der Browser sendet If-None-Match, Server antwortet mit 304
// wenn unverändert (kein Body, paar Bytes). Damit landen npm-run-build-
// Updates SOFORT beim nächsten Page-Load, ohne dass User Ctrl+F5 drücken
// muss. Mit dem alten max-age=1h hat selbst Ctrl+F5 in manchen Browsern
// (Firefox, OBS-CEF) die Asset-Revalidation übersprungen.
//
// /vendor (uPlot dist) bleibt mit langer TTL — das ist gepinnter
// Third-Party-Code, ändert sich nicht zwischen Builds.
const ownAssetOpts = { maxAge: 0, etag: true, lastModified: true };
app.use('/dist', express.static(path.join(publicDir, 'dist'),   ownAssetOpts));
app.use('/css',  express.static(path.join(publicDir, 'css'),    ownAssetOpts));
app.use('/js',   express.static(path.join(publicDir, 'js'),     ownAssetOpts));
app.use('/vendor', express.static(path.join(publicDir, 'vendor'), { maxAge: '7d', etag: true, immutable: true }));

// Health probe — public so uptime monitors / k8s / nginx upstream checks work
// without needing a token. Doesn't leak telemetry.
app.get('/healthz', (_req, res) => res.type('text/plain').send('ok'));

// Scooter-Anzeigename-Sync: eigener Mount VOR `/api/*` damit der eigene
// Auth-Pfad (INGEST_TOKEN ODER VIEW_TOKEN) den `requireView`-Block
// bypassen kann — das Smartphone kennt nur das INGEST_TOKEN.
app.use('/api/scooter-name', scooterNames);

// View-gated routes: JSON API + HTML pages.
app.use('/api', requireView, (_req, res, next) => {
  res.set('Cache-Control', 'no-store');
  next();
}, api);
app.use('/api', (_req, res) => res.status(404).json({ error: 'not_found' }));

// HTML-Pages bekommen explizit no-cache mit, damit User nach Server-Updates
// nicht mit ge-cachten Asset-Referenzen oder veralteten DOM-Strukturen
// hängenbleibt. Die HTML-Files sind winzig, Re-Fetch kostet quasi nichts.
function sendHtmlNoCache(filePath) {
  return (_req, res) => {
    res.setHeader('Cache-Control', 'no-cache, must-revalidate');
    res.sendFile(filePath);
  };
}
app.get('/',        requireView, sendHtmlNoCache(path.join(publicDir, 'dashboard.html')));
app.get('/obs',     requireView, sendHtmlNoCache(path.join(publicDir, 'obs.html')));
app.get('/history', requireView, sendHtmlNoCache(path.join(publicDir, 'history.html')));

// Fehler (kaputtes JSON, ungültige %-Kodierung, DB-Fehler) knapp beantworten —
// der Express-Default schickt sonst Stacktraces samt Pfaden an den Client.
app.use((err, _req, res, _next) => {
  const status = err.status >= 400 && err.status < 500 ? err.status : 500;
  if (status === 500) console.error('[http]', err);
  if (res.headersSent) { res.destroy(); return; }
  res.status(status).json({ error: status === 500 ? 'internal_error' : 'bad_request' });
});

const server = http.createServer(app);

function rejectUpgrade(socket, status) {
  socket.end(`HTTP/1.1 ${status}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n`);
}

// Route WebSocket upgrades to the matching WSS, gated by the right token.
server.on('upgrade', (req, socket, head) => {
  // Bricht der Client während des Handshakes ab (ECONNRESET), hört sonst
  // niemand auf 'error' und der Prozess stirbt.
  const onSocketError = () => socket.destroy();
  socket.on('error', onSocketError);
  let pathname;
  try {
    pathname = new URL(req.url, 'http://placeholder').pathname;
  } catch {
    socket.destroy();
    return;
  }
  const target = pathname === '/ws/ingest' ? { wss: ingestWss, allowed: checkIngestAuth }
    : pathname === '/ws/live' ? { wss: liveWss, allowed: checkViewAuth }
    : null;
  if (!target) { rejectUpgrade(socket, '404 Not Found'); return; }
  if (!target.allowed(req)) { rejectUpgrade(socket, '401 Unauthorized'); return; }
  target.wss.handleUpgrade(req, socket, head, (ws) => {
    socket.off('error', onSocketError); // ab hier meldet ws die Fehler
    target.wss.emit('connection', ws, req);
  });
});

server.listen(PORT, BIND, () => {
  console.log(`[epf-cockpit-web] listening on http://${BIND}:${server.address().port}`);
  console.log(`  ingest auth: ${ingestAuthEnabled ? 'ON (INGEST_TOKEN set)' : 'OFF (open)'}`);
  console.log(`  view auth:   ${viewAuthEnabled   ? 'ON (VIEW_TOKEN set)'   : 'OFF (open)'}`);
  startMaintenance();
});

// Graceful shutdown. Offene WebSockets hielten server.close() sonst bis zum
// Notausstieg auf; db.close() schreibt die WAL-Datei in die Datenbank zurück.
let stopping = false;
function shutdown(sig) {
  if (stopping) return;
  stopping = true;
  console.log(`[epf-cockpit-web] ${sig} received, shutting down`);
  const finish = () => {
    try { db.close(); } catch (err) { console.warn('[shutdown] db.close failed:', err.message); }
    process.exit(0);
  };
  server.close(finish);
  for (const wss of [ingestWss, liveWss]) {
    for (const ws of wss.clients) ws.terminate();
    wss.close();
  }
  server.closeIdleConnections();
  setTimeout(finish, 2000).unref();
}
for (const sig of ['SIGINT', 'SIGTERM']) process.on(sig, () => shutdown(sig));
