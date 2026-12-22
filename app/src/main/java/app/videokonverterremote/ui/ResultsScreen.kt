package app.videokonverterremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.videokonverterremote.R
import app.videokonverterremote.data.PcFile

/** Alle fertigen Dateien: ansehen, aufs Handy laden, teilen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(c: Controller, online: Boolean, onPlay: (PcFile) -> Unit) {
    val list by c.files.collectAsStateWithLifecycle()
    val saved by c.saved.collectAsStateWithLifecycle()
    val transfers by c.transfers.collectAsStateWithLifecycle()
    val loading by c.loadingLibrary.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val ctx = LocalContext.current
    LaunchedEffect(online) { if (online) c.loadLibrary() }
    PullToRefreshBox(loading && list != null, c::loadLibrary, Modifier.fillMaxSize()) {
        val all = list.orEmpty()
        val shown = if (query.isBlank()) all else all.filter { it.name.contains(query.trim(), ignoreCase = true) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (all.size > 5) item(key = "search") {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().testTag("search"), singleLine = true, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    placeholder = { Text(stringResource(R.string.search)) }, shape = RoundedCornerShape(50))
            }
            if (!online && all.any { it.key !in saved }) item(key = "offline") { Hint(stringResource(R.string.library_offline)) }
            if (list == null) item(key = "load") {
                if (online) Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } else Empty(null, stringResource(R.string.library_none))
            } else if (shown.isEmpty()) item(key = "empty") { Empty(null, stringResource(if (all.isEmpty()) R.string.library_empty else R.string.no_hits)) }
            items(shown, key = { it.key }) { f ->
                val here = f.key in saved
                val moving = transfers.firstOrNull { it.key == f.key }
                RowCard {
                    Row(Modifier.clickable(online || here) { onPlay(f) }.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        PcPicture(c, f.key, mapOf("file" to f.key), !f.video, online, Modifier.size(96.dp, 58.dp), if (f.duration > 0) duration(f.duration.toInt()) else "")
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Small("${date(ctx, f.time)} · ${size(ctx, f.size)}")
                            Small(listOfNotNull(f.target.ifEmpty { null }, if (here) stringResource(R.string.on_phone) else null).joinToString(" · "))
                        }
                        if (moving != null && moving.error.isEmpty()) Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            if (moving.progress > 0f) CircularProgressIndicator({ moving.progress }, Modifier.size(24.dp), strokeWidth = 3.dp) else CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                        } else if (here) IconButton({ c.share(ctx, f) }) { Icon(Icons.Outlined.Share, stringResource(R.string.share)) }
                        else IconButton({ c.download(f) }) { Icon(Icons.Outlined.Download, stringResource(R.string.save_to_phone)) }
                    }
                }
            }
        }
    }
}
