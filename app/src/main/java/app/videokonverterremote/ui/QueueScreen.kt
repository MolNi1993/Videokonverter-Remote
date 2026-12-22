package app.videokonverterremote.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.videokonverterremote.R
import app.videokonverterremote.data.Item
import app.videokonverterremote.data.PcFile
import app.videokonverterremote.data.SendOptions
import app.videokonverterremote.data.Snapshot
import app.videokonverterremote.net.Kind
import app.videokonverterremote.net.Transfer
import app.videokonverterremote.net.Transfers

@Composable
fun QueueScreen(c: Controller, online: Boolean, onBrowse: () -> Unit, onPlay: (PcFile) -> Unit) {
    val snap by c.snapshot.collectAsStateWithLifecycle()
    val transfers by c.transfers.collectAsStateWithLifecycle()
    val files by c.files.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var again by remember { mutableStateOf<Item?>(null) }
    val askNotify = rememberNotificationRequest()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { picked = it }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { picked = it }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "add") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Source(R.string.from_gallery, Icons.Outlined.PhotoLibrary, Modifier.weight(1f)) { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
                Source(R.string.from_files, Icons.Outlined.Folder, Modifier.weight(1f)) { picker.launch(arrayOf("video/*", "audio/*", "application/ogg")) }
                Source(R.string.from_pc, Icons.Outlined.Computer, Modifier.weight(1f), online && snap?.roots.orEmpty().isNotEmpty(), onBrowse)
            }
        }
        val s = snap
        items(transfers, key = { "t" + it.id }) { TransferRow(it, online, { c.cancelTransfer(it.id) }, { c.retryTransfer(it.id) }) }
        if (s != null) {
            item(key = "control") { ControlCard(s, online, c::action, askNotify) }
            items(s.sorted, key = { "i" + it.id }) { i ->
                val file = i.result?.let { k -> files?.firstOrNull { it.key == k } }
                ItemRow(c, i, online, file, { file?.let(onPlay) }, { again = i })
            }
            if (s.itemsTotal > s.items.size) item(key = "rest") { Small(stringResource(R.string.and_more, s.itemsTotal - s.items.size), Modifier.fillMaxWidth().padding(8.dp)) }
            if (s.items.any { it.finished }) item(key = "clear") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton({ c.action("clear_finished") }, enabled = online) { Text(stringResource(R.string.clear_finished)) }
                }
            }
        }
        if (s != null && s.items.isEmpty() && transfers.isEmpty() && s.preparing == 0) item(key = "empty") { Empty(stringResource(R.string.empty_title), stringResource(R.string.empty_text)) }
        if (s == null && online) item(key = "load") { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
    }
    if (picked.isNotEmpty()) {
        val list = locals(picked)
        SendSheet(c, stringResource(R.string.send_title), picked.size, c.sendDefaults(), null, { picked = emptyList() }, files = { LocalList(list, picked.size) }) { o ->
            askNotify(); c.addFiles(picked, o); picked = emptyList()
        }
    }
    again?.let { i ->
        SendSheet(c, stringResource(R.string.again_title), 1, SendOptions(i.profile, true), null, { again = null }, send = false, fixed = i.profile, files = { OneLine(i.name) }) { o ->
            c.item(i.id, "again", o); again = null
        }
    }
}

@Composable
private fun Source(label: Int, icon: ImageVector, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    FilledTonalButton(onClick, modifier.height(68.dp), enabled = enabled, shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, null); Spacer(Modifier.height(4.dp)); Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }

/** Läuft etwas: Fortschritt und Bedienung. Sonst: Startknopf, sobald etwas wartet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlCard(s: Snapshot, online: Boolean, onAction: (String) -> Unit, onStart: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val n = s.counts
    if (s.preparing > 0) Row(Modifier.padding(8.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); Small(pluralStringResource(R.plurals.reading, s.preparing, s.preparing))
    }
    if (n.running == 0 && n.held > 0 && !s.busy) {
        Button({ onStart(); onAction("start") }, Modifier.fillMaxWidth().height(56.dp), enabled = online) {
            Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.start_n, n.held + n.waiting))
        }
    } else if (s.status != "idle") Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)) {
        val paused = s.status == "paused"
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (paused) stringResource(R.string.st_paused) else stringResource(R.string.converting), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${(s.fraction * 100).toInt()} %", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator({ s.fraction }, Modifier.fillMaxWidth().height(8.dp), color = Amber, trackColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = .6f), gapSize = 0.dp, drawStopIndicator = {})
            Spacer(Modifier.height(10.dp))
            Text(listOfNotNull(stringResource(R.string.n_running, n.running), stringResource(R.string.n_waiting, n.waiting + n.held).takeIf { n.waiting + n.held > 0 }).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ onAction(if (paused) "resume" else "pause") }, enabled = online) {
                    Icon(if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (paused) R.string.resume else R.string.pause))
                }
                TextButton({ confirm = true }, enabled = online) { Text(stringResource(R.string.cancel_all)) }
            }
        }
    }
    if (confirm) Confirm(stringResource(R.string.cancel_all_q), R.string.cancel_all, R.string.keep_running, { confirm = false }) { onAction("cancel_all") }
}

@Composable
private fun ItemRow(c: Controller, i: Item, online: Boolean, file: PcFile?, onPlay: () -> Unit, onAgain: () -> Unit) = RowCard {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        Row(Modifier.clickable(file != null, onClick = onPlay).padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                PcPicture(c, "job-${i.id}", mapOf("job" to i.id), Transfers.isAudio(i.name) || i.error == "PROBE_FAILED", online, Modifier.size(80.dp, 50.dp), if (i.duration > 0) duration(i.duration.toInt()) else "")
                if (i.state == "done" || i.state == "error") Icon(if (i.state == "done") Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, null, Modifier.align(Alignment.TopStart).padding(4.dp).background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape).size(18.dp),
                    tint = if (i.state == "done") Done else MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(i.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                val state = buildList {
                    add(stringResource(stateText(i.state)))
                    if (i.active) add("${i.progress.toInt()} %")
                    if (i.state == "running") {
                        if (i.speed > 0) add("${String.format(java.util.Locale.getDefault(), "%.1f", i.speed)}×")
                        i.eta?.let { add(stringResource(R.string.eta, duration(it))) }
                    }
                    if (i.state == "done") {
                        if (i.sizeIn > 0 && i.sizeOut > 0) add("${size(ctx, i.sizeIn)} → ${size(ctx, i.sizeOut)}") else if (i.sizeOut > 0) add(size(ctx, i.sizeOut))
                        add(stringResource(R.string.took, duration(i.elapsed)))
                    }
                }
                Small(state.joinToString(" · "), color = if (i.state == "running") MaterialTheme.colorScheme.tertiary else faint)
                Small(listOfNotNull(i.target.ifEmpty { null }, if (i.active || i.state == "done") Regex("GPU|CPU").find(i.encoder)?.value else null).joinToString(" · "))
                val note = itemError(ctx, i)
                if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 4, overflow = TextOverflow.Ellipsis)
                else if (i.cpuFallback) Small(stringResource(R.string.cpu_fallback))
            }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more)) }
                DropdownMenu(menu, { menu = false }) {
                    @Composable
                    fun entry(label: Int, enabled: Boolean = online, action: () -> Unit) = DropdownMenuItem({ Text(stringResource(label)) }, { menu = false; action() }, enabled = enabled)
                    if (file != null) {
                        entry(R.string.play, true, onPlay)
                        entry(R.string.save_to_phone) { c.download(file) }
                        entry(R.string.share, true) { c.share(ctx, file) }
                    }
                    if (i.state == "running" || i.state == "waiting") entry(R.string.pause) { c.item(i.id, "pause") }
                    if (i.state == "paused" || i.state == "held") entry(if (i.state == "held") R.string.start else R.string.resume) { c.item(i.id, "resume") }
                    if (i.state == "waiting" || i.state == "held") { entry(R.string.up) { c.item(i.id, "up") }; entry(R.string.down) { c.item(i.id, "down") } }
                    if (!i.finished) entry(R.string.cancel) { c.item(i.id, "cancel") }
                    if ((i.state == "error" || i.state == "canceled") && i.error != "PROBE_FAILED") entry(R.string.try_again) { c.item(i.id, "retry") }
                    if (i.finished && i.profile != null && i.error != "PROBE_FAILED") entry(R.string.again, action = onAgain)
                    if (!i.active) entry(R.string.remove) { c.item(i.id, "remove") }
                }
            }
        }
        if (i.active) LinearProgressIndicator({ i.progress / 100 }, Modifier.fillMaxWidth().height(4.dp), color = Amber, gapSize = 0.dp, drawStopIndicator = {})
    }
}

@Composable
fun TransferRow(t: Transfer, online: Boolean, onCancel: () -> Unit, onRetry: () -> Unit) = RowCard {
    val ctx = LocalContext.current
    val failed = t.error.isNotEmpty()
    Column {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            StateIcon(if (t.kind == Kind.DOWNLOAD) Icons.Outlined.CloudDownload else Icons.Outlined.CloudUpload, if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                OneLine(t.name, bold = true)
                val state = when {
                    failed -> errorText(ctx, t.error)
                    t.preparing -> stringResource(R.string.preparing_files)
                    !t.running && !online -> stringResource(R.string.transfer_waiting)
                    !t.running -> stringResource(R.string.st_waiting)
                    t.kind == Kind.DOWNLOAD -> stringResource(R.string.downloading)
                    else -> stringResource(R.string.sending)
                }
                Small(listOfNotNull(state, if (t.running) "${(t.progress * 100).toInt()} %" else null, if (t.size > 0 && !failed) size(ctx, t.size) else null,
                    if (t.running && t.rate > 0) "${size(ctx, t.rate)}/s" else null).joinToString(" · "), color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (failed) TextButton(onRetry) { Text(stringResource(R.string.try_again)) }
            TextButton(onCancel) { Text(stringResource(if (failed) R.string.close else R.string.cancel)) }
        }
        if (t.running || t.preparing) LinearProgressIndicator({ t.progress }, Modifier.fillMaxWidth().height(4.dp), color = MaterialTheme.colorScheme.secondary, gapSize = 0.dp, drawStopIndicator = {})
    }
}
