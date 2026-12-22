package app.videokonverterremote

import app.videokonverterremote.data.AudioCodec
import app.videokonverterremote.data.Codec
import app.videokonverterremote.data.Container
import app.videokonverterremote.data.Item
import app.videokonverterremote.data.Options
import app.videokonverterremote.data.PairLink
import app.videokonverterremote.data.Profile
import app.videokonverterremote.data.Snapshot
import app.videokonverterremote.data.invoke
import app.videokonverterremote.data.json
import app.videokonverterremote.data.on
import app.videokonverterremote.data.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DataTest {
    private val options = Options(
        containers = listOf(
            Container("mp4", "MP4", false, listOf("h264", "hevc", "copy", "none"), listOf("aac", "opus", "copy", "none")),
            Container("webm", "WebM", false, listOf("av1", "vp9"), listOf("opus", "vorbis")),
            Container("mp3", "MP3", true, listOf("none"), listOf("mp3")),
        ),
        video = listOf(Codec("h264", "H.264 / AVC"), Codec("av1", "AV1")),
        audio = listOf(AudioCodec("aac", "AAC-LC", maxChannels = 8), AudioCodec("mp3", "MP3", maxChannels = 2)),
    )
    private val profile = json.decodeFromString<Profile>("""{"container":"mp4","vcodec":"h264","encoderPref":"h264_nvenc","acodec":"aac","audioBitrate":"320","channels":"6","width":"","copySubtitles":true,"aspectCustom":"16:9"}""")

    @Test
    fun `fremde QR-Codes werden abgelehnt`() {
        for (t in listOf(null, "", "https://example.org", "videokonverter://pair?d=AAAA", "videokonverter://pair?d=", "transkriptor://pair?d=AAAA")) assertEquals(null, PairLink.parse(t))
    }

    @Test
    fun `anderes Dateiformat ersetzt nur unpassende Codecs`() {
        val webm = options.withContainer(profile, "webm")
        assertEquals(listOf("webm", "av1", "auto", "opus", "auto"), listOf("container", "vcodec", "encoderPref", "acodec", "audioBitrate").map { webm(it) })
        assertEquals("16:9", webm("aspectCustom"))
        assertTrue(webm.on("copySubtitles"))
        val mp3 = options.withContainer(profile, "mp3")
        assertEquals(listOf("none", "mp3", "auto"), listOf("vcodec", "acodec", "channels").map { mp3(it) })
        assertEquals("h264_nvenc", options.withContainer(profile, "mp4")("encoderPref"))
    }

    @Test
    fun `Zielformat bleibt beim Senden erhalten`() {
        assertEquals("""{"container":"mkv","width":"","x":5}""", json.decodeFromString<Profile>("""{"container":"mp4","width":""}""").with("container" to "mkv", "x" to 5).toString())
    }

    @Test
    fun `Zustand mit unbekannten und fehlenden Feldern`() {
        val s = json.decodeFromString<Snapshot>("""{"rev":3,"neu":[1],"status":"running","items":[{"id":"a","state":"running","progress":12.5,"eta":null,"profile":null,"result":null},{"id":"b","state":"skipped"}],"settings":{"profile":{"container":"mp4","width":1}}}""")
        assertTrue(s.busy && s.items[0].active && s.items[1].finished)
        val l = s.copy(items = listOf("done", "waiting", "running", "held", "error").map { Item(id = it, state = it) }).sorted
        assertEquals(listOf("running", "waiting", "held", "error", "done"), l.map { it.id })
        assertEquals("1", s.settings.profile("width"))
    }
}
