package app.videokonverterremote.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import app.videokonverterremote.BuildConfig
import app.videokonverterremote.Language
import app.videokonverterremote.R

@Composable
fun AppLogo(size: Int = 96) = Box(
    Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.24).dp))
        .background(Brush.linearGradient(listOf(Color(0xFF2D3550), Color(0xFF141927)))),
    contentAlignment = Alignment.Center,
) { Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size((size * 1.35).dp)) }

/** Sprachauswahl beim ersten Start. */
@Composable
fun LanguageScreen(modifier: Modifier, onPick: (String) -> Unit) = Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Spacer(Modifier.height(24.dp))
    AppLogo()
    Spacer(Modifier.height(24.dp))
    Text(stringResource(R.string.choose_language), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    Language.ALL.forEach { (code, name) ->
        FilledTonalButton({ onPick(code) }, Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(vertical = 3.dp)) { Text(name, style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
fun PairScreen(modifier: Modifier, busy: Boolean, onCode: (String?) -> Unit, c: Controller?) {
    val ctx = LocalContext.current
    var paste by rememberSaveable { mutableStateOf(false) }
    val prompt = stringResource(R.string.scan_prompt)
    val scanner = rememberLauncherForActivityResult(ScanContract()) { r -> if (r.contents != null) onCode(r.contents) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 480.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            AppLogo()
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.pair_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.pair_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            listOf(R.string.pair_step1, R.string.pair_step2, R.string.pair_step3).forEachIndexed { i, text ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(stringResource(text))
                }
            }
            Spacer(Modifier.height(24.dp))
            Button(
                { scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt(prompt).setBeepEnabled(false).setOrientationLocked(false)) },
                Modifier.fillMaxWidth().height(56.dp), enabled = !busy,
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.pairing))
                } else {
                    Icon(Icons.Outlined.QrCodeScanner, null)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.scan))
                }
            }
            TextButton({ paste = true }, enabled = !busy) { Text(stringResource(R.string.paste)) }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.pair_network), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (c != null && BuildConfig.PC_APP_URL.isNotEmpty()) TextButton({ c.openLink(ctx, BuildConfig.PC_APP_URL) }) { Text(stringResource(R.string.get_pc_app)) }
            if (c != null) TextButton({ c.openTailscale(ctx) }) { Text(stringResource(if (c.tailscaleInstalled) R.string.open_tailscale else R.string.get_tailscale)) }
        }
    }
    if (paste) PasteDialog({ paste = false }) { paste = false; onCode(it) }
}

@Composable
private fun PasteDialog(onClose: () -> Unit, onCode: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.paste)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.paste_hint))
                OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().testTag("pair_code"), label = { Text(stringResource(R.string.paste_label)) }, maxLines = 4,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri))
            }
        },
        confirmButton = { TextButton({ onCode(text) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.connect)) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}
