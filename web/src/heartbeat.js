// heartbeat.js — erkennt tote WebSockets.
//
// Fällt ein Handy ins Funkloch, kommt nie ein `close`: die Verbindung bliebe
// bis zum TCP-Timeout (Stunden) "offen" und das Dashboard zeigte weiter einen
// verbundenen Scooter. Ping alle 30 s; wer bis zum nächsten Ping nicht
// geantwortet hat, wird getrennt. Browser und OkHttp antworten von selbst.

const INTERVAL_MS = 30_000;

export function keepAlive(wss, intervalMs = INTERVAL_MS) {
  const alive = new WeakSet();
  wss.on('connection', (ws) => {
    alive.add(ws);
    ws.on('pong', () => alive.add(ws));
  });
  const timer = setInterval(() => {
    for (const ws of wss.clients) {
      if (!alive.has(ws)) { ws.terminate(); continue; }
      alive.delete(ws);
      try { ws.ping(); } catch { /* socket schließt gerade */ }
    }
  }, intervalMs);
  timer.unref();
  wss.on('close', () => clearInterval(timer));
}
