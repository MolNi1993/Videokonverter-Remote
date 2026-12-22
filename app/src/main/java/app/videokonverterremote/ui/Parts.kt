package app.videokonverterremote.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun OneLine(text: String, modifier: Modifier = Modifier, bold: Boolean = false) =
    Text(text, modifier, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (bold) FontWeight.Medium else null)

@Composable
fun Small(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = color)

@Composable
fun SwitchRow(title: Int, hint: Int?, on: Boolean, enabled: Boolean = true, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(enabled) { onChange(!on) }.then(modifier).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title))
            if (hint != null) Small(stringResource(hint))
        }
        Spacer(Modifier.width(12.dp))
        Switch(on, onChange, enabled = enabled)
    }

class Choice(val id: String, val name: String, val note: String = "", val enabled: Boolean = true)

/** Zeile mit Auswahlmenü. */
@Composable
fun Pick(title: String, options: List<Choice>, value: String, enabled: Boolean = true, modifier: Modifier = Modifier, other: String = "–", onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable(enabled && options.isNotEmpty()) { open = true }.then(modifier).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            val chosen = options.firstOrNull { it.id == value }
            Text(chosen?.name ?: other, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!chosen?.note.isNullOrEmpty()) Small(chosen.note)
        }
        Box {
            Icon(Icons.Filled.ArrowDropDown, null)
            DropdownMenu(open, { open = false }, Modifier.heightIn(max = 460.dp)) {
                options.forEach { o ->
                    DropdownMenuItem({
                        Column(Modifier.padding(vertical = if (o.note.isEmpty()) 0.dp else 4.dp)) {
                            Text(o.name, fontWeight = if (o.id == value) FontWeight.SemiBold else null)
                            if (o.note.isNotEmpty()) Small(o.note)
                        }
                    }, { open = false; if (o.id != value) onPick(o.id) }, enabled = o.enabled)
                }
            }
        }
    }
}

@Composable
fun Section(title: Int, note: String? = null, content: @Composable () -> Unit) {
    Text(stringResource(title), Modifier.padding(start = 8.dp, top = 18.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
    if (note != null) Small(note, Modifier.padding(start = 8.dp))
    Spacer(Modifier.height(8.dp))
    RowCard { Column(Modifier.padding(vertical = 8.dp)) { content() } }
}

@Composable
fun RowCard(content: @Composable () -> Unit) = Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow)) { content() }

@Composable
fun StateIcon(icon: ImageVector, tint: Color) = Box(Modifier.size(42.dp).background(tint.copy(alpha = .13f), CircleShape), contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint) }

@Composable
fun Hint(text: String) = Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)) {
    Text(text, Modifier.fillMaxWidth().padding(16.dp), style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun Empty(title: String?, text: String) = Column(Modifier.fillMaxWidth().padding(24.dp, 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    if (title != null) { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(8.dp)) }
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
fun Confirm(text: String, yes: Int, no: Int, onClose: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onClose, text = { Text(text) },
    confirmButton = { TextButton({ onClose(); onYes() }) { Text(stringResource(yes)) } },
    dismissButton = { TextButton(onClose) { Text(stringResource(no)) } },
)

/** Vorschaubild im Filmformat; bis es da ist oder wenn es keines gibt, ein Symbol. */
@Composable
fun Picture(image: ImageBitmap?, audio: Boolean, modifier: Modifier = Modifier, badge: String = "") =
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(if (audio) Icons.Outlined.MusicNote else Icons.Outlined.Movie, null, tint = MaterialTheme.colorScheme.outline)
        if (badge.isNotEmpty()) Text(badge, Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color(0xCC0F131B), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp),
            color = Color.White, style = MaterialTheme.typography.labelSmall)
    }

/** Vorschaubild vom PC. */
@Composable
fun PcPicture(c: Controller, id: String, query: Map<String, String>, audio: Boolean, online: Boolean, modifier: Modifier = Modifier, badge: String = "") {
    val image by produceState(c.cachedThumb(id), id, online) { if (value == null && !audio) value = c.thumb(id, query) }
    Picture(image, audio, modifier, badge)
}
