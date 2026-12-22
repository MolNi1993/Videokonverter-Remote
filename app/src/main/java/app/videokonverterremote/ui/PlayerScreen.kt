package app.videokonverterremote.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import app.videokonverterremote.R
import app.videokonverterremote.data.PcFile

/** Spielt eine fertige Datei ab: vom Handy, wenn sie dort liegt, sonst direkt vom PC. Quer gehalten im Vollbild. */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(f: PcFile, c: Controller, snack: SnackbarHostState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val saved by c.saved.collectAsStateWithLifecycle()
    val transfers by c.transfers.collectAsStateWithLifecycle()
    val here = f.key in saved
    val moving = transfers.firstOrNull { it.key == f.key && it.error.isEmpty() }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var position by androidx.compose.runtime.saveable.rememberSaveable(f.key) { mutableStateOf(0L) }
    var problem by remember { mutableStateOf<String?>(null) }
    var round by remember { mutableIntStateOf(0) }
    val cannot = stringResource(R.string.cannot_play)
    val lost = stringResource(R.string.e_unreachable)

    LaunchedEffect(f.key, round) {
        problem = null
        val s = c.source(f) ?: run { problem = lost; return@LaunchedEffect }
        val data = if (s.client == null) DefaultDataSource.Factory(ctx) else OkHttpDataSource.Factory(s.client).setDefaultRequestProperties(mapOf("Authorization" to "Bearer ${s.token}"))
        player = ExoPlayer.Builder(ctx).setMediaSourceFactory(DefaultMediaSourceFactory(data)).setSeekBackIncrementMs(10_000).setSeekForwardIncrementMs(10_000).build().apply {
            setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            setHandleAudioBecomingNoisy(true)
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    position = currentPosition
                    problem = if (error.errorCode in 2000..2999) lost else cannot
                }
            })
            setMediaItem(MediaItem.fromUri(s.uri), position)
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(f.key, round) { onDispose { player?.let { position = it.currentPosition; it.release() }; player = null } }
    LifecycleStartEffect(f.key) { onStopOrDispose { player?.pause() } }
    BackHandler(onBack = onClose)

    val video: @Composable (Modifier) -> Unit = { m ->
        Box(m.background(Color.Black), contentAlignment = Alignment.Center) {
            val p = player
            val wrong = problem
            if (wrong != null) Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(wrong, color = Color.White, textAlign = TextAlign.Center)
                TextButton({ round++ }) { Text(stringResource(R.string.try_again), color = Amber) }
            } else if (p == null) CircularProgressIndicator(color = Amber)
            else AndroidView({ PlayerView(it).apply { setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING); setShowNextButton(false); setShowPreviousButton(false); keepScreenOn = true } },
                Modifier.fillMaxSize(), onRelease = { it.player = null }) { it.player = p }
        }
    }

    val full = f.video && LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val window = LocalActivity.current?.window
    DisposableEffect(full) {
        val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (full) { bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; bars?.hide(WindowInsetsCompat.Type.systemBars()) }
        onDispose { bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    if (full) { video(Modifier.fillMaxSize()); return }

    Scaffold(
        topBar = { TopAppBar(title = { OneLine(f.name) }, navigationIcon = { IconButton(onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) } }) },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            video(Modifier.fillMaxWidth().aspectRatio(if (f.video) 16f / 9 else 16f / 7))
            Column(Modifier.padding(16.dp)) {
                Text(f.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Small(listOfNotNull(f.target.ifEmpty { null }, if (f.duration > 0) duration(f.duration.toInt()) else null).joinToString(" · "))
                Small(if (f.sizeIn > 0) "${size(ctx, f.sizeIn)} → ${size(ctx, f.size)}${saving(f)}" else size(ctx, f.size))
                Small(date(ctx, f.time) + if (here) " · ${stringResource(R.string.on_phone)}" else "")
                Spacer(Modifier.height(16.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!here) Button({ c.download(f) }, enabled = moving == null) { Icon(Icons.Outlined.Download, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.save_to_phone)) }
                    else Button({ c.openSaved(ctx, f) }) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.open_with)) }
                    OutlinedButton({ c.share(ctx, f) }, enabled = moving == null) { Icon(Icons.Outlined.Share, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.share)) }
                }
                if (moving != null) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator({ moving.progress }, Modifier.fillMaxWidth().height(6.dp), color = MaterialTheme.colorScheme.secondary, gapSize = 0.dp, drawStopIndicator = {})
                    Small("${stringResource(R.string.downloading)} · ${(moving.progress * 100).toInt()} %", Modifier.padding(top = 4.dp))
                }
                if (f.video) Small(stringResource(R.string.rotate_hint), Modifier.padding(top = 16.dp))
            }
        }
    }
}

private fun saving(f: PcFile): String { val p = ((f.size - f.sizeIn) * 100 / f.sizeIn).toInt(); return if (p == 0) "" else " (${if (p > 0) "+" else "−"}${kotlin.math.abs(p)} %)" }
