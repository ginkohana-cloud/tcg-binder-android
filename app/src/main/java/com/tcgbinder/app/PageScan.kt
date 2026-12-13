package com.tcgbinder.app

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Experimental: one photo of a 9-pocket binder page → up to nine cards.
 *
 * The text on the photo is read once; the area covered by text is split into a 3 × 3 grid and each pocket's text is
 * looked up like a single scan. Pockets without text count as empty. Everything is shown for checking before adding.
 */
data class PageCell(
    val index: Int,
    val crop: Bitmap?,
    val result: ScanResult?,
    val card: TCard?,
    val sure: Boolean,
    val empty: Boolean,
)

suspend fun scanPage(ctx: Context, uri: Uri, game: Game, repo: Repo, langs: Set<String>, preset: SerialPreset): List<PageCell>? {
    // A page holds nine small cards: read it at a higher resolution than a single card.
    val bmp = withContext(Dispatchers.IO) { Photos.load(ctx, uri, 3200) } ?: return null
    val lines = Photos.readBitmap(bmp)
    if (lines.size < 4) return null
    // Grid from the area that holds text (robust against the binder edge and the background around the page).
    val left = lines.minOf { it.left }
    val right = lines.maxOf { it.left + maxOf(it.width, 1) }
    val top = lines.minOf { it.top }
    val bottom = lines.maxOf { it.top + it.height }
    val cw = (right - left) / 3f
    val ch = (bottom - top) / 3f
    if (cw < 20 || ch < 20) return null
    val provider = repo.provider(game)
    val cells = ArrayList<PageCell>()
    for (i in 0 until 9) {
        val col = i % 3
        val row = i / 3
        val x0 = left + col * cw
        val y0 = top + row * ch
        val mine = lines.filter { l ->
            val cx = l.left + l.width / 2f
            val cy = l.top + l.height / 2f
            cx >= x0 && cx < x0 + cw && cy >= y0 && cy < y0 + ch
        }
        // Small margin around the pocket so the crop shows the whole card.
        val crop = runCatching {
            val px = (x0 - cw * 0.04f).toInt().coerceIn(0, bmp.width - 1)
            val py = (y0 - ch * 0.04f).toInt().coerceIn(0, bmp.height - 1)
            val w = (cw * 1.08f).toInt().coerceAtMost(bmp.width - px).coerceAtLeast(1)
            val h = (ch * 1.08f).toInt().coerceAtMost(bmp.height - py).coerceAtLeast(1)
            val c = Bitmap.createBitmap(bmp, px, py, w, h)
            val scale = 360f / maxOf(c.width, c.height)
            if (scale < 1f) Bitmap.createScaledBitmap(c, (c.width * scale).toInt().coerceAtLeast(1), (c.height * scale).toInt().coerceAtLeast(1), true) else c
        }.getOrNull()
        val letters = mine.sumOf { l -> l.text.count { it.isLetter() } }
        if (mine.size < 2 || letters < 6) {
            cells += PageCell(i, crop, null, null, sure = false, empty = true)
            continue
        }
        // Lines relative to the pocket, as if it were a photo of a single card.
        val local = mine.map { it.copy(top = (it.top - y0).toInt(), left = (it.left - x0).toInt()) }
        val result = runCatching { provider.scan(local, setOf(preset.lang) + langs) }.getOrNull()
        val pick = result?.let { runCatching { serialPick(it, preset, repo) }.getOrNull() }
        cells += PageCell(i, crop, result, pick ?: result?.card, sure = pick != null, empty = false)
    }
    return cells
}

@Composable
fun PageReviewDialog(
    game: Game,
    repo: Repo,
    langs: Set<String>,
    preset: SerialPreset,
    initial: List<PageCell>,
    onAdd: (List<TCard>, next: Boolean) -> Unit,
    onRetake: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    var cells by remember(initial) { mutableStateOf(initial) }
    var editing by remember { mutableStateOf<PageCell?>(null) }
    val chosen = cells.filter { !it.empty && it.card != null }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.pageReviewTitle(chosen.size)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(s.pageReviewNote, color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                cells.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { c ->
                            val border = when {
                                c.empty || c.card == null -> p.raised
                                c.sure -> Color(0xFF3FA34D)
                                else -> Color(0xFFE5B800)
                            }
                            Column(
                                Modifier.weight(1f).clip(Shape).border(2.dp, border, Shape).clickable { editing = c }.padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(Modifier.fillMaxWidth().aspectRatio(game.aspect)) {
                                    val card = c.card
                                    if (!c.empty && card != null) {
                                        CardPicture(card.imageFront, card.shownName, Modifier.fillMaxSize())
                                    } else if (c.crop != null) {
                                        Image(c.crop.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(Shape))
                                    }
                                }
                                Text(
                                    when {
                                        c.empty -> s.pageCellEmpty
                                        c.card == null -> s.pageCellUnknown
                                        else -> c.card.shownName
                                    },
                                    color = if (c.empty || c.card == null) Muted else Paper, fontSize = 10.sp, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 12.sp,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Text(s.pageLegend, color = Muted, fontSize = 11.sp)
            }
        },
        // Buttons stacked with space between them, so "add" and "cancel" can't be hit by mistake.
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(enabled = chosen.isNotEmpty(), shape = Shape, modifier = Modifier.fillMaxWidth(), onClick = { onAdd(chosen.mapNotNull { it.card }, true) }) {
                    Text(s.pageAddNext)
                }
                OutlinedButton(enabled = chosen.isNotEmpty(), shape = Shape, modifier = Modifier.fillMaxWidth(), onClick = { onAdd(chosen.mapNotNull { it.card }, false) }) {
                    Text(s.pageAdd(chosen.size))
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onRetake) { Text(s.pageRetake) }
                    TextButton(onClick = onDismiss) { Text(s.cancel, color = Danger) }
                }
            }
        },
    )
    editing?.let { c ->
        PageCellDialog(game, repo, langs, preset, c, onDone = { updated ->
            cells = cells.map { if (it.index == updated.index) updated else it }
            editing = null
        }, onDismiss = { editing = null })
    }
}

/** Fix one pocket: pick another printing or card, search by name, or mark it empty. */
@Composable
private fun PageCellDialog(game: Game, repo: Repo, langs: Set<String>, preset: SerialPreset, cell: PageCell, onDone: (PageCell) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val provider = repo.provider(game)
    var options by remember { mutableStateOf(listOfNotNull(cell.card) + cell.result?.candidates.orEmpty()) }
    var query by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(cell.card?.id) {
        val c = cell.card ?: return@LaunchedEffect
        val prints = runCatching { provider.printings(c, setOf(preset.lang) + langs) }.getOrDefault(emptyList())
        options = (options + prints).distinctBy { it.id }.take(40)
    }
    LaunchedEffect(query) {
        if (query.trim().length < 2) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        suggestions = runCatching { provider.autocomplete(query.trim(), langs) }.getOrDefault(emptyList()).take(6)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.pageEditTitle(cell.index + 1)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                cell.crop?.let {
                    Image(it.asImageBitmap(), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(Shape))
                    Spacer(Modifier.height(8.dp))
                }
                options.forEach { o ->
                    Row(
                        Modifier.fillMaxWidth().clip(Shape).background(if (o.id == cell.card?.id) p.raised else Color.Transparent)
                            .clickable { onDone(cell.copy(card = o, sure = true, empty = false)) }.padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CardPicture(o.imageFront, o.shownName, Modifier.width(34.dp).aspectRatio(game.aspect))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(o.shownName, color = Paper, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOf(o.setName.ifBlank { o.set.uppercase() }, o.number, langLabel(o.lang), o.rarity).filter { it.isNotBlank() }.joinToString(" · "), color = Muted, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, label = { Text(s.cardName(game)) }, modifier = Modifier.fillMaxWidth())
                suggestions.forEach { name ->
                    Text(name, color = Paper, modifier = Modifier.fillMaxWidth().clickable {
                        query = ""
                        suggestions = emptyList()
                        scope.launch {
                            val c = runCatching { provider.byName(name, setOf(preset.lang) + langs) }.getOrNull() ?: return@launch
                            val prints = runCatching { provider.printings(c, setOf(preset.lang) + langs) }.getOrDefault(emptyList())
                            options = (listOf(c) + prints).distinctBy { it.id }.take(40)
                        }
                    }.padding(vertical = 8.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(cell.copy(card = null, sure = false, empty = true)) }) { Text(s.pageMarkEmpty) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}
