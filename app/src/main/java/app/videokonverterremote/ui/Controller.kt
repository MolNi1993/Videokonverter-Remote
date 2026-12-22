package app.videokonverterremote.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import app.videokonverterremote.App
import app.videokonverterremote.R
import app.videokonverterremote.data.DEFAULT_FORMATS
import app.videokonverterremote.data.Listing
import app.videokonverterremote.data.Mode
import app.videokonverterremote.data.PairLink
import app.videokonverterremote.data.PcFile
import app.videokonverterremote.data.SendOptions
import app.videokonverterremote.net.Api
import app.videokonverterremote.net.Endpoint
import app.videokonverterremote.net.Event
import app.videokonverterremote.net.Transfers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import java.io.File

/** Verbindet Oberfläche und App-Logik; lebt so lange wie das Fenster. */
class Controller(private val app: App) {
    val pc = app.prefs.pc
    val link = app.link.state
    val snapshot = app.link.snapshot
    val transfers = app.transfers.list
    val options = app.prefs.options
    val files = app.prefs.files
    val saved = app.prefs.saved

    private val _loading = MutableStateFlow(false)
    val loadingLibrary: StateFlow<Boolean> = _loading
    private val _pairing = MutableStateFlow(false)
    val pairing: StateFlow<Boolean> = _pairing

    private val _messages = Channel<String>(8, kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun message(text: String) { _messages.trySend(text) }

    /** Sammelt Rückmeldungen, solange das Fenster lebt. [window] öffnet die Auswahl zum Teilen. */
    fun observe(window: Context): Job = app.scope.launch {
        launch {
            app.transfers.events.collect { e ->
                message(describe(e))
                if (e is Event.Downloaded && e.share && app.visible > 0) send(window, e.uri.toUri(), e.name)
            }
        }
        // Auswahllisten und Ergebnisse nur dann neu laden, wenn sich am PC etwas geändert hat
        launch {
            var last: Pair<String, Int>? = null
            app.link.snapshot.collect { s ->
                if (s == null) { last = null; return@collect }
                if (s.optionsRev.isNotEmpty() && s.optionsRev != options.value?.rev) loadOptions()
                val key = s.serverId to s.libraryRev
                if (key != last) { last = key; loadLibrary() }
            }
        }
    }

    private fun describe(e: Event): String = when (e) {
        is Event.Sent -> app.getString(R.string.sent, e.name)
        is Event.Downloaded -> app.getString(R.string.saved_to, e.name, e.folder)
        is Event.Failed -> app.getString(R.string.failed_name, e.name, errorText(app, e.code))
    }

    private fun run(done: (Boolean) -> Unit = {}, block: suspend (Api, Endpoint) -> Unit) = app.scope.launch {
        try {
            app.link.call(block)
            done(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message(errorText(app, e))
            done(false)
        }
    }

    fun action(name: String) { run { api, ep -> api.action(ep, name) } }
    fun item(id: String, action: String, options: SendOptions? = null) { run { api, ep -> api.item(ep, id, action, options) } }
    fun set(values: Map<String, JsonElement>) { run { api, ep -> api.settings(ep, values) } }
    fun retry() = app.link.retry()

    private suspend fun loadOptions() {
        try { app.prefs.setOptions(app.link.call { api, ep -> api.options(ep) }) } catch (e: CancellationException) { throw e } catch (_: Exception) { /* nächster Versuch mit dem nächsten Zustand */ }
    }

    fun loadLibrary() {
        if (_loading.value) return
        _loading.value = true
        app.scope.launch {
            try {
                app.prefs.setFiles(app.link.call { api, ep -> api.library(ep) }.files)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // die Anzeige „nicht erreichbar“ genügt
            } finally {
                _loading.value = false
            }
        }
    }

    fun pair(text: String?) {
        val link = PairLink.parse(text)
        if (link == null) { message(app.getString(R.string.pair_invalid)); return }
        if (_pairing.value) return
        _pairing.value = true
        app.scope.launch {
            try {
                app.link.pair(link, deviceName(app))
                message(app.getString(R.string.paired, link.pc.name))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message(errorText(app, e))
            } finally {
                _pairing.value = false
            }
        }
    }

    fun unpair() {
        app.scope.launch {
            app.transfers.clear()
            app.link.unpair()
            pictures.evictAll()
            withContext(Dispatchers.IO) { thumbs.deleteRecursively() }
        }
    }

    fun mode(m: Mode) = app.prefs.updatePc { it.copy(mode = m) }

    // ---------------------------------------------------------------- Senden und Konvertieren

    /** Vorbelegung des Sendefensters: wie beim letzten Mal. */
    fun sendDefaults() = SendOptions(app.prefs.sendProfile, app.prefs.startImmediately)
    fun remember(o: SendOptions) { app.prefs.startImmediately = o.start; app.prefs.sendProfile = o.profile }

    /** Ausgewählte Dateien übernehmen; [onDone] meldet, ob mindestens eine angenommen wurde. */
    fun addFiles(uris: List<Uri>, options: SendOptions, onDone: (Boolean) -> Unit = {}) {
        remember(options)
        val formats = this.options.value?.formats ?: DEFAULT_FORMATS
        app.scope.launch {
            var ok = false
            for (uri in uris) {
                val name = withContext(Dispatchers.IO) { Transfers.nameOf(app, uri) }
                if (Transfers.extension(name) !in formats) { message(app.getString(R.string.unsupported, name)); continue }
                when (val code = app.transfers.addFile(uri, name, options)) {
                    "" -> ok = true
                    "unreadable" -> message(app.getString(R.string.unreadable, name))
                    else -> message(app.getString(R.string.failed_name, name, errorText(app, code)))
                }
            }
            onDone(ok)
        }
    }

    fun cancelTransfer(id: String) = app.transfers.cancel(id)
    fun retryTransfer(id: String) = app.transfers.retry(id)

    suspend fun browse(root: Int, path: String): Listing = app.link.call { api, ep -> api.browse(ep, root, path) }

    fun convert(root: Int, paths: List<String>, options: SendOptions, onDone: (Boolean) -> Unit) {
        remember(options)
        run(onDone) { api, ep ->
            val n = api.convert(ep, root, paths, options).accepted
            message(app.resources.getQuantityString(R.plurals.accepted, n, n))
        }
    }

    // ---------------------------------------------------------------- Fertige Dateien

    fun download(f: PcFile) = app.transfers.addDownload(f)

    /** Teilen geht nur mit einer Kopie auf dem Handy; fehlt sie, wird sie zuerst geladen. */
    fun share(window: Context, f: PcFile) {
        app.scope.launch {
            val uri = app.transfers.saved(f.key)
            if (uri != null) send(window, uri, f.name) else { app.transfers.addDownload(f, share = true); message(app.getString(R.string.share_after)) }
        }
    }

    private fun send(window: Context, uri: Uri, name: String) = runCatching {
        window.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(Transfers.mime(name)).putExtra(Intent.EXTRA_STREAM, uri)
            .apply { clipData = ClipData.newRawUri(name, uri) }.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
    }

    fun openSaved(window: Context, f: PcFile) {
        app.scope.launch {
            val uri = app.transfers.saved(f.key) ?: run { message(app.getString(R.string.saved_missing)); return@launch }
            val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, Transfers.mime(f.name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (runCatching { window.startActivity(i) }.isFailure) message(app.getString(R.string.no_viewer))
        }
    }

    /** Quelle zum Abspielen: Kopie auf dem Handy oder Übertragung vom PC (Adresse, Zugangsschlüssel). */
    suspend fun source(f: PcFile): Source? {
        app.transfers.saved(f.key)?.let { return Source(it, null, null) }
        return try {
            app.link.call { api, ep -> api.probe(ep); Source(api.fileUrl(ep, f.key).toString().toUri(), api.client, api.pc.token) }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { message(errorText(app, e)); null }
    }

    class Source(val uri: Uri, val client: okhttp3.OkHttpClient?, val token: String?)

    // ---------------------------------------------------------------- Vorschaubilder

    private val thumbs = File(app.cacheDir, "thumbs")
    private val pictures = LruCache<String, ImageBitmap>(120)
    private val gate = Semaphore(3)

    fun cachedThumb(id: String): ImageBitmap? = pictures.get(id)

    /** Bild vom PC, einmal geladen bleibt es auf dem Handy. [id] benennt Bild und Datei eindeutig. */
    suspend fun thumb(id: String, query: Map<String, String>): ImageBitmap? = pictures.get(id) ?: withContext(Dispatchers.IO) {
        gate.withPermit {
            val file = File(thumbs, id.hashCode().toUInt().toString(16) + id.filter { it.isLetterOrDigit() }.takeLast(40))
            val bytes = if (file.exists()) file.readBytes() else try {
                app.link.call { api, ep -> api.thumb(ep, query) }.also { b -> thumbs.mkdirs(); trim(); file.writeBytes(b) }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { return@withPermit null }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.also { pictures.put(id, it) }
        }
    }

    private fun trim() { thumbs.listFiles()?.takeIf { it.size > 600 }?.sortedBy { it.lastModified() }?.take(200)?.forEach { it.delete() } }

    // ---------------------------------------------------------------- Tailscale

    val tailscaleInstalled: Boolean get() = app.packageManager.getLaunchIntentForPackage(TAILSCALE) != null

    fun openTailscale(c: Context) {
        val i = app.packageManager.getLaunchIntentForPackage(TAILSCALE) ?: Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$TAILSCALE".toUri())
        runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun openLink(c: Context, url: String) { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

    companion object {
        private const val TAILSCALE = "com.tailscale.ipn"

        fun deviceName(c: Context): String =
            Settings.Global.getString(c.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() } ?: "${Build.MANUFACTURER} ${Build.MODEL}"
    }
}
