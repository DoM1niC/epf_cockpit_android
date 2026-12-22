// Startet den echten Server als Kindprozess und prüft Zugriffsschutz und
// Robustheit von außen. Konfiguration wie in Produktion: INGEST_TOKEN gesetzt,
// Ansicht offen.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import net from 'node:net';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { fileURLToPath } from 'node:url';
import WebSocket from 'ws';

const root = fileURLToPath(new URL('..', import.meta.url));
const TOKEN = 'geheim-ingest';
let port, base, child;

// PORT=0: das Betriebssystem vergibt den Port, der Server meldet ihn. Vorher
// selbst einen freien Port zu suchen, kollidiert mit anderen Prozessen.
before(async () => {
  child = spawn(process.execPath, ['src/server.js'], {
    cwd: root,
    stdio: ['ignore', 'pipe', 'ignore'],
    env: { PATH: process.env.PATH, PORT: '0', BIND_ADDR: '127.0.0.1', DB_PATH: ':memory:', INGEST_TOKEN: TOKEN, VIEW_TOKEN: '' }
  });
  port = await new Promise((resolve, reject) => {
    let out = '';
    child.stdout.on('data', (d) => {
      const m = (out += d).match(/listening on http:\/\/127\.0\.0\.1:(\d+)/);
      if (m) resolve(Number(m[1]));
    });
    child.once('exit', (code) => reject(new Error(`Server beendet mit ${code}`)));
    setTimeout(() => reject(new Error('Server startet nicht')), 5000).unref();
  });
  base = `http://127.0.0.1:${port}`;
});

after(async () => {
  child.kill('SIGTERM');
  const [code] = child.exitCode != null ? [child.exitCode] : await once(child, 'exit');
  assert.equal(code, 0, 'sauberes Herunterfahren');
});

async function assertAlive() {
  await new Promise(r => setTimeout(r, 100));
  assert.equal(child.exitCode, null, 'Prozess läuft noch');
  assert.equal((await fetch(`${base}/healthz`)).status, 200);
}

/** Roher Upgrade-Request; liefert die Statuszeile. `frame` geht nach dem Handshake raus. */
function rawUpgrade(path, headers = '', frame = null) {
  return new Promise((resolve) => {
    let out = '';
    const s = net.connect(port, '127.0.0.1', () => s.write(
      `GET ${path} HTTP/1.1\r\nHost: x\r\nConnection: Upgrade\r\nUpgrade: websocket\r\n` +
      `Sec-WebSocket-Version: 13\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n${headers}\r\n`, 'latin1'));
    s.on('data', (d) => {
      out += d.toString('latin1');
      if (frame) { s.write(frame); frame = null; setTimeout(() => s.destroy(), 100); } else s.destroy();
    });
    s.on('error', () => {});
    s.on('close', () => resolve(out.split('\r\n')[0]));
  });
}

const putName = (headers = {}) => fetch(`${base}/api/scooter-name`, {
  method: 'PUT',
  headers: { 'content-type': 'application/json', ...headers },
  body: JSON.stringify({ address: 'AA:BB', name: 'Roller' })
});

test('scooter-name: offene Ansicht öffnet nicht den Schreibzugriff', async () => {
  assert.equal((await putName()).status, 401);
  assert.equal((await putName({ authorization: 'Bearer falsch' })).status, 401);
  assert.equal((await fetch(`${base}/api/scooter-name?address=AA:BB`)).status, 401);
  assert.equal((await putName({ authorization: `Bearer ${TOKEN}` })).status, 200);
});

test('Ingest: kaputte Tokens werden abgelehnt, ohne den Prozess zu beenden', async () => {
  assert.match(await rawUpgrade('/ws/ingest'), / 401 /);
  assert.match(await rawUpgrade('/ws/ingest', 'Cookie: epf_token=%\r\n'), / 401 /);
  // Gleiche Zeichen-, andere Byte-Länge als das echte Token.
  assert.match(await rawUpgrade('/ws/ingest', `Authorization: Bearer ${TOKEN.slice(0, -1)}\xe4\r\n`), / 401 /);
  assert.match(await rawUpgrade('/ws/gibtsnicht'), / 404 /);
  await assertAlive();
});

test('Live-WS: ungültiger oder zu großer Frame beendet nur die Verbindung', async () => {
  assert.match(await rawUpgrade('/ws/live', '', Buffer.from([0xff, 0xff, 0xff, 0xff])), / 101 /);
  const ws = new WebSocket(`ws://127.0.0.1:${port}/ws/live`);
  await once(ws, 'open');
  ws.send('x'.repeat(5000));
  const [code] = await once(ws, 'close');
  assert.equal(code, 1009);
  await assertAlive();
});

test('Ingest → Live: Telemetrie kommt beim Zuschauer an', async () => {
  const live = new WebSocket(`ws://127.0.0.1:${port}/ws/live`);
  const seen = [];
  live.on('message', (d) => seen.push(JSON.parse(d)));
  await once(live, 'open');
  const phone = new WebSocket(`ws://127.0.0.1:${port}/ws/ingest`, { headers: { authorization: `Bearer ${TOKEN}` } });
  await once(phone, 'open');
  phone.send(JSON.stringify({ type: 'telemetry', ts: Date.now(), speedKmh: 21 }));
  for (let i = 0; i < 40 && !seen.some(m => m.type === 'telemetry'); i++) await new Promise(r => setTimeout(r, 25));
  assert.equal(seen.find(m => m.type === 'telemetry')?.speedKmh, 21);
  phone.close(); live.close();
});

test('Fehlerantworten verraten keine Interna, Header sind gesetzt', async () => {
  const bad = await fetch(`${base}/api/trips/%E0%A4%A`);
  assert.equal(bad.status, 400);
  assert.deepEqual(await bad.json(), { error: 'bad_request' });
  assert.equal((await fetch(`${base}/api/gibtsnicht`)).status, 404);
  const page = await fetch(`${base}/`);
  assert.match(page.headers.get('content-security-policy'), /script-src 'self'/);
  assert.match(page.headers.get('x-robots-tag'), /noindex/);
});
