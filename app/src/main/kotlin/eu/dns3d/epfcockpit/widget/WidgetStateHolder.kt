package eu.dns3d.epfcockpit.widget

/**
 * Letzter bekannter Roller-Zustand für Widget + Quick-Tile. Wird vom
 * [eu.dns3d.epfcockpit.service.EpfConnectionService] bei jeder Zustands-
 * änderung aktualisiert. TileService.onStartListening liest den Snapshot um
 * sofort den richtigen Label zu zeigen, statt erst auf den nächsten Push
 * zu warten.
 */
object WidgetStateHolder {
    @Volatile var connected: Boolean = false
        private set
    @Volatile var authenticated: Boolean = false
        private set
    @Volatile var parking: Boolean? = null
        private set
    @Volatile var rideModeStand: Boolean = true
        private set
    /** Roller rollt — Parken und Modus sind gesperrt ([eu.dns3d.epfcockpit.ble.ControlPolicy]). */
    @Volatile var riding: Boolean = false
        private set
    /** Frontlicht; null = unbekannt (getrennt / noch keine Telemetrie). */
    @Volatile var lightOn: Boolean? = null
        private set

    fun updateLight(lightOn: Boolean?) {
        this.lightOn = lightOn
    }

    fun update(
        connected: Boolean,
        authenticated: Boolean,
        parking: Boolean?,
        rideModeStand: Boolean,
        riding: Boolean,
    ) {
        this.connected = connected
        this.authenticated = authenticated
        this.parking = parking
        this.rideModeStand = rideModeStand
        this.riding = riding
    }
}
