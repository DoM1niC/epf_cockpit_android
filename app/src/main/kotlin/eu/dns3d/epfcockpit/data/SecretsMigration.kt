package eu.dns3d.epfcockpit.data

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first

/**
 * Name des Stores für PIN und Streaming-Token. Die Datei (`datastore/epf_secrets.preferences_pb`)
 * ist in `data_extraction_rules.xml` und `backup_rules.xml` vom Backup ausgenommen — wer den
 * Namen ändert, muss beide Regeln mitziehen.
 */
internal const val SECRETS_STORE_NAME = "epf_secrets"

internal val KEY_PIN = stringPreferencesKey("scooter_pin")
internal val KEY_STREAMING_TOKEN = stringPreferencesKey("streaming_token")

/**
 * Holt PIN und Token aus dem allgemeinen Einstellungs-Store, in dem sie früher lagen (und damit
 * im Cloud-Backup landeten). Greift auch, wenn ein altes Backup sie dort wiederherstellt.
 *
 * [cleanUp] läuft erst, nachdem die neuen Werte auf der Platte sind: bricht die App dazwischen
 * ab, geht nichts verloren und der nächste Start wiederholt den Umzug.
 */
internal class SecretsMigration(private val settings: DataStore<Preferences>) : DataMigration<Preferences> {

    override suspend fun shouldMigrate(currentData: Preferences): Boolean {
        val old = settings.data.first()
        return KEYS.any { it in old }
    }

    override suspend fun migrate(currentData: Preferences): Preferences {
        val old = settings.data.first()
        return currentData.toMutablePreferences().apply {
            KEYS.forEach { key -> old[key]?.let { this[key] = it } }
        }.toPreferences()
    }

    override suspend fun cleanUp() {
        settings.edit { p -> KEYS.forEach { p.remove(it) } }
    }

    private companion object {
        val KEYS = listOf(KEY_PIN, KEY_STREAMING_TOKEN)
    }
}
