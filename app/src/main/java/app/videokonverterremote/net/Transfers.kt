package app.videokonverterremote.net

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import app.videokonverterremote.BuildConfig
import app.videokonverterremote.data.PcFile
import app.videokonverterremote.data.Prefs
import app.videokonverterremote.data.SendOptions
import app.videokonverterremote.data.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

@Serializable
enum class Kind { UPLOAD, DOWNLOAD }

/** Ein Auftrag. Übersteht einen Neustart der App. */
@Serializable
data class Transfer(
    val id: String,
    val kind: Kind,
    val name: String,
    val size: Long = 0,
    val options: SendOptions = SendOptions(),
    /** Download: Schlüssel der Datei auf dem PC */
    val key: String = "",
    /** Upload: Original auf dem Handy (leer = Kopie im Ordner „outbox“). Download: angefangene Datei in der Mediathek */
    val uri: String = "",
    /** Download: Kennung des Dateistands auf dem PC, damit nur dieselbe Datei fortgesetzt wird */
    val tag: String = "",
    val error: String = "",
    /** Download: anschließend teilen */
    @Transient val share: Boolean = false,
    /** Wird noch vom Handy gelesen, noch nicht sendebereit */
    @Transient val preparing: Boolean = false,
    @Transient val progress: Float = 0f,
    @Transient val running: Boolean = false,
    /** Bytes je Sekunde */
    @Transient val rate: Long = 0,
) {
    val waiting: Boolean get() = error.isEmpty() && !preparing
}

sealed interface Event {
    data class Sent(val name: String) : Event
    data class Downloaded(val name: String, val uri: String, val folder: String, val share: Boolean) : Event
    data class Failed(val name: String, val code: String) : Event
}

/** Arbeitet Übertragungen nacheinander ab. Ohne Verbindung wartet sie, bis der PC wieder erreichbar ist. */
class Transfers(private val context: Context, private val link: Link, private val prefs: Prefs, private val scope: CoroutineScope) {
    private val outbox = File(context.filesDir, "outbox").apply { mkdirs() }
    private val index = File(outbox, "index.json")
    private val cr = context.contentResolver
    private val _list = MutableStateFlow(load())
    val list: StateFlow<List<Transfer>> = _list
    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<Event> = _events
    @Volatile private var current: Pair<String, Job>? = null

    val pending: Boolean get() = _list.value.any { it.error.isEmpty() }

    init {
        scope.launch {
            while (isActive) {
                val next = _list.map { l -> l.firstOrNull { it.waiting } }.first { it != null }!!
                link.acquire()
                try {
                    val job = scope.launch { process(next) }
                    current = next.id to job
                    job.join()
                } finally {
                    current = null
                    link.release()
                }
            }
        }
    }

    // ---------------------------------------------------------------- Aufträge

    /**
     * Nimmt eine Datei zum Senden auf. Dateien aus der Auswahl werden direkt gelesen. Beim Teilen aus anderen Apps endet
     * der Zugriff mit dem Schließen des Fensters, dann entsteht vorher eine Kopie. Gibt einen Fehlercode oder "" zurück.
     */
    suspend fun addFile(uri: Uri, name: String, options: SendOptions): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val direct = runCatching { cr.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess
        val size = if (direct) sizeOf(context, uri) else 0
        if (size > 0) {
            _list.update { it + Transfer(id, Kind.UPLOAD, name, size, options, uri = uri.toString()) }
            save()
            return@withContext ""
        }
        val file = File(outbox, id)
        _list.update { it + Transfer(id, Kind.UPLOAD, name, options = options, preparing = true) }
        fun gone() = _list.value.none { it.id == id }
        val code = try {
            copy(uri, file, id, ::gone)
            if (!gone() && file.length() == 0L) "unreadable" else ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            "no_space"
        } catch (e: Exception) {
            "unreadable"
        }
        if (gone() || code.isNotEmpty()) {
            _list.update { l -> l.filterNot { it.id == id } }
            file.delete()
        } else {
            change(id) { it.copy(preparing = false, progress = 0f, size = file.length()) }
            save()
        }
        code
    }

    private fun copy(uri: Uri, file: File, id: String, cancelled: () -> Boolean) {
        val size = sizeOf(context, uri)
        if (size > 0 && outbox.usableSpace < size + 200L * 1024 * 1024) throw StorageException(null)
        val input = cr.openInputStream(uri) ?: throw IOException()
        input.use {
            file.outputStream().use { out ->
                val buf = ByteArray(256 * 1024)
                var got = 0L
                while (!cancelled()) {
                    val n = input.read(buf)
                    if (n < 0) break
                    try { out.write(buf, 0, n) } catch (e: IOException) { throw StorageException(e) }
                    got += n
                    if (size > 0) progress(id, got.toFloat() / size)
                }
            }
        }
    }

    fun addDownload(f: PcFile, share: Boolean = false) {
        if (_list.value.none { it.key == f.key && it.error.isEmpty() }) {
            _list.value.firstOrNull { it.key == f.key }?.let { discard(it) }
            _list.update { l -> l.filterNot { it.key == f.key } + Transfer(UUID.randomUUID().toString(), Kind.DOWNLOAD, f.name, f.size, key = f.key, share = share) }
            save()
        }
    }

    fun cancel(id: String) {
        val running = current
        val t = _list.value.firstOrNull { it.id == id } ?: return
        _list.update { l -> l.filterNot { it.id == id } }
        save()
        val job = running?.takeIf { it.first == id }?.second
        job?.cancel()
        scope.launch(Dispatchers.IO) { job?.join(); discard(t) }
    }

    fun retry(id: String) { change(id) { it.copy(error = "", progress = 0f) }; save() }

    fun clear() = _list.value.forEach { cancel(it.id) }

    /** Gibt frei, was zu einem Auftrag gehört: Kopie, Leserecht oder angefangene Datei. */
    private fun discard(t: Transfer) {
        File(outbox, t.id).delete()
        if (t.uri.isEmpty()) return
        val uri = t.uri.toUri()
        if (t.kind == Kind.DOWNLOAD) runCatching { cr.delete(uri, null, null) }
        else if (_list.value.none { it.uri == t.uri && it.id != t.id }) runCatching { cr.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    private fun change(id: String, f: (Transfer) -> Transfer) = _list.update { l -> l.map { if (it.id == id) f(it) else it } }

    // ---------------------------------------------------------------- Ablauf

    private suspend fun process(t: Transfer) {
        try {
            // erst übertragen, wenn die Verbindung steht
            link.state.first { it is LinkState.Online }
            change(t.id) { it.copy(running = true, rate = 0) }
            measured = 0L to 0f
            when (t.kind) {
                Kind.UPLOAD -> {
                    val file = File(outbox, t.id)
                    if (t.uri.isEmpty() && !file.exists()) throw ApiException("source_missing", 0)
                    link.call { api, ep -> api.upload(ep, { from -> open(t, file, from) }, t.size, t.name, t.options, t.id) { p -> progress(t.id, p) } }
                    remove(t)
                    discard(t)
                    _events.emit(Event.Sent(t.name))
                }
                Kind.DOWNLOAD -> {
                    val (uri, folder) = download(t.id)
                    prefs.setSaved(t.key, uri.toString())
                    remove(t)
                    _events.emit(Event.Downloaded(t.name, uri.toString(), folder, t.share))
                }
            }
        } catch (e: ApiException) {
            if (e.status == 503 || e.status == 401 || e.code == "bad_offset") waitForChange(t) else fail(t, e.code)
        } catch (e: SourceException) {
            fail(t, "source_missing")
        } catch (e: StorageException) {
            fail(t, "storage")
        } catch (e: IOException) {
            waitForChange(t)
        } catch (e: IllegalArgumentException) {
            fail(t, "internal")
        }
    }

    /** Daten der zu sendenden Datei ab [from]. */
    private fun open(t: Transfer, file: File, from: Long): InputStream {
        if (t.uri.isEmpty()) return FileInputStream(file).apply { channel.position(from) }
        val fd = cr.openAssetFileDescriptor(t.uri.toUri(), "r") ?: throw IOException()
        val input = fd.createInputStream()
        if (from > 0) {
            val moved = fd.startOffset == 0L && runCatching { input.channel.position(from) }.isSuccess
            if (!moved) { var left = from; while (left > 0) { val n = input.skip(left); if (n <= 0) throw IOException("nicht lesbar"); left -= n } }
        }
        return input
    }

    private suspend fun fail(t: Transfer, code: String) {
        change(t.id) { it.copy(error = code, running = false) }
        save()
        _events.emit(Event.Failed(t.name, code))
    }

    /** Verbindung abgerissen: kurz warten, danach geht der Auftrag an derselben Stelle weiter. */
    private suspend fun waitForChange(t: Transfer) {
        change(t.id) { it.copy(running = false, rate = 0) }
        withTimeoutOrNull(3000) { link.state.first { it !is LinkState.Online } }
    }

    private var lastProgress = 0L
    private var measured = 0L to 0f // Zeitpunkt und Anteil der letzten Tempomessung
    private fun progress(id: String, p: Float) {
        val now = System.nanoTime()
        if (p < 1f && now - lastProgress < 200_000_000) return
        lastProgress = now
        val (since, from) = measured
        val fresh = since != 0L && now - since > 1_500_000_000
        if (since == 0L || fresh) measured = now to p
        change(id) { it.copy(progress = p, rate = if (fresh) ((p - from) * it.size * 1e9 / (now - since)).toLong().coerceAtLeast(0) else it.rate) }
    }

    private fun remove(t: Transfer) {
        _list.update { l -> l.filterNot { it.id == t.id } }
        save()
    }

    private class StorageException(cause: Throwable?) : Exception(cause)

    /** Lädt in die Mediathek (Movies oder Music, sonst Downloads); nach einem Abbruch nur den fehlenden Rest. */
    private suspend fun download(id: String): Pair<Uri, String> = withContext(Dispatchers.IO) {
        fun now() = _list.value.firstOrNull { it.id == id } ?: throw CancellationException()
        val (collection, mime, folder) = place(now().name)
        link.call { api, ep ->
            var t = now()
            val started = t.uri.takeIf { it.isNotEmpty() }?.toUri()
            val have = started?.let { u -> runCatching { cr.openFileDescriptor(u, "r")?.use { it.statSize } }.getOrNull() } ?: 0L
            api.openFile(ep, t.key, if (t.tag.isEmpty()) 0 else have, t.tag).use { r ->
                val append = r.code == 206
                val total = r.body.contentLength().coerceAtLeast(0) + if (append) have else 0
                val uri = started?.takeIf { append || runCatching { cr.openFileDescriptor(it, "rw")?.close() }.getOrNull() != null } ?: try {
                    cr.insert(collection, ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, t.name)
                        put(MediaStore.MediaColumns.MIME_TYPE, mime)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    })
                } catch (e: Exception) { throw StorageException(e) } ?: throw StorageException(null)
                change(id) { it.copy(uri = uri.toString(), tag = r.header("ETag").orEmpty(), size = total) }
                save()
                t = now()
                val fd = try { cr.openFileDescriptor(uri, "rw") } catch (e: Exception) { throw StorageException(e) } ?: throw StorageException(null)
                ParcelFileDescriptor.AutoCloseOutputStream(fd).use { out ->
                    var got = if (append) have else 0L
                    try { out.channel.truncate(got); out.channel.position(got) } catch (e: IOException) { throw StorageException(e) }
                    val input = r.body.byteStream()
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        if (!isActive) throw CancellationException()
                        try { out.write(buf, 0, n) } catch (e: IOException) { throw StorageException(e) }
                        got += n
                        if (total > 0) progress(id, got.toFloat() / total)
                    }
                    if (got < total) throw IOException("unvollständig")
                }
                cr.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                uri to folder
            }
        }
    }

    private fun place(name: String): Triple<Uri, String, String> {
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(name)).orEmpty()
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        return when {
            mime.startsWith("video/") -> Triple(MediaStore.Video.Media.getContentUri(volume), mime, "Movies/${BuildConfig.PC_APP}")
            mime.startsWith("audio/") -> Triple(MediaStore.Audio.Media.getContentUri(volume), mime, "Music/${BuildConfig.PC_APP}")
            else -> Triple(MediaStore.Downloads.getContentUri(volume), "application/octet-stream", "Download/${BuildConfig.PC_APP}")
        }
    }

    /** Adresse der Kopie auf dem Handy, falls es sie noch gibt. */
    suspend fun saved(key: String): Uri? = withContext(Dispatchers.IO) {
        val uri = prefs.saved.value[key]?.toUri() ?: return@withContext null
        val there = runCatching { cr.openFileDescriptor(uri, "r")?.close() != null }.getOrDefault(false)
        if (!there) prefs.setSaved(key, null)
        uri.takeIf { there }
    }

    // ---------------------------------------------------------------- Merkliste

    private fun load(): List<Transfer> {
        val saved = runCatching { json.decodeFromString<List<Transfer>>(index.readText()) }.getOrDefault(emptyList())
            .filter { it.kind == Kind.DOWNLOAD || it.uri.isNotEmpty() || File(outbox, it.id).exists() }
        val known = saved.map { it.id }.toSet()
        outbox.listFiles()?.filter { it != index && it.name !in known }?.forEach { it.delete() }
        return saved
    }

    @Synchronized
    private fun save() {
        val keep = _list.value.filter { !it.preparing }
        runCatching { index.writeText(json.encodeToString(keep)) }
    }

    companion object {
        private val FALLBACK = mapOf("audio/ogg" to "ogg", "application/ogg" to "ogg", "audio/opus" to "opus", "audio/mp4" to "m4a", "audio/x-m4a" to "m4a",
            "audio/aac" to "aac", "audio/mpeg" to "mp3", "audio/amr" to "amr", "audio/3gpp" to "3gp", "audio/wav" to "wav", "audio/x-wav" to "wav", "audio/flac" to "flac",
            "video/mp4" to "mp4", "video/quicktime" to "mov", "video/x-matroska" to "mkv", "video/webm" to "webm", "video/3gpp" to "3gp", "video/mp2ts" to "ts", "video/avi" to "avi")
        private val AUDIO = setOf("mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wav", "wma", "ac3", "eac3", "aif", "aiff", "amr", "mka")

        /** Anzeigename einer geteilten oder ausgewählten Datei, mit Endung. Kann die Datei lesen: nicht im Hauptthread aufrufen. */
        fun nameOf(context: Context, uri: Uri): String {
            val shown = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull()
            var name = (shown ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Video").trim()
            if (extension(name).length !in 2..5) {
                val type = context.contentResolver.getType(uri)?.lowercase()?.substringBefore(';')
                val ext = FALLBACK[type] ?: type?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                if (ext != null) name = "$name.$ext"
            }
            // Die Galerie-Auswahl von Android nennt statt des Dateinamens nur eine Nummer: Aufnahmezeit ist hilfreicher
            if (name.substringBeforeLast('.').all { it.isDigit() }) recorded(context, uri)?.let { name = "Video_$it.${extension(name)}" }
            return name
        }

        /** Aufnahmezeit als 20261222_143005, sofern im Video vermerkt. */
        private fun recorded(context: Context, uri: Uri): String? = runCatching {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(context, uri)
                val utc = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE).orEmpty().take(15)
                LocalDateTime.parse(utc, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")).atZone(ZoneOffset.UTC).withZoneSameInstant(ZoneId.systemDefault())
                    .takeIf { it.year > 1990 }?.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            } finally { r.release() }
        }.getOrNull()

        fun sizeOf(context: Context, uri: Uri): Long = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull() ?: -1L
        fun extension(name: String): String = name.substringAfterLast('.', "").lowercase()
        fun isAudio(name: String): Boolean = extension(name) in AUDIO
        fun mime(name: String): String = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(name)) ?: if (isAudio(name)) "audio/*" else "video/*"
    }
}
