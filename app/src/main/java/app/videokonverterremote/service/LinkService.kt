package app.videokonverterremote.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.videokonverterremote.R
import app.videokonverterremote.app
import app.videokonverterremote.data.Snapshot
import app.videokonverterremote.net.Kind
import app.videokonverterremote.net.LinkState
import app.videokonverterremote.net.Transfer
import app.videokonverterremote.ui.duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Hält Übertragungen und die Fortschrittsanzeige am Leben, solange am PC etwas läuft; beendet sich danach selbst. */
@OptIn(ExperimentalCoroutinesApi::class)
class LinkService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var started = false
    private var wake: PowerManager.WakeLock? = null
    private var batch: Set<String> = emptySet()
    private var wasBusy = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            ServiceCompat.startForeground(this, Notifications.PROGRESS, notification(app.link.snapshot.value, app.transfers.list.value, app.link.state.value),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } catch (e: Exception) {
            // Android verweigert den Dienst (z. B. App nicht mehr sichtbar): Übertragung läuft weiter, solange die App lebt
            Log.w("LinkService", "Vordergrunddienst nicht möglich", e)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!started) {
            started = true
            app.link.acquire()
            observe()
        }
        return START_NOT_STICKY
    }

    private fun observe() {
        val link = app.link
        val transfers = app.transfers
        scope.launch {
            combine(link.snapshot, transfers.list, link.state) { s, t, l -> Triple(s, t, l) }.collect { (s, t, l) ->
                Notifications.update(this@LinkService, notification(s, t, l))
                if (s != null && l is LinkState.Online) track(s)
                hold(t.any { it.running })
            }
        }
        scope.launch {
            combine(link.snapshot, transfers.list) { s, t -> s?.busy == true || t.any { it.error.isEmpty() } }.distinctUntilChanged().collectLatest { busy ->
                if (!busy) { delay(4000); stopSelf() }
            }
        }
        scope.launch {
            link.state.map { it is LinkState.Online }.distinctUntilChanged().collectLatest { online ->
                if (!online) {
                    delay(LOST_AFTER)
                    if (app.visible == 0) Notifications.finished(this@LinkService, app.getString(R.string.lost_title), app.getString(R.string.lost_text), "queue")
                    stopSelf()
                }
            }
        }
    }

    /** Merkt sich die Aufträge der laufenden Runde und meldet ihr Ende. */
    private fun track(s: Snapshot) {
        if (s.busy) {
            if (!wasBusy) batch = emptySet()
            batch = batch + s.items.filter { !it.finished && it.state != "held" }.map { it.id }
        } else if (wasBusy && s.status == "idle") {
            val items = s.items.filter { it.id in batch }
            val ok = items.count { it.state == "done" }
            val bad = items.count { it.state == "error" }
            if (app.visible == 0 && ok + bad > 0) {
                val title = if (bad == 0) app.getString(R.string.done_title) else app.getString(R.string.done_title_errors, bad)
                Notifications.finished(this, title, items.filter { it.finished }.joinToString("\n") { it.output.ifEmpty { it.name } }, if (ok > 0) "library" else "queue")
            }
        }
        wasBusy = s.busy || (wasBusy && s.status == "paused")
    }

    private fun hold(on: Boolean) {
        val w = wake ?: getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "videokonverter:transfer").also { it.setReferenceCounted(false); wake = it }
        if (on) w.acquire(10 * 60_000L) else if (w.isHeld) w.release()
    }

    private fun notification(s: Snapshot?, t: List<Transfer>, l: LinkState): android.app.Notification {
        val moving = t.firstOrNull { it.running }
        val item = s?.items?.firstOrNull { it.state == "running" }
        return when {
            l !is LinkState.Online -> Notifications.progress(this, app.getString(R.string.notify_waiting), app.getString(R.string.notify_waiting_text), -1f)
            moving != null -> Notifications.progress(this, app.getString(if (moving.kind == Kind.UPLOAD) R.string.sending else R.string.downloading), moving.name, moving.progress)
            s?.busy == true -> Notifications.progress(
                this,
                app.getString(R.string.converting_title, s.counts.running, s.counts.waiting),
                listOfNotNull(item?.name, item?.eta?.let { app.getString(R.string.eta, duration(it)) }).joinToString(" · "),
                s.fraction,
            )
            else -> Notifications.progress(this, app.getString(R.string.app_name), app.getString(R.string.notify_idle), 0f)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        hold(false)
        if (started) app.link.release()
        super.onDestroy()
    }

    companion object {
        private const val LOST_AFTER = 10 * 60_000L

        fun start(c: Context) {
            try {
                ContextCompat.startForegroundService(c, Intent(c, LinkService::class.java))
            } catch (e: IllegalStateException) {
                Log.w("LinkService", "Start nicht erlaubt", e)
            }
        }
    }
}
