package eu.dns3d.epfcockpit.ble

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlPolicyTest {

    @Test
    fun `Stand - Parken und Modus erlaubt, geparkt wie entsperrt`() {
        for (speed in listOf(0f, 0.4f, 1.0f)) {
            assertFalse(ControlPolicy.isRiding(speed))
            assertTrue(ControlPolicy.parkAndModeAllowed(parked = true, speedKmh = speed))
            assertTrue(ControlPolicy.parkAndModeAllowed(parked = false, speedKmh = speed))
        }
    }

    @Test
    fun `Rollt - Parken und Modus gesperrt`() {
        for (speed in listOf(1.001f, 3f, 25f)) {
            assertTrue(ControlPolicy.isRiding(speed))
            assertFalse(ControlPolicy.parkAndModeAllowed(parked = false, speedKmh = speed))
            // Auch geparkt (Roller wird geschoben): wie im Dashboard.
            assertFalse(ControlPolicy.parkAndModeAllowed(parked = true, speedKmh = speed))
        }
    }

    @Test
    fun `Geschwindigkeit unbekannt - es entscheidet, ob der Park-Zustand bekannt ist`() {
        // Kein Telemetrie-Frame: gilt nicht als Fahrt …
        assertFalse(ControlPolicy.isRiding(null))
        assertTrue(ControlPolicy.parkAndModeAllowed(parked = false, speedKmh = null))
        // … aber ohne Frame ist auch der Park-Zustand unbekannt, und der sperrt.
        assertFalse(ControlPolicy.parkAndModeAllowed(parked = null, speedKmh = null))
        assertFalse(ControlPolicy.parkAndModeAllowed(parked = null, speedKmh = 0f))
    }

    @Test
    fun `Frames bleiben aus - das letzte gilt weiter, bis die Verbindung abreißt`() {
        // Der letzte Wert steht weiter in der Telemetrie: während der Fahrt bleibt gesperrt.
        var last: Float? = 18f
        assertFalse(ControlPolicy.parkAndModeAllowed(parked = false, speedKmh = last))
        // Verbindung weg: Telemetrie und Park-Zustand werden beide geleert.
        last = null
        assertFalse(ControlPolicy.parkAndModeAllowed(parked = null, speedKmh = last))
    }

    @Test
    fun `Modus getrennt angetippt - geparkter Roller bleibt geparkt`() {
        assertTrue(ControlPolicy.onlyRememberMode(parkStateKnownAtTap = false, parked = true))
        // Entsperrt: der Modus geht wie gewohnt an den Roller.
        assertFalse(ControlPolicy.onlyRememberMode(parkStateKnownAtTap = false, parked = false))
        // Verbunden getippt: unverändert wie im Dashboard.
        assertFalse(ControlPolicy.onlyRememberMode(parkStateKnownAtTap = true, parked = true))
        assertFalse(ControlPolicy.onlyRememberMode(parkStateKnownAtTap = true, parked = false))
    }
}
