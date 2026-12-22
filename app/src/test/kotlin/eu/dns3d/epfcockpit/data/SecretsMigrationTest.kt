package eu.dns3d.epfcockpit.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SecretsMigrationTest {

    @get:Rule val tmp = TemporaryFolder()

    private val address = stringPreferencesKey("scooter_address")

    /** Öffnet beide Stores wie beim App-Start und schließt sie danach wieder. */
    private fun start(block: suspend (settings: DataStore<Preferences>, secrets: DataStore<Preferences>) -> Unit) =
        runBlocking {
            val job = Job()
            val scope = CoroutineScope(Dispatchers.IO + job)
            val settings = PreferenceDataStoreFactory.create(scope = scope) { file("epf_settings") }
            val secrets = PreferenceDataStoreFactory.create(
                migrations = listOf(SecretsMigration(settings)),
                scope = scope,
            ) { file(SECRETS_STORE_NAME) }
            try {
                block(settings, secrets)
            } finally {
                job.cancelAndJoin()
            }
        }

    private fun file(name: String) = File(tmp.root, "$name.preferences_pb")

    @Test fun `PIN und Token ziehen um, der Rest bleibt`() {
        start { settings, _ ->
            settings.edit { it[KEY_PIN] = "1234"; it[KEY_STREAMING_TOKEN] = "geheim"; it[address] = "AA:BB" }
        }
        start { settings, secrets ->
            val s = secrets.data.first()
            assertEquals("1234", s[KEY_PIN])
            assertEquals("geheim", s[KEY_STREAMING_TOKEN])
            assertNull(s[address])
            val old = settings.data.first()
            assertFalse(KEY_PIN in old)
            assertFalse(KEY_STREAMING_TOKEN in old)
            assertEquals("AA:BB", old[address])
        }
        // Auch auf der Platte darf nichts zurückbleiben — die Datei geht ins Backup.
        val backup = file("epf_settings").readBytes().toString(Charsets.ISO_8859_1)
        assertFalse("1234" in backup)
        assertFalse("geheim" in backup)
        assertTrue("AA:BB" in backup)
    }

    @Test fun `gelöschte PIN kommt beim nächsten Start nicht zurück`() {
        start { settings, _ -> settings.edit { it[KEY_PIN] = "1234" } }
        start { _, secrets -> secrets.edit { it.remove(KEY_PIN) } }
        start { _, secrets -> assertNull(secrets.data.first()[KEY_PIN]) }
    }

    @Test fun `ohne alte Werte bleibt der neue Store unberührt`() {
        start { settings, secrets ->
            settings.edit { it[address] = "AA:BB" }
            secrets.edit { it[KEY_PIN] = "9876" }
        }
        start { settings, secrets ->
            assertEquals("9876", secrets.data.first()[KEY_PIN])
            assertEquals("AA:BB", settings.data.first()[address])
        }
    }

    @Test fun `altes Backup mit nur einem Wert lässt den anderen stehen`() {
        start { _, secrets -> secrets.edit { it[KEY_STREAMING_TOKEN] = "neu" } }
        start { settings, _ -> settings.edit { it[KEY_PIN] = "1234" } }
        start { _, secrets ->
            val s = secrets.data.first()
            assertEquals("1234", s[KEY_PIN])
            assertEquals("neu", s[KEY_STREAMING_TOKEN])
        }
    }
}
