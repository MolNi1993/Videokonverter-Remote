package app.videokonverterremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.videokonverterremote.R
import app.videokonverterremote.data.Options
import app.videokonverterremote.data.Profile
import app.videokonverterremote.data.invoke
import app.videokonverterremote.data.on
import app.videokonverterremote.data.with
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<Pair<String, String>>, value: String, onPick: (String) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, name) -> FilterChip(id == value, { if (id != value) onPick(id) }, { Text(name) }) }
    }

@Composable
private fun Head(text: Int) {
    HorizontalDivider(Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
    Text(stringResource(text), Modifier.padding(top = 12.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
}

/** Zielformat einstellen. Angeboten wird nur, was der PC kodieren und das Dateiformat aufnehmen kann. */
@Composable
fun FormatEditor(p: Profile, o: Options, onChange: (Profile) -> Unit) {
    var more by rememberSaveable { mutableStateOf(false) }
    val container = o.container(p("container"))
    val v = p("vcodec")
    val a = p("acodec")
    val audioOnly = container?.audioOnly == true
    val encode = !audioOnly && v != "copy" && v != "none"
    val copy = stringResource(R.string.codec_copy)
    val noVideo = stringResource(R.string.no_video)
    val noAudio = stringResource(R.string.no_audio)
    val unavailable = stringResource(R.string.not_on_pc)
    Column {
        fun same(q: Profile) = q.filterKeys { it != "hwMode" && it != "speed" && it != "encoderPref" }.mapValues { it.value.toString().trim('"') } ==
            p.filterKeys { it != "hwMode" && it != "speed" && it != "encoderPref" && it in q }.mapValues { it.value.toString().trim('"') }
        Pick(stringResource(R.string.preset), o.presets.map { Choice(it.id, if (it.own) "★ ${it.name}" else it.name) }, o.presets.firstOrNull { same(it.profile) }?.id.orEmpty(),
            other = stringResource(R.string.preset_none)) { id -> o.presets.firstOrNull { it.id == id }?.let { onChange(it.profile.with("hwMode" to p("hwMode"), "speed" to p("speed"))) } }
        val soundOnly = stringResource(R.string.sound_only)
        Pick(stringResource(R.string.container), o.containers.map { Choice(it.id, it.label, if (it.audioOnly) soundOnly else "") }, p("container")) { onChange(o.withContainer(p, it)) }

        if (!audioOnly) {
            Head(R.string.video)
            Pick(stringResource(R.string.codec), container?.video.orEmpty().map { id ->
                val c = o.video.firstOrNull { it.id == id }
                when (id) {
                    "copy" -> Choice(id, copy, stringResource(R.string.codec_copy_hint))
                    "none" -> Choice(id, noVideo)
                    else -> Choice(id, c?.label ?: id, if (c?.available == false) unavailable else if (c?.gpu == true) "GPU" else "", c?.available != false)
                }
            }, v) { onChange(o.withVideo(p, it)) }
        }
        if (encode) {
            val manual = p("bitrateMode") == "manual"
            Text(stringResource(R.string.quality), Modifier.padding(top = 8.dp))
            val steps = QUALITIES.map { it.first to stringResource(it.second) } + listOfNotNull(if (p("quality") == "custom") "custom" to "CQ ${p("qualityValue")}" else null) + ("bitrate" to stringResource(R.string.q_bitrate))
            Chips(steps, if (manual) "bitrate" else p("quality")) {
                onChange(if (it == "bitrate") p.with("bitrateMode" to "manual", "rateControl" to "vbr") else p.with("bitrateMode" to "auto", "quality" to it))
            }
            if (manual) {
                val kbit = p("videoBitrate").toIntOrNull() ?: 8000
                var text by remember { mutableStateOf(String.format(Locale.getDefault(), "%.1f", kbit / 1000f)) }
                OutlinedTextField(text, { t ->
                    text = t
                    t.replace(',', '.').toFloatOrNull()?.let { (it * 1000).toInt() }?.takeIf { it in 50..800_000 }?.let { onChange(p.with("videoBitrate" to it, "maxBitrate" to "")) }
                }, Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("bitrate"), label = { Text(stringResource(R.string.bitrate)) }, singleLine = true,
                    isError = text.replace(',', '.').toFloatOrNull()?.let { it * 1000 in 50f..800_000f } != true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            }
            val original = stringResource(R.string.original)
            val custom = p("resolution") == "custom"
            Pick(stringResource(R.string.resolution), listOf(Choice("original", original)) + o.resolutions.map { Choice(it.id, it.id, "${it.w} × ${it.h}") } +
                listOfNotNull(if (custom) Choice("custom", "${p("width")} × ${p("height")}") else null), p("resolution")) { onChange(p.with("resolution" to it, "keepOriginalRes" to (it == "original"))) }
            Pick(stringResource(R.string.framerate), listOf(Choice("original", original)) + o.framerates.map { Choice(it, "$it fps") } +
                listOfNotNull(if (p("fps") == "custom") Choice("custom", "${p("fpsCustom")} fps") else null), p("fps")) { onChange(p.with("fps" to it)) }
            Pick(stringResource(R.string.hardware), listOf(Choice("auto", stringResource(R.string.hw_auto)), Choice("gpu", stringResource(R.string.hw_gpu)), Choice("cpu", stringResource(R.string.hw_cpu))), p("hwMode")) {
                onChange(p.with("hwMode" to it, "encoderPref" to "auto"))
            }
            Text(stringResource(R.string.speed), Modifier.padding(top = 8.dp))
            Chips(listOf("fastest" to stringResource(R.string.sp_fastest), "balanced" to stringResource(R.string.sp_balanced), "quality" to stringResource(R.string.sp_quality)), p("speed")) { onChange(p.with("speed" to it)) }
        }

        Head(R.string.audio)
        val codec = o.audio.firstOrNull { it.id == a }
        Pick(stringResource(R.string.codec), container?.audio.orEmpty().map { id ->
            when (id) { "copy" -> Choice(id, copy); "none" -> Choice(id, noAudio); else -> Choice(id, o.audio.firstOrNull { it.id == id }?.label ?: id) }
        }.filter { it.id != "none" || v != "none" }, a) { onChange(o.withAudio(p, it)) }
        if (codec != null) {
            if (codec.bitrates.isNotEmpty()) Pick(stringResource(R.string.audio_bitrate), listOf(Choice("auto", stringResource(R.string.automatic))) + codec.bitrates.map { Choice("$it", "$it kbit/s") }, p("audioBitrate")) { onChange(p.with("audioBitrate" to it)) }
            Pick(stringResource(R.string.channels), listOf(Choice("auto", stringResource(R.string.ch_auto))) + o.channels.filter { it.toInt() <= codec.maxChannels }.map { Choice(it, channelName(it)) }, p("channels")) { onChange(p.with("channels" to it)) }
        }

        TextButton({ more = !more }) { Text(stringResource(if (more) R.string.less_options else R.string.more_options), fontWeight = FontWeight.Medium) }
        if (more) {
            if (encode) {
                Pick(stringResource(R.string.aspect), listOf(Choice("original", stringResource(R.string.original))) + listOf("16:9", "9:16", "4:3", "1:1", "4:5", "21:9", "3:2", "2.39:1").map { Choice(it, it) } +
                    listOfNotNull(if (p("aspect") == "custom") Choice("custom", p("aspectCustom")) else null), p("aspect")) { onChange(p.with("aspect" to it)) }
                if (p("aspect") != "original") Chips(listOf("pad" to stringResource(R.string.as_pad), "crop" to stringResource(R.string.as_crop), "stretch" to stringResource(R.string.as_stretch)), p("aspectMode")) { onChange(p.with("aspectMode" to it)) }
                if (v != "apv") Pick(stringResource(R.string.bit_depth), listOf(Choice("auto", stringResource(R.string.automatic)), Choice("8", "8 Bit"), Choice("10", "10 Bit")), p("bitDepth")) { onChange(p.with("bitDepth" to it)) }
            }
            if (!audioOnly) {
                SwitchRow(R.string.all_audio, null, p.on("allAudioTracks")) { onChange(p.with("allAudioTracks" to it)) }
                SwitchRow(R.string.subtitles, null, p.on("copySubtitles")) { onChange(p.with("copySubtitles" to it)) }
            }
            SwitchRow(R.string.metadata, R.string.metadata_hint, p.on("copyMetadata")) { onChange(p.with("copyMetadata" to it)) }
        }
    }
}

@Composable
private fun channelName(n: String): String = when (n) {
    "1" -> stringResource(R.string.ch_mono)
    "2" -> stringResource(R.string.ch_stereo)
    "6" -> "5.1"
    "8" -> "7.1"
    else -> n
}
