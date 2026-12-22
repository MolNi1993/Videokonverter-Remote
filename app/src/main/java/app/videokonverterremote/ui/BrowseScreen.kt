package app.videokonverterremote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.videokonverterremote.R
import app.videokonverterremote.data.Listing
import app.videokonverterremote.net.LinkState
import app.videokonverterremote.net.Transfers

/** Freigegebene Ordner des PCs: Videos ansehen, auswählen und dort konvertieren lassen, ohne sie zu übertragen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(c: Controller, snack: SnackbarHostState, onClose: () -> Unit) {
    val snap by c.snapshot.collectAsStateWithLifecycle()
    val link by c.link.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val roots = snap?.roots.orEmpty()
    var root by rememberSaveable { mutableIntStateOf(if (roots.size == 1) roots[0].i else -1) }
    var path by rememberSaveable { mutableStateOf("") }
    var list by remember { mutableStateOf<Listing?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var again by remember { mutableIntStateOf(0) }
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) } // Pfade ab dem freigegebenen Ordner
    var sending by rememberSaveable { mutableStateOf(false) }
    val online = link is LinkState.Online
    LaunchedEffect(root, path, again, online) {
        if (root < 0) return@LaunchedEffect
        error = null
        try { list = c.browse(root, path) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = errorText(ctx, e) }
    }
    fun open(r: Int, p: String) { if (r != root) chosen = emptyList(); root = r; path = p; list = null }
    fun up() = when {
        root >= 0 && path.isNotEmpty() -> open(root, path.substringBeforeLast('/', ""))
        root >= 0 && roots.size > 1 -> open(-1, "")
        else -> onClose()
    }
    fun full(name: String) = if (path.isEmpty()) name else "$path/$name"
    fun toggle(p: String) { chosen = if (p in chosen) chosen - p else chosen + p }
    BackHandler(onBack = ::up)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        OneLine(if (root < 0) stringResource(R.string.from_pc_title) else if (path.isEmpty()) roots.firstOrNull { it.i == root }?.name.orEmpty() else path.substringAfterLast('/'), bold = true)
                        if (path.isNotEmpty()) Small((listOf(roots.firstOrNull { it.i == root }?.name.orEmpty()) + path.split('/').dropLast(1)).joinToString(" › "))
                    }
                },
                navigationIcon = { IconButton(::up) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    val names = list?.files.orEmpty().map { full(it.name) }
                    if (names.isNotEmpty()) TextButton({ chosen = if (chosen.containsAll(names)) chosen - names.toSet() else (chosen + names).distinct() }) {
                        Text(stringResource(if (chosen.containsAll(names)) R.string.select_none else R.string.select_all))
                    }
                },
            )
        },
        bottomBar = {
            if (chosen.isNotEmpty()) Button({ sending = true }, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp).height(54.dp), enabled = online) {
                Text(pluralStringResource(R.plurals.convert_n, chosen.size, chosen.size))
            }
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (root < 0) items(roots, key = { it.i }) { r -> FolderRow(r.name, null) { open(r.i, "") } }
            val l = list
            when {
                root < 0 -> Unit
                error != null -> item { Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(error.orEmpty()); TextButton({ again++ }) { Text(stringResource(R.string.try_again)) } } }
                l == null -> item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                l.folders.isEmpty() && l.files.isEmpty() -> item { Empty(null, stringResource(R.string.folder_empty)) }
                else -> {
                    items(l.folders, key = { "d" + it.name }) { f -> FolderRow(f.name, full(f.name) in chosen, { toggle(full(f.name)) }) { open(root, full(f.name)) } }
                    items(l.files, key = { "f" + it.name }) { f ->
                        val p = full(f.name)
                        Row(Modifier.fillMaxWidth().clickable { toggle(p) }.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            PcPicture(c, "pc-$root-$p-${f.time}-${f.size}", mapOf("root" to "$root", "path" to p), Transfers.isAudio(f.name), online, Modifier.size(80.dp, 50.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.name, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                Small("${date(ctx, f.time)} · ${size(ctx, f.size)}")
                            }
                            Checkbox(p in chosen, { toggle(p) })
                        }
                    }
                }
            }
        }
    }
    if (sending) SendSheet(c, stringResource(R.string.convert_on_pc), chosen.size, c.sendDefaults(), null, { sending = false }, send = false, files = {
        chosen.take(5).forEach { OneLine(it.substringAfterLast('/'), Modifier.padding(vertical = 3.dp)) }
        if (chosen.size > 5) Small(stringResource(R.string.and_more, chosen.size - 5))
    }) { o ->
        sending = false
        c.convert(root, chosen, o) { ok -> if (ok) onClose() }
    }
}

/** [selected] null = nicht auswählbar */
@Composable
private fun FolderRow(name: String, selected: Boolean?, onSelect: () -> Unit = {}, onOpen: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(80.dp, 44.dp), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Folder, null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.tertiary) }
        Spacer(Modifier.width(12.dp))
        OneLine(name, Modifier.weight(1f), bold = true)
        if (selected != null) Checkbox(selected, { onSelect() })
    }
