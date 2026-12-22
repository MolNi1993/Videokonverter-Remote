package app.videokonverterremote.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.Base64

val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false; coerceInputValues = true }

/** Zustand des PCs, wie ihn GET /api/v1/state liefert (docs/FERNZUGRIFF.md im Projekt Videokonverter). */
@Serializable
data class Snapshot(
    val rev: Long = 0,
    val version: String = "",
    val server: String = "",
    @SerialName("server_id") val serverId: String = "",
    val port: Int = 0,
    val lan: List<String> = emptyList(),
    val tailscale: List<String> = emptyList(),
    val route: String = "",
    val gpu: String = "",
    /** "idle", "running", "waiting" oder "paused" */
    val status: String = "idle",
    val items: List<Item> = emptyList(),
    @SerialName("items_total") val itemsTotal: Int = 0,
    /** Dateien vom PC, die gerade noch gelesen werden, bevor sie in der Liste erscheinen */
    val preparing: Int = 0,
    val counts: Counts = Counts(),
    val fraction: Float = 0f,
    val settings: PcSettings = PcSettings(),
    val roots: List<Root> = emptyList(),
    @SerialName("library_rev") val libraryRev: Int = 0,
    @SerialName("options_rev") val optionsRev: String = "",
) {
    val busy: Boolean get() = status == "running" || status == "waiting"

    /** Laufendes zuerst, dann Wartendes in seiner Reihenfolge, zuletzt Fertiges mit dem neuesten oben. */
    val sorted: List<Item> get() = items.filter { it.active } + items.filter { !it.active && !it.finished } + items.filter { it.finished }.asReversed()
}

@Serializable
data class Counts(val running: Int = 0, val waiting: Int = 0, val held: Int = 0, val done: Int = 0, val error: Int = 0)

/** Ein Auftrag in der Warteschlange des PCs. */
@Serializable
data class Item(
    val id: String = "",
    val name: String = "",
    /** waiting, held (wartet auf „Starten“), running, paused, done, error, canceled, skipped */
    val state: String = "waiting",
    /** convert (einzelne Datei), timeline oder lossless (Videoschnitt am PC) */
    val kind: String = "convert",
    val phone: Boolean = false,
    val folder: String = "",
    val progress: Float = 0f,
    val speed: Float = 0f,
    val fps: Float = 0f,
    val eta: Int? = null,
    val elapsed: Int = 0,
    val duration: Float = 0f,
    @SerialName("size_in") val sizeIn: Long = 0,
    @SerialName("size_out") val sizeOut: Long = 0,
    @SerialName("source_info") val sourceInfo: String = "",
    val target: String = "",
    val encoder: String = "",
    val output: String = "",
    val profile: Profile? = null,
    val error: String = "",
    @SerialName("cpu_fallback") val cpuFallback: Boolean = false,
    /** Schlüssel der fertigen Datei */
    val result: String? = null,
) {
    val finished: Boolean get() = state in FINISHED
    val active: Boolean get() = state == "running" || state == "paused"

    private companion object { val FINISHED = setOf("done", "error", "canceled", "skipped") }
}

@Serializable
data class Root(val i: Int, val name: String)

@Serializable
data class PcSettings(val profile: Profile = Profile(emptyMap()), val parallel: Int = 1, val after: String = "nothing", val collision: String = "rename")

/** Eine fertige Datei auf dem PC. */
@Serializable
data class PcFile(
    val key: String,
    val name: String,
    val size: Long = 0,
    /** Millisekunden seit 1970 */
    val time: Long = 0,
    val target: String = "",
    val duration: Float = 0f,
    @SerialName("size_in") val sizeIn: Long = 0,
    val phone: Boolean = false,
    val video: Boolean = true,
)

@Serializable
data class Library(val files: List<PcFile> = emptyList())

@Serializable
data class Added(val id: String = "")

@Serializable
data class Accepted(val accepted: Int = 0)

/** Inhalt eines freigegebenen Ordners auf dem PC. */
@Serializable
data class Listing(val root: Int = 0, val name: String = "", val path: String = "", val folders: List<Folder> = emptyList(), val files: List<File> = emptyList()) {
    @Serializable data class Folder(val name: String)
    @Serializable data class File(val name: String, val size: Long = 0, val time: Long = 0)
}

/* ------------------------------------------------------------------ Zielformat */

/**
 * Ausgabeprofil des PC-Programms. Die App kennt nur die Felder, die sie anzeigt; alle übrigen (z. B. ein eigenes
 * Seitenverhältnis aus einer Vorlage) bleiben unverändert erhalten.
 */
typealias Profile = JsonObject

operator fun Profile.invoke(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
fun Profile.on(key: String): Boolean = this(key) == "true"
fun Profile.with(vararg values: Pair<String, Any>): Profile = JsonObject(this + values.associate { (k, v) ->
    k to when (v) { is Boolean -> JsonPrimitive(v); is Int -> JsonPrimitive(v); else -> JsonPrimitive("$v") }
})

/** Auswahlmöglichkeiten des PCs; bleiben auf dem Handy gespeichert, damit das Zielformat auch ohne Verbindung wählbar ist. */
@Serializable
data class Options(
    val rev: String = "",
    val containers: List<Container> = emptyList(),
    val video: List<Codec> = emptyList(),
    val audio: List<AudioCodec> = emptyList(),
    val resolutions: List<Resolution> = emptyList(),
    val framerates: List<String> = emptyList(),
    val channels: List<String> = emptyList(),
    val presets: List<Preset> = emptyList(),
    val formats: List<String> = DEFAULT_FORMATS,
) {
    fun container(id: String) = containers.firstOrNull { it.id == id }

    /** Anderes Dateiformat; Codecs, die dort nicht möglich sind, werden wie am PC durch den ersten passenden ersetzt. */
    fun withContainer(p: Profile, id: String): Profile {
        val c = container(id) ?: return p
        val v = if (c.audioOnly) "none" else p("vcodec").takeIf { it in c.video && it != "none" } ?: c.video.first()
        val a = p("acodec").takeIf { it in c.audio } ?: c.audio.first()
        return withAudio(p.with("container" to id, "vcodec" to v, "encoderPref" to if (v == p("vcodec")) p("encoderPref") else "auto"), a)
    }

    fun withVideo(p: Profile, id: String): Profile = if (id == p("vcodec")) p else p.with("vcodec" to id, "encoderPref" to "auto")

    fun withAudio(p: Profile, id: String): Profile {
        if (id == p("acodec")) return p
        val max = audio.firstOrNull { it.id == id }?.maxChannels ?: 8
        val ch = p("channels").toIntOrNull()
        return p.with("acodec" to id, "audioBitrate" to "auto", "channels" to if (ch != null && ch > max) "auto" else p("channels").ifEmpty { "auto" })
    }
}

@Serializable data class Container(val id: String, val label: String, @SerialName("audio_only") val audioOnly: Boolean = false, val video: List<String> = emptyList(), val audio: List<String> = emptyList())
@Serializable data class Codec(val id: String, val label: String, val gpu: Boolean = false, val available: Boolean = true)
@Serializable data class AudioCodec(val id: String, val label: String, val lossless: Boolean = false, val bitrates: List<Int> = emptyList(), @SerialName("max_channels") val maxChannels: Int = 8)
@Serializable data class Resolution(val id: String, val w: Int, val h: Int)
@Serializable data class Preset(val id: String, val name: String, val own: Boolean = false, val profile: Profile)

val DEFAULT_FORMATS = listOf(
    "mp4", "m4v", "mkv", "webm", "mov", "3gp", "3g2", "avi", "ts", "mts", "m2ts", "mpg", "mpeg", "vob", "wmv", "asf", "flv", "f4v", "ogv", "mxf",
    "mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wav", "wma", "ac3", "eac3", "aif", "aiff", "amr", "mka",
)

/** Vorgaben für die gerade gesendeten Dateien. [profile] null = so, wie es am PC eingestellt ist. */
@Serializable
data class SendOptions(val profile: Profile? = null, val start: Boolean = true)

/* ------------------------------------------------------------------ Kopplung */

/** Welche Wege die App zum PC nehmen darf. */
enum class Mode { AUTO, LAN, TAILSCALE }

/** Der gekoppelte PC. */
@Serializable
data class Pc(
    val serverId: String,
    val name: String,
    val port: Int,
    val lan: List<String>,
    val tailscale: List<String>,
    val fingerprint: String,
    val token: String = "",
    val mode: Mode = Mode.AUTO,
)

/** Inhalt des QR-Codes: videokonverter://pair?d=<base64url(JSON)> */
data class PairLink(val pc: Pc, val code: String) {
    @Serializable
    private data class Raw(
        val v: Int, val n: String = "PC", val i: String, val p: Int,
        val l: List<String> = emptyList(), val t: List<String> = emptyList(), val f: String, val c: String,
    )

    companion object {
        const val SCHEME = "videokonverter"
        private val PATTERN = Regex("""videokonverter://pair\?d=([A-Za-z0-9_-]+)""")

        fun parse(text: String?): PairLink? {
            val data = PATTERN.find(text ?: return null)?.groupValues?.get(1) ?: return null
            return runCatching {
                val r = json.decodeFromString<Raw>(String(Base64.getUrlDecoder().decode(data), Charsets.UTF_8))
                require(r.v == 1 && r.p in 1..65535 && Base64.getUrlDecoder().decode(r.f).size == 32)
                PairLink(Pc(r.i, r.n, r.p, r.l, r.t, r.f), r.c)
            }.getOrNull()
        }
    }
}
