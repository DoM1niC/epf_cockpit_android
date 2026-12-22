// broadcast.js — /ws/live handler. Browsers subscribe here; we forward
// telemetry / state / trip_* messages from the ingest side.
// Also tracks a tiny in-memory "last state" for new connections and for /api/state.

import { WebSocketServer } from 'ws';
import { keepAlive } from './heartbeat.js';

// Browser schicken hier nichts — ein kleines Limit reicht.
const wss = new WebSocketServer({ noServer: true, maxPayload: 1024 });
keepAlive(wss);

// Obergrenze für gleichzeitige Zuschauer und für ungesendete Daten je Client.
const MAX_CLIENTS = 200;
const MAX_BUFFERED = 1024 * 1024;

// Last known state from the Android app (or null if nothing seen yet).
let lastState = {
  type: 'state',
  connected: false,
  authenticated: false,
  scooterName: null
};

// Last telemetry frame — handy for /api/state and for new browser clients
// so the dashboard tiles aren't blank for the first second after page load.
let lastTelemetry = null;

export function getSnapshot() {
  return {
    state: lastState,
    telemetry: lastTelemetry
  };
}

export function setLastState(stateFrame) {
  lastState = {
    type: 'state',
    connected: !!stateFrame.connected,
    authenticated: !!stateFrame.authenticated,
    scooterName: stateFrame.scooterName ?? null
  };
}

export function setLastTelemetry(telemetryFrame) {
  lastTelemetry = telemetryFrame;
}

export function broadcast(frame) {
  const json = JSON.stringify(frame);
  for (const client of wss.clients) {
    if (client.readyState !== 1 /* OPEN */) continue;
    // Hängender Client: trennen statt unbegrenzt puffern, er verbindet neu.
    if (client.bufferedAmount > MAX_BUFFERED) { client.terminate(); continue; }
    try { client.send(json); } catch { /* ignore broken pipe */ }
  }
}

wss.on('connection', (ws) => {
  // Ohne eigenen Listener wird ein kaputter Frame zur uncaughtException und
  // beendet den Prozess.
  ws.on('error', () => { /* ws schließt den Socket selbst */ });
  if (wss.clients.size > MAX_CLIENTS) {
    ws.close(1013, 'too many clients');
    return;
  }

  // Send a snapshot so the new client gets a usable view immediately.
  try {
    ws.send(JSON.stringify(lastState));
    if (lastTelemetry) ws.send(JSON.stringify(lastTelemetry));
  } catch { /* socket may already be closing */ }

  // Browser → server frames are not expected; drop them quietly.
  ws.on('message', () => { /* no-op */ });
});

export const liveWss = wss;
