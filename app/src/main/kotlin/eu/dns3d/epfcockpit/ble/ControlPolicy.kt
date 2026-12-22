package eu.dns3d.epfcockpit.ble

/**
 * Wann Parken und Modus geschaltet werden dürfen — die EINE Regel für
 * Dashboard, Quick-Tile, Widget und Notification-Aktionen. Verbindlich geprüft
 * wird sie beim Senden ([BleRepository.setParking], [BleRepository.setRideMode]);
 * die Oberflächen nutzen dieselben Funktionen, um ihre Knöpfe zu sperren.
 *
 * Ohne Android, damit sie als Unit-Test läuft.
 */
internal object ControlPolicy {

    /** Bis hierhin gilt der Roller als stehend (etwas Luft für Messrauschen). */
    const val STANDING_MAX_KMH = 1.0f

    /**
     * Rollt der Roller? Maßgeblich ist das letzte Telemetrie-Frame, auch wenn es
     * schon älter ist: bleiben die Frames mitten in der Fahrt aus, bleibt die
     * Sperre bestehen. Ohne Frame (`null`) ist nichts über eine Fahrt bekannt —
     * dann sperrt in [parkAndModeAllowed] der ebenfalls unbekannte Park-Zustand.
     */
    fun isRiding(speedKmh: Float?): Boolean = (speedKmh ?: 0f) > STANDING_MAX_KMH

    /**
     * Darf ein Park- oder Modus-Befehl raus? Nur im Stand und nur, wenn der
     * Park-Zustand bekannt ist: sonst wäre ein Umschalten geraten.
     */
    fun parkAndModeAllowed(parked: Boolean?, speedKmh: Float?): Boolean =
        parked != null && !isRiding(speedKmh)

    /**
     * Jedes Modus-Frame entsperrt den Roller (so ist das Protokoll). Wer den
     * Modus antippt, ohne den Park-Zustand sehen zu können (Widget getrennt),
     * will das nicht: ist der Roller dann geparkt, wird der Modus nur gemerkt
     * und gilt ab dem nächsten Entsperren.
     */
    fun onlyRememberMode(parkStateKnownAtTap: Boolean, parked: Boolean?): Boolean =
        !parkStateKnownAtTap && parked == true
}
