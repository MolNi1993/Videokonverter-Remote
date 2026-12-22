package app.videokonverterremote.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.videokonverterremote.Language
import app.videokonverterremote.R
import app.videokonverterremote.app
import app.videokonverterremote.net.LinkState
import app.videokonverterremote.service.Notifications

enum class Tab(val id: String) { QUEUE("queue"), LIBRARY("library"), SETTINGS("settings") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteApp(c: Controller, wantedTab: MutableState<String?>) {
    val pc by c.pc.collectAsStateWithLifecycle()
    val link by c.link.collectAsStateWithLifecycle()
    val pairing by c.pairing.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(Tab.QUEUE) }
    var playing by rememberSaveable { mutableStateOf<String?>(null) }
    var browsing by rememberSaveable { mutableStateOf(false) }
    val files by c.files.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { c.messages.collect { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(it, duration = if (it.length > 60) SnackbarDuration.Long else SnackbarDuration.Short, withDismissAction = true) } }
    LaunchedEffect(wantedTab.value) {
        Tab.entries.firstOrNull { it.id == wantedTab.value }?.let { tab = it }
        wantedTab.value = null
    }

    val ctx = LocalContext.current
    val activity = LocalActivity.current
    if (!Language.chosen(ctx)) {
        Scaffold { pad -> LanguageScreen(Modifier.padding(pad)) { Language.choose(ctx.app, it); activity?.recreate() } }
        return
    }
    val current = pc
    if (current == null) {
        Scaffold(snackbarHost = { SnackbarHost(snack) }) { pad -> PairScreen(Modifier.padding(pad), pairing, c::pair, c) }
        return
    }
    val open = files?.firstOrNull { it.key == playing }
    if (open != null) {
        PlayerScreen(open, c, snack) { playing = null }
        return
    }
    if (browsing) {
        BrowseScreen(c, snack) { browsing = false }
        return
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_title), fontWeight = FontWeight.SemiBold) },
                actions = { LinkChip(link) { tab = Tab.SETTINGS }; Spacer(Modifier.width(12.dp)) },
            )
        },
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            Column {
                NavigationBar {
                    listOf(
                        Triple(Tab.QUEUE, R.string.tab_queue, Icons.AutoMirrored.Outlined.PlaylistPlay),
                        Triple(Tab.LIBRARY, R.string.tab_library, Icons.Outlined.VideoLibrary),
                        Triple(Tab.SETTINGS, R.string.tab_settings, Icons.Outlined.Tune),
                    ).forEach { (t, label, icon) ->
                        NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = { Icon(icon, null) }, label = { Text(stringResource(label)) })
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                (link as? LinkState.Offline)?.let { OfflineCard(it.reason, c) }
                when (tab) {
                    Tab.QUEUE -> QueueScreen(c, link is LinkState.Online, { browsing = true }) { playing = it.key }
                    Tab.LIBRARY -> ResultsScreen(c, link is LinkState.Online) { playing = it.key }
                    Tab.SETTINGS -> SettingsScreen(c, current, link is LinkState.Online)
                }
            }
        }
    }
}

@Composable
fun LinkChip(link: LinkState, onClick: () -> Unit) {
    val (label, color) = when (link) {
        is LinkState.Online -> when (link.route) {
            "tailscale" -> R.string.route_tailscale
            "local" -> R.string.route_local
            else -> R.string.route_lan
        } to Done
        is LinkState.Offline -> R.string.offline to MaterialTheme.colorScheme.error
        else -> R.string.connecting to MaterialTheme.colorScheme.outline
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(9.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun OfflineCard(reason: String, c: Controller) {
    val ctx = LocalContext.current
    val (title, text) = when (reason) {
        "no_network" -> R.string.off_no_network to R.string.off_no_network_text
        "wrong_pc" -> R.string.off_wrong_pc to R.string.off_wrong_pc_text
        "not_paired" -> R.string.off_not_paired to R.string.off_not_paired_text
        "no_tailscale" -> R.string.off_no_tailscale to R.string.off_no_tailscale_text
        else -> R.string.off_unreachable to R.string.off_unreachable_text
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (reason == "not_paired" || reason == "wrong_pc") Button(c::unpair) { Text(stringResource(R.string.pair_again)) }
                else Button(c::retry) { Text(stringResource(R.string.retry)) }
                if (reason == "unreachable" && c.tailscaleInstalled) TextButton({ c.openTailscale(ctx) }) { Text(stringResource(R.string.open_tailscale)) }
            }
        }
    }
}

/** Liefert eine Funktion, die vor der ersten Übertragung einmal nach der Benachrichtigungs-Erlaubnis fragt. */
@Composable
fun rememberNotificationRequest(): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var asked by rememberSaveable { mutableStateOf(false) }
    return {
        if (Build.VERSION.SDK_INT >= 33 && !asked && !Notifications.allowed(ctx)) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
