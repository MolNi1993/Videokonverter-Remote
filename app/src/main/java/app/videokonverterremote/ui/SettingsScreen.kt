package app.videokonverterremote.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.videokonverterremote.BuildConfig
import app.videokonverterremote.Language
import app.videokonverterremote.R
import app.videokonverterremote.app
import app.videokonverterremote.data.Mode
import app.videokonverterremote.data.Options
import app.videokonverterremote.data.Pc
import app.videokonverterremote.data.Profile
import kotlinx.serialization.json.JsonPrimitive

@Composable
fun SettingsScreen(c: Controller, pc: Pc, online: Boolean) {
    val snap by c.snapshot.collectAsStateWithLifecycle()
    val options by c.options.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val activity = LocalActivity.current
    var unpair by remember { mutableStateOf(false) }
    var format by remember { mutableStateOf<Profile?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp, 16.dp, 96.dp)) {
        val s = snap
        if (!online) Hint(stringResource(R.string.settings_offline))
        if (s != null) {
            val set = s.settings
            val side = Modifier.padding(horizontal = 16.dp)
            Section(R.string.pc_section, stringResource(R.string.pc_note)) {
                Row(Modifier.fillMaxWidth().clickable(online && options != null) { format = set.profile }.padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.target_format))
                        Text(describe(set.profile, options), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Outlined.Tune, null)
                }
                Pick(stringResource(R.string.parallel), listOf(1, 2, 3, 4, 5, 6, 8).map { Choice("$it", "$it") }, "${set.parallel}", online, side) { c.set(mapOf("parallel" to JsonPrimitive(it.toInt()))) }
                Pick(stringResource(R.string.collision), listOf(Choice("rename", stringResource(R.string.co_rename)), Choice("overwrite", stringResource(R.string.co_overwrite)), Choice("skip", stringResource(R.string.co_skip))),
                    set.collision, online, side) { c.set(mapOf("collision" to JsonPrimitive(it))) }
                Pick(stringResource(R.string.after), listOf(Choice("nothing", stringResource(R.string.af_nothing)), Choice("open", stringResource(R.string.af_open)),
                    Choice("sleep", stringResource(R.string.af_sleep), stringResource(R.string.af_off_hint)), Choice("shutdown", stringResource(R.string.af_shutdown), stringResource(R.string.af_off_hint))),
                    set.after, online, side) { c.set(mapOf("after" to JsonPrimitive(it))) }
                if (s.gpu.isNotEmpty()) Small("GPU: ${s.gpu}", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }
        }
        Section(R.string.connection_section) {
            listOf(Triple(Mode.AUTO, R.string.mode_auto, R.string.mode_auto_text), Triple(Mode.LAN, R.string.mode_lan, R.string.mode_lan_text),
                Triple(Mode.TAILSCALE, R.string.mode_tailscale, R.string.mode_tailscale_text)).forEach { (m, title, text) ->
                Row(Modifier.fillMaxWidth().selectable(pc.mode == m) { c.mode(m) }.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(pc.mode == m, null, Modifier.padding(8.dp))
                    Column {
                        Text(stringResource(title))
                        Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.addresses), fontWeight = FontWeight.Medium)
                val none = stringResource(R.string.none)
                Text("${stringResource(R.string.route_lan)}: ${pc.lan.joinToString(", ").ifEmpty { none }}\n${stringResource(R.string.route_tailscale)}: ${pc.tailscale.joinToString(", ").ifEmpty { none }}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (pc.tailscale.isEmpty() || !c.tailscaleInstalled) {
                Text(stringResource(R.string.tailscale_missing), Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.padding(horizontal = 4.dp)) {
                TextButton(c::retry) { Text(stringResource(R.string.retry)) }
                TextButton({ c.openTailscale(ctx) }) { Text(stringResource(if (c.tailscaleInstalled) R.string.open_tailscale else R.string.get_tailscale)) }
            }
            TextButton({ unpair = true }, Modifier.padding(horizontal = 4.dp)) { Text(stringResource(R.string.unpair), color = MaterialTheme.colorScheme.error) }
        }
        Section(R.string.app_section) {
            Pick(stringResource(R.string.app_language), Language.ALL.map { Choice(it.first, it.second) }, Language.code(ctx), true, Modifier.padding(horizontal = 16.dp)) { Language.choose(ctx.app, it); activity?.recreate() }
            if (BuildConfig.SOURCE_URL.isNotEmpty()) TextButton({ c.openLink(ctx, BuildConfig.SOURCE_URL) }, Modifier.padding(horizontal = 4.dp)) { Text(stringResource(R.string.source_code)) }
        }
        Text(stringResource(R.string.about, stringResource(R.string.app_name), BuildConfig.VERSION_NAME, listOf(pc.name, s?.version.orEmpty()).filter { it.isNotEmpty() }.joinToString(", ")),
            Modifier.fillMaxWidth().padding(8.dp, 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val o = options
    format?.let { p -> if (o != null) FormatSheet(p, o, { format = null }) { c.set(mapOf("profile" to it)); format = null } }
    if (unpair) Confirm(stringResource(R.string.unpair_q, pc.name), R.string.unpair, R.string.cancel, { unpair = false }, c::unpair)
}

/** Zielformat des PCs ändern. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormatSheet(start: Profile, o: Options, onClose: () -> Unit, onSave: (Profile) -> Unit) {
    var p by remember { mutableStateOf(start) }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
            Text(stringResource(R.string.target_format), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { FormatEditor(p, o) { p = it } }
            Spacer(Modifier.height(8.dp))
            Button({ onSave(p) }, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.save_on_pc)) }
        }
    }
}
