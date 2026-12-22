package app.videokonverterremote.ui

import android.net.Uri
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.videokonverterremote.R
import app.videokonverterremote.data.Options
import app.videokonverterremote.data.Profile
import app.videokonverterremote.data.SendOptions
import app.videokonverterremote.data.json
import app.videokonverterremote.net.LinkState
import app.videokonverterremote.net.Transfers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Eine Datei auf dem Handy mit Anzeigename und Vorschaubild. */
class Local(val name: String, val size: Long, val image: ImageBitmap?)

/** Namen und Bilder der ausgewählten Dateien, außerhalb des Hauptthreads gelesen. */
@Composable
fun locals(uris: List<Uri>): List<Local> {
    val ctx = LocalContext.current
    val list by produceState(emptyList<Local>(), uris) {
        value = withContext(Dispatchers.IO) {
            uris.map { uri ->
                val name = Transfers.nameOf(ctx, uri)
                Local(name, Transfers.sizeOf(ctx, uri), if (Transfers.isAudio(name)) null else runCatching { ctx.contentResolver.loadThumbnail(uri, Size(256, 256), null).asImageBitmap() }.getOrNull())
            }
        }
    }
    return list
}

/**
 * Zielformat wählen und losschicken: nach der Dateiauswahl, beim Teilen, für Dateien vom PC und für „mit anderen
 * Einstellungen“. [preparing]: Fortschritt der Übernahme, null = noch nicht begonnen. [fixed]: Ausgangsformat ohne „wie am PC“.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SendSheet(c: Controller, title: String, count: Int, defaults: SendOptions, preparing: Float?, onClose: () -> Unit, send: Boolean = true, fixed: Profile? = null,
              files: @Composable () -> Unit = {}, onSend: (SendOptions) -> Unit) {
    val link by c.link.collectAsState()
    val options by c.options.collectAsState()
    val snap by c.snapshot.collectAsState()
    var text by rememberSaveable { mutableStateOf((fixed ?: defaults.profile)?.let { json.encodeToString(Profile.serializer(), it) }) }
    val own = text?.let { json.decodeFromString(Profile.serializer(), it) }
    fun set(p: Profile?) { text = p?.let { json.encodeToString(Profile.serializer(), it) } }
    val pc = snap?.settings?.profile?.takeIf { it.isNotEmpty() }
    var start by rememberSaveable { mutableStateOf(defaults.start) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val busy = preparing != null
    val o = options
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        if (editing && own != null && o != null) {
            BackHandler { editing = false }
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ editing = false }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
                    Text(stringResource(R.string.target_format), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { FormatEditor(own, o, ::set) }
                Spacer(Modifier.height(8.dp))
                Button({ editing = false }, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.apply)) }
            }
            return@ModalBottomSheet
        }
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                LinkChip(link) {}
            }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                files()
                if (send && link is LinkState.Offline) Small(stringResource(R.string.transfer_waiting) + ". " + stringResource(R.string.notify_waiting_text), Modifier.padding(vertical = 6.dp))
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.target_format), fontWeight = FontWeight.Medium)
                if (fixed == null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(own == null, { set(null) }, { Text(stringResource(R.string.as_on_pc)) }, enabled = !busy)
                    FilterChip(own != null, { if (own == null) { set(c.sendDefaults().profile ?: pc ?: o?.presets?.firstOrNull()?.profile); editing = text != null } }, { Text(stringResource(R.string.own_format)) },
                        enabled = !busy && o != null && (pc != null || o.presets.isNotEmpty()))
                }
                val shown = own ?: pc
                Text(if (shown != null) describe(shown, o) else stringResource(R.string.pc_format_unknown), Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (own != null && o != null) OutlinedButton({ editing = true }, enabled = !busy) {
                    Icon(Icons.Outlined.Tune, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.change_format))
                }
                SwitchRow(R.string.start_now, R.string.start_now_hint, start, !busy, Modifier.padding(top = 6.dp)) { start = it }
            }
            Spacer(Modifier.height(8.dp))
            Button({ onSend(SendOptions(own, start)) }, Modifier.fillMaxWidth().height(54.dp), enabled = count > 0 && !busy) {
                if (preparing != null) {
                    if (preparing > 0f) CircularProgressIndicator({ preparing }, Modifier.size(20.dp), strokeWidth = 2.dp) else CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else Icon(if (send) Icons.AutoMirrored.Outlined.Send else Icons.Outlined.PlayArrow, null)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(if (busy) R.string.preparing_files else if (send) R.string.send else if (start) R.string.convert else R.string.enqueue))
            }
        }
    }
}

/** Liste der zu sendenden Dateien im Sendefenster. */
@Composable
fun LocalList(list: List<Local>, total: Int) {
    val ctx = LocalContext.current
    if (list.isEmpty()) { CircularProgressIndicator(Modifier.padding(8.dp).size(22.dp), strokeWidth = 2.dp); return }
    list.take(6).forEach {
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Picture(it.image, Transfers.isAudio(it.name), Modifier.size(64.dp, 40.dp))
            Spacer(Modifier.width(12.dp))
            Column { OneLine(it.name); if (it.size > 0) Small(size(ctx, it.size)) }
        }
    }
    if (total > 6) Small(stringResource(R.string.and_more, total - 6), Modifier.padding(vertical = 4.dp))
}
