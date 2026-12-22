package eu.dns3d.epfcockpit.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import eu.dns3d.epfcockpit.R
import eu.dns3d.epfcockpit.service.EpfConnectionService

/**
 * Home-Screen-Widget: zwei Buttons — "Entsperren/Sperren" + Mode-Toggle.
 * Beide Buttons reflektieren den aktuellen Roller-Zustand: parking=true →
 * Button zeigt "Entsperren" und sendet beim Klick ACTION_TOGGLE_PARK, das
 * im FGS auf setParking(false) gemappt wird. Analog fuer Mode "Stand"/"Kick".
 *
 * Updates kommen vom [EpfConnectionService] via [pushState] — wir registrieren
 * keinen eigenen telemetry-Collector, weil der FGS sowieso schon einen hat.
 */
class UnlockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        // Erst-Render direkt nach Widget-Add: läuft gerade eine Verbindung, gleich
        // der echte Zustand (der FGS meldet sich erst bei der nächsten Änderung),
        // sonst neutral "Cockpit?".
        val views = if (WidgetStateHolder.connected) {
            buildViews(context, stateOf(connected = true, WidgetStateHolder.authenticated, WidgetStateHolder.parking, WidgetStateHolder.riding),
                WidgetStateHolder.rideModeStand)
        } else {
            buildViews(context, State.UNKNOWN)
        }
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
    }

    companion object {
        /** Vom [EpfConnectionService] aufgerufen sobald sich telemetry/connection/mode aendert. */
        fun pushState(
            context: Context,
            connected: Boolean,
            authenticated: Boolean,
            parking: Boolean?,
            rideModeStand: Boolean,
            riding: Boolean,
        ) {
            val state = stateOf(connected, authenticated, parking, riding)
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, UnlockWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val views = buildViews(context, state, rideModeStand)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private enum class State { UNKNOWN, DISCONNECTED, RIDING, PARKED, UNPARKED }

        private fun stateOf(
            connected: Boolean,
            authenticated: Boolean,
            parking: Boolean?,
            riding: Boolean,
        ): State = when {
            !connected || !authenticated -> State.DISCONNECTED
            riding -> State.RIDING
            parking == true -> State.PARKED
            parking == false -> State.UNPARKED
            else -> State.UNKNOWN
        }

        private fun buildViews(
            context: Context,
            state: State,
            rideModeStand: Boolean = true,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_unlock)
            val parkLabel = when (state) {
                State.DISCONNECTED -> "Verbinden…"
                // Beide Knöpfe sind jetzt gesperrt, den Tipp verwirft der Sendeweg.
                State.RIDING -> "Fährt…"
                State.PARKED -> "Entsperren"
                State.UNPARKED -> "Sperren"
                State.UNKNOWN -> "Cockpit?"
            }
            val modeLabel = "Modus: " + if (rideModeStand) "Stand" else "Kick"
            views.setTextViewText(R.id.btn_unlock, parkLabel)
            views.setTextViewText(R.id.btn_mode, modeLabel)
            // Getrennt → nur verbinden. ACTION_TOGGLE_PARK würde bei unbekanntem
            // Park-Zustand nach dem Connect parken statt zu entsperren.
            val parkAction = if (state == State.DISCONNECTED) {
                EpfConnectionService.ACTION_CONNECT
            } else {
                EpfConnectionService.ACTION_TOGGLE_PARK
            }
            views.setOnClickPendingIntent(
                R.id.btn_unlock,
                buildPendingIntent(context, parkAction),
            )
            views.setOnClickPendingIntent(
                R.id.btn_mode,
                buildPendingIntent(context, EpfConnectionService.ACTION_TOGGLE_RIDE_MODE),
            )
            return views
        }

        private fun buildPendingIntent(context: Context, action: String): PendingIntent {
            val intent = Intent(context, EpfConnectionService::class.java).apply {
                this.action = action
            }
            return PendingIntent.getForegroundService(
                context,
                action.hashCode(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
