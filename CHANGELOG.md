# Changelog

Alle nennenswerten Änderungen an EPF Cockpit (App + Web-Dashboard).
Neueste Einträge oben.

## 2026-12-22

### Web-Dashboard

- **Straßenkarten laden wieder.** OpenStreetMap lehnt Anfragen ohne Herkunft ab,
  und genau die hat der Webserver unterdrückt.
- **Der Server ließ sich ohne Anmeldung zum Absturz bringen**: über ein kaputtes
  Cookie, bestimmte Tokens und ungültige WebSocket-Daten. Alle drei Wege sind zu.
- Scooter-Namen konnte jeder ändern, wenn nur der App-Token gesetzt war. Jetzt
  braucht es dafür einen gültigen Token.
- Langsame oder abgerissene Zuschauer werden getrennt, statt den Speicher zu
  füllen; Tage mit Zeitumstellung werden im Verlauf richtig gefiltert.
- Läuft mit Node 26 unter einem eigenen Benutzer statt als root.

### Behoben

- **Parken und Modus waren über Kachel und Widget auch während der Fahrt
  schaltbar.** Jetzt gilt dort dieselbe Sperre wie im Dashboard (über 1 km/h),
  geprüft beim Senden des Befehls.
- Ein Tipp auf *Modus* im getrennten Widget entsperrte den Roller nach dem
  Verbinden. Ist er geparkt, bleibt er es; der neue Modus gilt ab dem nächsten
  Entsperren.
- **App wegwischen verwarf die laufende Fahrt.** Der Prozess endete, bevor die
  Fahrt gespeichert war; der nächste Start räumte sie dann als Karteileiche weg.
  Jetzt wird sie vor dem Beenden abgeschlossen.
- **Akku leer, Absturz oder Neustart während der Fahrt** kosten nicht mehr die
  ganze Fahrt: alle 30 s wird ein Zwischenstand gesichert und beim nächsten
  Start abgeschlossen (und an den Server nachgereicht).
- *Fahrten → Alle löschen* fragt jetzt nach und lässt die laufende Fahrt in Ruhe
  — bisher ging sie mit verloren.
- **GPS-Route fehlte, wenn die Standortverfolgung erst während der Verbindung
  eingeschaltet wurde**: die Aufzeichnung startete nach dem Erteilen der
  Berechtigung nicht, und im Hintergrund lieferte Android keine Positionen.
- Eine Fahrt geht nicht mehr ohne Route an den Server, wenn die Wegpunkte beim
  Senden nicht geladen werden konnten.
- Parken und Modus sind im Dashboard gesperrt, solange die Verbindung fehlt. Ein
  Tippen erreichte den Roller nicht, die App merkte sich den Zustand aber —
  nach dem Wiederverbinden stimmte die Anzeige nicht mit dem Roller überein.
- Absturz beim automatischen Verbinden, wenn Android den Bluetooth-Scan ablehnte
  (z. B. Bluetooth im selben Moment ausgeschaltet).
- Beim automatischen Verbinden über den Namen konnte die App die gerade
  aufgebaute Verbindung selbst wieder trennen.
- *PIN ändern* ohne Verbindung überschrieb die gespeicherte PIN, obwohl der
  Roller nichts davon erfuhr — das nächste Auto-Verbinden scheiterte.
- Das Home-Widget blieb nach dem Wegwischen der App auf „Sperren“ stehen.

### Geändert

- Widget und Kacheln werden nur noch bei Zustandsänderungen aktualisiert statt
  mit jedem Telemetrie-Frame, und das Bluetooth-Protokoll schreibt im
  Normalbetrieb keine Hex-Dumps mehr ins Log — weniger Rechenarbeit und Akku.
- Die PIN erscheint nicht mehr im Geräte-Log.
- **Material 3 Expressive**: Modus, Darstellung und Dashboard-Layout als Pillen,
  neue Ladeanzeige, Knöpfe verformen sich beim Drücken. Der Tachobogen schwingt
  nicht mehr über den Messwert hinaus.

## 2026-11-14

### Neu in der App

- **Schnellzugriff-Kachel „E-Scooter Licht“** — schaltet das Frontlicht direkt
  aus den Schnelleinstellungen, wie die Kachel zum Entsperren. Geparkt ist sie
  ausgegraut (dort lässt sich das Licht nicht schalten), getrennt verbindet ein
  Tipp. Einmalig in den Schnelleinstellungen über „Bearbeiten“ hinzufügen.
- **Das Licht merkt sich seinen Zustand.** War das Frontlicht an, als du
  geparkt hast, die Verbindung abriss oder der Roller ausgeschaltet wurde, geht
  es beim Entsperren bzw. Wiederverbinden von selbst wieder an. Der Merker ist
  dauerhaft gespeichert (übersteht auch einen App-Neustart) und gilt 12
  Stunden — abends geparkt heißt nicht Licht am nächsten Morgen.
- **Die Option „Licht beim Entsperren einschalten“ entfällt** — der Merker
  ersetzt sie. Wer immer mit Licht fahren will, schaltet es einmal ein.
- **Park-Zustand wird jetzt richtig erkannt.** Im Stand-Stop-Modus zeigte die
  App nach dem Verbinden oder einem App-Neustart „geparkt“, obwohl der Roller
  entsperrt war — das bisher ausgewertete Status-Bit sieht in beiden Fällen
  gleich aus. Ein weiteres Bit im Statuswort (Bit 11, live am Pulse Plus
  mitgeschnitten) meldet „entsperrt“ eindeutig; die App liest den Zustand beim
  Verbinden jetzt daraus.

### Entfernt

- **Motor-Temperatur** aus App und Web-Dashboard: der Pulse Plus sendet in
  diesem Feld konstant 22 °C, also keinen echten Messwert — die originale
  EPF-App zeigt die Motor-Temperatur ebenfalls nicht an. Die
  Controller-Temperatur bleibt.

### Behoben

- **Licht ging beim Entsperren kurz an und sofort wieder aus**, wenn man kurz
  nach dem Parken entsperrte: ein noch „geparktes“ Telemetrie-Frame kippte den
  Licht-Zustand zwischen den drei Sendeversuchen des Entsperr-Befehls.
- **GPS-Route fehlte im Stand-Stop-Modus.** Die Standort-Aufzeichnung hielt
  eine Fahrt im Stand-Stop-Modus für „geparkt“ (mehrdeutiges Status-Bit) und
  speicherte keine Wegpunkte. Sie richtet sich jetzt nach dem echten
  Park-Zustand.
- **Live-Wegpunkte wurden vom Server verworfen**, bis die Fahrt zu Ende war.
  Die App meldet eine Fahrt jetzt beim Losrollen an (`trip_start`); Telemetrie
  und Wegpunkte werden ihr sofort zugeordnet.
- **Web-Dashboard sprang auf „offline“**, wenn das Handy das Netz wechselte
  (WLAN → Mobilfunk) und die alte Verbindung erst nach der neuen abbrach.
- App: Ein verspätet schließender WebSocket hat die frische Verbindung nicht
  mehr mit abgeräumt (unnötiger Reconnect).
- App: Ein Trennen genau beim ersten Telemetrie-Frame konnte eine verwaiste
  Fahrt hinterlassen.
- *Einstellungen → Höchstgeschwindigkeit senden* verlangt jetzt wirklich
  „geparkt“ — bisher reichte entsperrt im Stand-Stop-Modus.

### Geändert

- **Fahrten = Fahren, nicht Verbindungsdauer.** Eine Fahrt beginnt mit dem
  ersten Rollen und endet mit dem letzten. Standzeit vor und nach der Fahrt
  zählt weder in die Dauer noch in die Ø-Geschwindigkeit (die jetzt nur über
  die Bewegungszeit gemittelt wird). Wegpunkte aus der Standzeit werden
  verworfen.
- **Ein kurzer Bluetooth-Abriss teilt die Fahrt nicht mehr.** Sie bleibt bis
  zu 90 s offen; in der Lücke wird weder Energie noch Fahrzeit erfunden.
- Ein Zurücksetzen der Tageskilometer mitten in der Fahrt verliert keine
  Strecke mehr.
- **Fahrten werden nur noch einmal zum Server geschickt.** Der Server
  quittiert jede Fahrt (`trip_ack`); bisher ging bei jedem Verbindungsaufbau
  die komplette Historie samt aller Wegpunkte erneut raus. Nach diesem Update
  wird die Historie einmalig komplett nachgeliefert.
- **Weniger Daten im Stand:** Telemetrie geht in Fahrt weiter mit 5 Hz zum
  Server, im Stand nur noch mit 1 Hz.
- **Server räumt auf:** Telemetrie, die zu keiner Fahrt gehört, wird nach
  30 Tagen gelöscht (`TELEMETRY_RETENTION_DAYS`, `0` = nie). Telemetrie von
  Fahrten bleibt dauerhaft.
- App: weniger Rechenarbeit pro Telemetrie-Frame (kein Hex-Dump/Log-Format
  mehr im Normalbetrieb).
- `versionCode` ergibt sich aus der Anzahl der Commits.

### Intern

- Heartbeat (`HeartbeatController`) und Fehlertexte (`BleErrors`) aus dem
  `BleRepository` herausgelöst.
- Neue Tests: Telemetrie-Decoder, Fahrt-Aufzeichnung, Fehlertexte (App);
  Trip-Lebenszyklus, Retention, Downsampling (Server, `npm test`). Die
  App-Tests laufen im Nightly vor dem Release-Build.

## 2026-11-13

### Neu in der App

- **Frontlicht schalten** — neuer Schalter „Licht“ im Dashboard. Der Zustand
  wird live vom Roller gelesen, die Anzeige stimmt also auch, wenn das Licht am
  Roller selbst geschaltet wird. Bedienbar, solange der Roller entsperrt ist
  und steht (wie die übrigen Schalter während der Fahrt gesperrt).
- **Licht beim Entsperren einschalten** — neue Option unter
  *Einstellungen → Roller*, standardmäßig **aus**. Ist sie aktiv, geht das
  Frontlicht automatisch mit an, sobald der Roller entsperrt wird (Parking aus,
  auch über Widget, Quick-Tile und Benachrichtigung). Kein Lichtzwang:
  ausschalten geht jederzeit über den Licht-Schalter.
- **Tageskilometer zurücksetzen** — neuer Knopf unter
  *Einstellungen → Roller* (mit Rückfrage, nur im Stand). Setzt den
  Trip-Zähler am Roller auf 0; Gesamtkilometer und gespeicherte Fahrten bleiben
  erhalten.

### Verhalten des Rollers (live am Pulse Plus verifiziert)

- Das Licht lässt sich nur im entsperrten Zustand schalten. Geparkt ignoriert
  der Controller das Licht, und beim Parken schaltet er ein brennendes Licht
  selbst ab. Der Licht-Schalter ist deshalb im geparkten Zustand ausgegraut.

### Behoben

- **Web-Dashboard zeigte „Parking: an · Modus: Kick“**, obwohl der Roller
  entsperrt bzw. im Stand-Stop-Modus war. Die App schickt jetzt denselben
  Park-Zustand und Modus, den sie selbst anzeigt (statt eines mehrdeutigen
  Roh-Bits bzw. gar keines Modus). Ältere App-Versionen zeigen im Web „–“
  statt eines falschen Werts.
- Ein Modus-Wechsel schaltet ein eingeschaltetes Licht nicht mehr aus.

### Web-Dashboard

- **Neues Design** für Live-Ansicht, Fahrtverlauf und OBS-Overlay: großer
  Tacho, Akku- und Leistungs-Kacheln mit Verlauf, farbige Status-Anzeigen
  (Parken, Modus, Licht), Dunkel/Hell/Auto-Umschalter, selbst gehostete Schrift
  (Inter), deutsches Zahlenformat.
- **Neu angezeigt**: Tageskilometer, Gesamtkilometer, Motor-Temperatur,
  Lichtstatus.
- Live-Charts zeigen beim Öffnen sofort die letzten 5 Minuten.
- Live-Karte mit „Folgen“-Knopf.
- Fahrtverlauf nach Tagen gruppiert, mit Summen (Fahrten, Strecke, Fahrzeit,
  Energie, Wh/km).
- Klare Hinweise, wenn kein Roller verbunden oder der Server nicht erreichbar
  ist.
- Behoben: Navigation mit Zugangs-Token landete auf einer Fehlerseite;
  eigener Zeitraum im Verlauf ging nach dem Neuladen verloren; Doppelklick-Reset
  im Chart stellte das Zeitfenster nicht wieder her; `?theme=light` im
  OBS-Overlay hatte keine Wirkung.

### Intern

- Steuer-Bits des Statusframes aus der dekompilierten offiziellen App
  dokumentiert (Bit 2 = Licht, Bit 3 = Trip-Reset), siehe
  [`docs/PROTOCOL.md`](docs/PROTOCOL.md). Unit-Tests sichern die
  sniff-verifizierten Frames ab.
- Telemetrie-Stream ans Web um `lightOn` und `motorTempC` erweitert
  (optional, abwärtskompatibel).
- Neues Deploy-Skript [`web/deploy/deploy.sh`](web/deploy/deploy.sh):
  Code-Snapshot und SQLite-Backup vor jedem Deploy, Neustart mit
  Healthcheck und automatischem Rollback, `--dry-run` zeigt die Änderungen.
