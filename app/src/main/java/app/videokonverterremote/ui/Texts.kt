package app.videokonverterremote.ui

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.videokonverterremote.R
import app.videokonverterremote.data.Item
import app.videokonverterremote.data.Options
import app.videokonverterremote.data.Profile
import app.videokonverterremote.data.invoke
import app.videokonverterremote.net.ApiException
import java.util.Locale

fun duration(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    val h = s / 3600
    return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, s / 60 % 60, s % 60) else String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60)
}

fun size(c: Context, bytes: Long): String = android.text.format.Formatter.formatShortFileSize(c, bytes)

fun date(c: Context, millis: Long): String = DateUtils.formatDateTime(c, millis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL)

private val ERRORS = mapOf(
    "wrong_state" to R.string.e_wrong_state, "unknown_item" to R.string.e_unknown_item, "output_folder" to R.string.e_output_folder, "unknown_folder" to R.string.e_unknown_folder,
    "forbidden" to R.string.e_unknown_folder, "no_media" to R.string.e_no_media, "too_many_files" to R.string.e_too_many_files, "not_readable" to R.string.e_not_readable,
    "app_busy" to R.string.e_app_busy, "stopping" to R.string.e_app_busy, "empty_file" to R.string.e_empty_file, "unsupported_type" to R.string.e_unsupported_type,
    "disk_full" to R.string.e_disk_full, "file_missing" to R.string.e_file_missing, "source_missing" to R.string.e_source_missing, "pairing_failed" to R.string.e_pairing_failed,
    "too_many_attempts" to R.string.e_too_many_attempts, "not_paired" to R.string.e_not_paired, "route_disabled" to R.string.e_route_disabled,
    "storage" to R.string.e_storage, "no_space" to R.string.e_no_space, "unreachable" to R.string.e_unreachable,
)

fun errorText(c: Context, code: String): String = ERRORS[code]?.let(c::getString) ?: c.getString(R.string.e_other, code)

fun errorText(c: Context, e: Throwable): String = errorText(c, if (e is ApiException) e.code else "unreachable")

fun stateText(state: String): Int = when (state) {
    "running" -> R.string.st_running
    "paused" -> R.string.st_paused
    "held" -> R.string.st_held
    "done" -> R.string.st_done
    "error" -> R.string.st_error
    "canceled" -> R.string.st_canceled
    "skipped" -> R.string.st_skipped
    else -> R.string.st_waiting
}

/** Fehler eines Auftrags: bekannte Kennungen in Worten, sonst die Meldung von FFmpeg. */
fun itemError(c: Context, it: Item): String = when (val e = it.error.substringBefore(':')) {
    "" -> ""
    "PROBE_FAILED", "NO_MEDIA_STREAMS" -> c.getString(R.string.e_not_readable)
    "NO_STREAMS" -> c.getString(R.string.err_no_streams)
    "EXISTS_SKIPPED" -> c.getString(R.string.err_exists)
    "OUTPUT_MISSING", "OUTPUT_EMPTY" -> c.getString(R.string.err_output)
    "NO_VIDEO_ENCODER", "HELPER_MISSING" -> c.getString(R.string.err_encoder)
    else -> if (e.isBlank()) "" else it.error
}

fun codecName(o: Options?, id: String, other: (Int) -> String): String = when (id) {
    "copy" -> other(R.string.codec_copy)
    "none" -> other(R.string.codec_none)
    else -> (o?.video?.firstOrNull { it.id == id }?.label ?: o?.audio?.firstOrNull { it.id == id }?.label ?: id.uppercase()).substringBefore(" / ")
}

val QUALITIES = listOf("veryhigh" to R.string.q_veryhigh, "high" to R.string.q_high, "medium" to R.string.q_medium, "low" to R.string.q_low, "verylow" to R.string.q_verylow)

/** Kurzbeschreibung eines Zielformats, z. B. „MP4 · H.265 · 1080p · Hoch · AAC“. */
@Composable
fun describe(p: Profile, o: Options?): String {
    val c = o?.container(p("container"))
    val v = p("vcodec")
    val a = p("acodec")
    val copy = stringResource(R.string.codec_copy_short)
    val real = v != "none" && v != "copy" && c?.audioOnly != true
    val quality = when {
        !real -> null
        p("bitrateMode") == "manual" -> rate(p("videoBitrate").toIntOrNull() ?: 0)
        p("quality") == "custom" -> "CQ ${p("qualityValue")}"
        else -> QUALITIES.firstOrNull { it.first == p("quality") }?.let { stringResource(it.second) }
    }
    return listOfNotNull(
        (c?.label ?: p("container").uppercase()).substringBefore(" ("),
        when { c?.audioOnly == true || v == "none" -> null; v == "copy" -> copy; else -> codecName(o, v) { "" } },
        p("resolution").takeIf { real && it != "original" }?.let { if (it == "custom") "${p("width")}×${p("height")}" else it },
        p("fps").takeIf { real && it != "original" }?.let { "${if (it == "custom") p("fpsCustom") else it} fps" },
        quality,
        when (a) { "none", c?.label?.lowercase() -> null; "copy" -> if (v == "copy") null else copy; else -> codecName(o, a) { "" } },
        p("audioBitrate").takeIf { it.isNotEmpty() && it != "auto" && a != "copy" && a != "none" }?.let { "$it kbit/s" },
    ).distinct().joinToString(" · ")
}

/** Datenrate in Mbit/s, unter 1 Mbit/s in kbit/s */
fun rate(kbit: Int): String = if (kbit < 1000) "$kbit kbit/s" else "${String.format(Locale.getDefault(), "%.1f", kbit / 1000f).removeSuffix(",0").removeSuffix(".0")} Mbit/s"
