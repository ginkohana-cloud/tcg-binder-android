package com.tcgbinder.app

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/* ---------------- Small building blocks ---------------- */

/** A card image, always shown whole, with a placeholder while it loads. */
@Composable
fun CardPicture(url: String, name: String, modifier: Modifier) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val bmp by produceState(CardImages.cached(url)?.asImageBitmap(), url) { value = CardImages.load(ctx, url)?.asImageBitmap() }
    val b = bmp
    if (b != null) {
        Image(b, contentDescription = name, contentScale = ContentScale.Fit, modifier = modifier)
    } else {
        Box(modifier.clip(Shape).background(p.raised), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                Text(name, color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 3)
                if (url.isBlank()) Text(LocalStrings.current.noPicture, color = Muted, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}

@Composable
fun SmallBadge(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = modifier.clip(Shape).background(bg).padding(horizontal = 6.dp, vertical = 1.dp))
}

fun manaColor(c: String) = when (c) {
    "W" -> Color(0xFFF3E9C6)
    "U" -> Color(0xFF3A86C8)
    "B" -> Color(0xFF5B5366)
    "R" -> Color(0xFFD94B3B)
    "G" -> Color(0xFF2E8B57)
    else -> Color(0xFF8E8A99)
}

/** Magic mana cost as small coloured symbols. */
@Composable
fun ManaCost(cost: String) {
    if (cost.isBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Regex("\\{([^}]+)\\}|(//)").findAll(cost).forEach { m ->
            if (m.groupValues[2] == "//") Text("//", color = Muted)
            else {
                val sym = m.groupValues[1]
                val key = sym.firstOrNull { it in "WUBRG" }?.toString() ?: "C"
                Box(Modifier.size(22.dp).clip(CircleShape).background(manaColor(key)), contentAlignment = Alignment.Center) {
                    Text(sym.replace("/", ""), fontSize = if (sym.length > 2) 8.sp else 11.sp, fontWeight = FontWeight.Black, color = if (key == "W") Color.Black else Color.White)
                }
            }
        }
    }
}

/** Card text with {symbols} highlighted. */
/** Removes HTML from card texts (some databases send tags such as <span class="energy-symbol …">Fire</span>). */
fun cleanCardText(text: String): String = text
    .replace(Regex("(?i)<br\\s*/?>"), "\n")
    .replace(Regex("<[^>]+>"), "")
    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")

/** Pokémon energy codes: the type they stand for and its colour. */
private val ENERGY = mapOf(
    "G" to ("Grass" to Color(0xFF3FA34D)), "R" to ("Fire" to Color(0xFFE2412C)), "W" to ("Water" to Color(0xFF2F86D6)),
    "L" to ("Lightning" to Color(0xFFE5B800)), "P" to ("Psychic" to Color(0xFF8E4FB8)), "F" to ("Fighting" to Color(0xFFB4622B)),
    "D" to ("Darkness" to Color(0xFF2F3B45)), "M" to ("Metal" to Color(0xFF7C8A96)), "N" to ("Dragon" to Color(0xFFB08A2E)),
    "Y" to ("Fairy" to Color(0xFFE36FA8)), "C" to ("Colorless" to Color(0xFF9E9E9E)),
)

/**
 * Card text with symbols in {braces} highlighted. For Pokémon, energy symbols become small coloured labels with the
 * type's name in the app language (e.g. Feuer, Elektro, Farblos).
 */
fun rulesText(text: String, accent: Color, game: Game? = null, lang: AppLanguage = AppLanguage.EN): AnnotatedString = buildAnnotatedString {
    val clean = cleanCardText(text)
    var last = 0
    for (m in Regex("\\{[^}]+\\}").findAll(clean)) {
        append(clean.substring(last, m.range.first))
        val code = m.value.trim('{', '}')
        val energy = if (game == Game.POKEMON) ENERGY[code] else null
        if (energy != null) {
            pushStyle(SpanStyle(color = Color.White, background = energy.second, fontWeight = FontWeight.Bold, fontSize = 12.sp))
            append("\u00A0" + Terms.category(lang, Game.POKEMON, energy.first) + "\u00A0")
            pop()
            append("\u2009")
        } else {
            pushStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold))
            append(m.value)
            pop()
        }
        last = m.range.last + 1
    }
    append(clean.substring(last))
}

@Composable
fun StatBox(label: String, value: String, modifier: Modifier) {
    val p = LocalPalette.current
    Column(modifier.clip(Shape).background(p.raised).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.ifEmpty { "–" }, fontSize = 22.sp, fontWeight = FontWeight.Black, color = if (value.isEmpty()) Muted else p.accent, maxLines = 1)
        Text(label, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Stepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { onChange((value - 1).coerceAtLeast(min)) }, shape = Shape) { Text("−", fontSize = 20.sp) }
        Text("$value", fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 52.dp).padding(horizontal = 10.dp))
        OutlinedButton(onClick = { onChange((value + 1).coerceAtMost(max)) }, shape = Shape) { Text("+", fontSize = 20.sp) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinishPicker(game: Game, finishes: List<String>, selected: String, onSelect: (String) -> Unit) {
    val s = LocalStrings.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        finishes.sortedBy { game.finishes.indexOf(it) }.forEach { f ->
            FilterChip(selected = selected == f, onClick = { onSelect(f) }, label = { Text(s.finishLabel(game, f)) })
        }
    }
}

@Composable
fun PhotoPreview(uri: Uri) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) { runCatching { Photos.load(ctx, uri, 700)?.asImageBitmap() }.getOrNull() }
    }
    val b = bmp
    if (b != null) {
        Image(b, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp).background(Color.Black))
        Spacer(Modifier.height(8.dp))
    }
}

/** Loads all printings of a card in the chosen card languages. Returns (list or null while loading, failed). */
@Composable
fun rememberPrintings(card: TCard?, repo: Repo, langs: Set<String>): Pair<List<TCard>?, Boolean> {
    val group = card?.group
    var list by remember(group, langs) { mutableStateOf<List<TCard>?>(null) }
    var failed by remember(group, langs) { mutableStateOf(false) }
    LaunchedEffect(group, langs) {
        if (card == null || group.isNullOrBlank()) return@LaunchedEffect
        // A placeholder has no other printings: the database doesn't know it.
        if (card.manual) { list = listOf(card); return@LaunchedEffect }
        runCatching { repo.provider(card.game).printings(card, langs) }
            .onSuccess { repo.keep(it); list = it }
            .onFailure { failed = true }
    }
    val l = list
    return (if (l != null && card != null && l.none { it.id == card.id }) listOf(card) + l else l) to failed
}

@Composable
fun PrintingPicker(game: Game, printings: List<TCard>, selectedId: String?, owned: (String) -> Int, onSelect: (TCard) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        printings.take(80).forEach { c ->
            val sel = c.id == selectedId
            Column(
                Modifier.width(86.dp).clip(Shape)
                    .border(BorderStroke(if (sel) 3.dp else 1.dp, if (sel) p.accent else p.raised), Shape)
                    .clickable { onSelect(c) }.padding(4.dp),
            ) {
                Box {
                    CardPicture(c.imageFront, c.shownName, Modifier.fillMaxWidth().aspectRatio(game.aspect))
                    val q = owned(c.id)
                    if (q > 0) SmallBadge("×$q", p.accent, p.onAccent, Modifier.align(Alignment.TopEnd))
                    if (c.lang != "en") SmallBadge(langLabel(c.lang), Chalk, Color.Black, Modifier.align(Alignment.BottomStart))
                }
                Text("${c.set.uppercase()} ${c.number}".trim(), fontSize = 11.sp, color = Paper, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOf(c.setName, c.rarity).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 10.sp, color = Muted, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 12.sp)
            }
        }
    }
}

fun details(c: TCard, s: Strings): String =
    listOf(
        if (c.set.isNotBlank()) "${c.setName} (${c.set.uppercase()})" else c.setName,
        c.number, langLabel(c.lang), s.rarityLabel(c.game, c.rarity), c.artist,
    ).filter { it.isNotBlank() }.joinToString(" · ")

/* ---------------- Add a card ---------------- */

@Composable
fun AddDialog(
    game: Game,
    initial: TCard?,
    candidates: List<TCard>,
    exact: Boolean,
    photo: Uri?,
    repo: Repo,
    langs: Set<String>,
    lastFinish: String,
    onAdd: (card: TCard, finish: String, qty: Int, next: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onManual: (name: String) -> Unit = {},
) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val provider = repo.provider(game)
    var chosen by remember { mutableStateOf(initial) }
    var selectedId by remember { mutableStateOf(initial?.id) }
    var query by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var looking by remember { mutableStateOf(false) }
    var lookupFailed by remember { mutableStateOf(false) }
    var finish by remember { mutableStateOf(lastFinish) }
    var qty by remember { mutableIntStateOf(1) }
    var completed by remember { mutableStateOf<Map<String, TCard>>(emptyMap()) }

    LaunchedEffect(query, chosen) {
        if (chosen != null) return@LaunchedEffect
        delay(300)
        suggestions = runCatching { provider.autocomplete(query, langs) }.getOrDefault(emptyList())
    }
    val (printings, failed) = rememberPrintings(chosen, repo, langs)
    val current = chosen
    val list = printings ?: listOfNotNull(current)
    val picked = list.firstOrNull { it.id == selectedId } ?: current
    val selected = picked?.let { completed[it.id] ?: it }
    LaunchedEffect(selected?.id) {
        val sel = selected ?: return@LaunchedEffect
        if (sel.brief) {
            val full = repo.complete(sel)
            completed = completed + (full.id to full)
        }
    }
    val fFinish = selected?.let { if (finish in it.finishes) finish else it.finishes.first() } ?: game.finishes.first()
    val ownedEntry = selected?.let { repo.entry(game, it.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (photo != null && initial == null) s.scanNotFoundTitle else if (photo != null) s.scanFoundTitle else s.addTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (photo != null && initial == null) {
                    PhotoPreview(photo)
                    Text(s.scanNoMatch, color = Muted)
                    Text(s.noDataFrom(dataSource(game)), color = UnverifiedColor, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    OutlinedButton(onClick = { onManual(query.trim()) }, shape = Shape, modifier = Modifier.padding(top = 4.dp)) { Text(s.manualEntry) }
                    Spacer(Modifier.height(8.dp))
                }
                if (candidates.size > 1 && chosen != null) {
                    Text(s.whichCard, color = Muted, fontSize = 13.sp)
                    candidates.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().clip(Shape).clickable { chosen = c; selectedId = c.id }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = chosen?.group == c.group, onClick = { chosen = c; selectedId = c.id })
                            CardPicture(c.imageFront, c.shownName, Modifier.width(36.dp).aspectRatio(game.aspect))
                            Spacer(Modifier.width(8.dp))
                            Text(c.shownName, color = Paper, fontSize = 14.sp, maxLines = 2)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (selected == null) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it; lookupFailed = false }, singleLine = true,
                        label = { Text(s.cardName(game)) }, modifier = Modifier.fillMaxWidth(),
                    )
                    if (looking) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                    if (lookupFailed) {
                        Text(s.lookupFailed, color = Danger, fontSize = 13.sp)
                        TextButton(onClick = { onManual(query.trim()) }) { Text(s.manualEntry) }
                    }
                    suggestions.take(10).forEach { name ->
                        Text(
                            name, color = p.accent,
                            modifier = Modifier.fillMaxWidth().clickable {
                                scope.launch {
                                    looking = true
                                    val c = runCatching { provider.byName(name, langs) }.getOrNull()
                                    looking = false
                                    if (c != null) {
                                        chosen = c; selectedId = c.id
                                    } else lookupFailed = true
                                }
                            }.padding(vertical = 10.dp),
                        )
                    }
                    if (query.trim().length >= 2 && suggestions.isEmpty() && !looking) {
                        Text(s.noSuggestions, color = Muted, fontSize = 13.sp)
                        Text(s.noDataFrom(dataSource(game)), color = UnverifiedColor, fontSize = 12.sp)
                        TextButton(onClick = { onManual(query.trim()) }) { Text(s.manualEntry) }
                    }
                } else {
                    if (photo != null && initial != null) {
                        Text(if (exact) s.exactFound else s.checkPrinting, color = if (exact) p.accent else Muted, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                    }
                    Row {
                        CardPicture(selected.imageFront, selected.shownName, Modifier.width(130.dp).aspectRatio(game.aspect))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(selected.shownName, fontWeight = FontWeight.Black, fontSize = 18.sp, color = Paper)
                            if (selected.printedName.isNotBlank() && selected.printedName != selected.name) Text(selected.name, color = Muted, fontSize = 13.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(details(selected, s), color = Muted, fontSize = 13.sp)
                            TextButton(onClick = { chosen = null; selectedId = null; query = ""; suggestions = emptyList() }) { Text(s.otherCard) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(s.printingsTitle(list.size), color = Muted)
                    when {
                        printings == null && !failed -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp))
                        failed -> Text(s.printingsFailed, color = Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    PrintingPicker(game, list, selected.id, { id -> repo.entry(game, id)?.total ?: 0 }) { selectedId = it.id }
                    TextButton(onClick = { onManual(selected.name) }) { Text(s.notInList) }
                    if (game.finishes.size > 1) {
                        Spacer(Modifier.height(4.dp))
                        Text(s.finishTitle, color = Muted)
                        FinishPicker(game, selected.finishes, fFinish) { finish = it }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(s.copiesToAdd, color = Muted)
                    Stepper(qty, 1, 99) { qty = it }
                    if (ownedEntry != null && ownedEntry.total > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(s.ownWillBe(ownedEntry.count(fFinish), ownedEntry.count(fFinish) + qty, s.finishLabel(game, fFinish)), color = p.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { selected?.let { onAdd(it, fFinish, qty, false) } }, enabled = selected != null, shape = Shape) { Text(s.add) } },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text(s.cancel) }
                if (photo != null) TextButton(onClick = { selected?.let { onAdd(it, fFinish, qty, true) } }, enabled = selected != null) { Text(s.addAndNext) }
            }
        },
    )
}

/* ---------------- Card details ---------------- */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InfoDialog(
    card: TCard,
    repo: Repo,
    langs: Set<String>,
    onShow: (TCard) -> Unit,
    onAdd: (TCard, String) -> Unit,
    onEdit: () -> Unit,
    onWish: () -> Unit,
    onDismiss: () -> Unit,
    extras: Set<String> = emptySet(),
    onCheck: (() -> Unit)? = null,
) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val game = card.game
    var back by remember(card.id) { mutableStateOf(false) }
    var showAll by remember(card.group) { mutableStateOf(false) }
    val entry = repo.entry(game, card.id)
    LaunchedEffect(card.id) { if (card.brief) repo.complete(card) }
    val (printings, failed) = rememberPrintings(card, repo, langs)
    val firstFinish = card.finishes.sortedBy { game.finishes.indexOf(it) }.first()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = null,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CardPicture(
                    if (back && card.imageBack.isNotBlank()) card.imageBack else card.imageFront, card.shownName,
                    Modifier.fillMaxWidth(0.78f).align(Alignment.CenterHorizontally).aspectRatio(game.aspect),
                )
                if (card.imageBack.isNotBlank()) TextButton(onClick = { back = !back }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(s.flip) }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(card.shownName, fontSize = 22.sp, fontWeight = FontWeight.Black, color = Paper, modifier = Modifier.weight(1f))
                    if (game == Game.MAGIC) ManaCost(card.cost)
                }
                if (card.printedName.isNotBlank() && card.printedName != card.name) Text(card.name, color = Muted)
                if (card.typeLine.isNotBlank()) Text(card.typeLine, color = Paper, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(details(card, s), color = Muted, fontSize = 13.sp)
                if (card.brief) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp))
                }
                if (card.manual) {
                    Spacer(Modifier.height(8.dp))
                    Surface(color = p.raised, shape = Shape) {
                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                            SmallBadge(s.unverifiedBadge, UnverifiedColor, Color.Black)
                            Spacer(Modifier.height(4.dp))
                            Text(s.placeholderInfo(dataSource(game)), color = Paper, fontSize = 13.sp)
                            if (onCheck != null) TextButton(onClick = onCheck) { Text(s.checkNow) }
                        }
                    }
                }

                val stats = card.stats.filter { it.second.isNotBlank() }
                if (stats.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        stats.take(4).forEach { (k, v) -> StatBox(s.statLabel(game, k), v, Modifier.weight(1f)) }
                    }
                }
                if (game == Game.CYBERPUNK && stats.none { it.first == "cost" } && card.types.firstOrNull() == "Legend") {
                    Text(s.legendNoCost, fontSize = 12.sp, color = Muted, modifier = Modifier.padding(top = 6.dp))
                }

                Spacer(Modifier.height(12.dp))
                Text(s.rulesTextTitle, fontSize = 13.sp, color = Muted)
                Text(if (card.text.isBlank()) AnnotatedString("–") else rulesText(card.text, p.accent, game, s.lang), fontSize = 15.sp, color = Paper, lineHeight = 21.sp)
                if (card.lang != "en" && card.printedText.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(s.printedTextTitle(langLabel(card.lang)), fontSize = 13.sp, color = Muted)
                    Text(rulesText(card.printedText, p.accent, game, s.lang), fontSize = 14.sp, color = Muted, lineHeight = 20.sp)
                }

                Spacer(Modifier.height(12.dp))
                Text(s.youOwnTitle, fontSize = 13.sp, color = Muted)
                Text(
                    card.finishes.sortedBy { game.finishes.indexOf(it) }.joinToString(" · ") { f -> "${s.finishLabel(game, f)} ${entry?.count(f) ?: 0}" },
                    color = if ((entry?.total ?: 0) > 0) p.accent else Muted, fontWeight = FontWeight.Bold,
                )

                if (entry != null && "cond" in extras && entry.condition.isNotBlank()) {
                    Text(s.conditionTitle + ": " + entry.condition, color = Paper, fontSize = 13.sp)
                }
                if (entry != null && "loc" in extras && entry.location.isNotBlank()) {
                    Text(s.locationTitle + ": " + entry.location, color = Paper, fontSize = 13.sp)
                }
                if (entry != null && "grade" in extras && entry.grade.isNotBlank()) {
                    Text(s.gradeTitle + ": " + entry.grade, color = p.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                if (entry != null && "notes" in extras && entry.note.isNotBlank()) {
                    Text(s.noteTitle + ": " + entry.note, color = Paper, fontSize = 13.sp)
                }
                if ("decks" in extras) {
                    val used = repo.inDecks(game, card.group)
                    if (used > 0) {
                        val have = repo.owned(game).filter { it.second.group == card.group }.sumOf { it.first.total }
                        Text(s.deckUsage(have, used), color = Muted, fontSize = 13.sp)
                    }
                }
                val wish = repo.wishFor(card)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onWish, shape = Shape) {
                        Text(if (wish != null) "★ " + s.wishBadge(wish.qty, wish.anyPrinting, "") else "☆ " + s.wishButton, color = p.accent)
                    }
                    if ("cardmarket" in extras) {
                        val ctx = LocalContext.current
                        OutlinedButton(onClick = { openCardmarket(ctx, card, s.lang) }, shape = Shape) { Text(s.cardmarketButton) }
                    }
                }

                Spacer(Modifier.height(16.dp))
                val list = printings
                Text(s.otherPrintings(list?.size ?: 0), fontSize = 13.sp, color = Muted)
                when {
                    list == null && !failed -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp))
                    failed -> Text(s.printingsFailed, color = Muted, fontSize = 12.sp)
                }
                val visible = if (showAll) list.orEmpty() else list.orEmpty().take(40)
                visible.forEach { pr ->
                    val q = repo.entry(game, pr.id)?.total ?: 0
                    val current = pr.id == card.id
                    Row(
                        Modifier.fillMaxWidth().clip(Shape).background(if (current) p.raised else Color.Transparent)
                            .clickable(enabled = !current) { onShow(pr) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CardPicture(pr.imageFront, pr.shownName, Modifier.width(34.dp).aspectRatio(game.aspect))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pr.setName.ifBlank { pr.set.uppercase() }, fontSize = 14.sp, color = Paper, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOf(pr.set.uppercase(), pr.number, langLabel(pr.lang), s.rarityLabel(game, pr.rarity)).filter { it.isNotBlank() }.joinToString(" · "),
                                fontSize = 12.sp, color = Muted, maxLines = 1,
                            )
                        }
                        Text(if (q > 0) "×$q" else "–", fontWeight = FontWeight.Bold, color = if (q > 0) p.accent else Muted)
                        TextButton(onClick = { onAdd(pr, pr.finishes.sortedBy { game.finishes.indexOf(it) }.first()) }) { Text("+1") }
                    }
                }
                if (!showAll && (list?.size ?: 0) > 40) TextButton(onClick = { showAll = true }) { Text(s.showAllPrintings(list?.size ?: 0)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
        dismissButton = {
            if (entry != null) OutlinedButton(onClick = onEdit, shape = Shape) { Text(s.edit) }
            else Button(onClick = { onAdd(card, firstFinish) }, shape = Shape) { Text(s.addOne) }
        },
    )
}

/* ---------------- Edit ---------------- */

@Composable
fun EditDialog(
    entry: Entry,
    card: TCard,
    repo: Repo,
    langs: Set<String>,
    extras: Set<String>,
    onSave: (to: TCard, counts: Map<String, Int>, location: String, condition: String, note: String, grade: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val game = card.game
    var counts by remember(entry.key) { mutableStateOf(entry.counts) }
    var location by remember(entry.key) { mutableStateOf(entry.location) }
    var condition by remember(entry.key) { mutableStateOf(entry.condition) }
    var note by remember(entry.key) { mutableStateOf(entry.note) }
    var grader by remember(entry.key) { mutableStateOf(entry.grade.substringBefore(" ", "")) }
    var gradeValue by remember(entry.key) { mutableStateOf(entry.grade.substringAfter(" ", entry.grade)) }
    var targetId by remember(entry.key) { mutableStateOf(card.id) }
    val (printings, failed) = rememberPrintings(card, repo, langs)
    val list = printings ?: listOf(card)
    val target = list.firstOrNull { it.id == targetId } ?: card
    val finishes = (target.finishes + game.finishes.filter { (counts[it] ?: 0) > 0 }).distinct().sortedBy { game.finishes.indexOf(it) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.editTitle(card.shownName)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                finishes.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.finishLabel(game, f), modifier = Modifier.width(80.dp), color = if (f in target.finishes) Paper else Danger, fontSize = 13.sp)
                        OutlinedTextField(
                            value = (counts[f] ?: 0).toString(),
                            onValueChange = { t -> counts = counts + (f to (t.filter { it.isDigit() }.take(3).toIntOrNull() ?: 0)) },
                            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(72.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Stepper(counts[f] ?: 0, 0, 999) { v -> counts = counts + (f to v) }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                if (finishes.any { it !in target.finishes }) Text(s.finishNotAvailable, color = Danger, fontSize = 12.sp)
                if ("cond" in extras) {
                    Spacer(Modifier.height(10.dp))
                    Text(s.conditionTitle, color = Muted)
                    ChipRow(listOf("") + CONDITIONS, listOf("–") + CONDITIONS, condition) { condition = it }
                }
                if ("grade" in extras) {
                    Spacer(Modifier.height(10.dp))
                    Text(s.gradeTitle, color = Muted)
                    ChipRow(listOf("") + GRADERS, listOf("–") + GRADERS, grader) { grader = it }
                    if (grader.isNotEmpty()) {
                        OutlinedTextField(
                            value = gradeValue, onValueChange = { gradeValue = it.take(8) }, singleLine = true,
                            label = { Text(s.gradeHint) }, modifier = Modifier.width(140.dp),
                        )
                    }
                }
                if ("notes" in extras) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = note, onValueChange = { note = it.take(300) }, label = { Text(s.noteTitle) }, placeholder = { Text(s.noteHint) },
                        minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth(),
                    )
                }
                if ("loc" in extras) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = location, onValueChange = { location = it.take(60) }, singleLine = true,
                        label = { Text(s.locationTitle) }, placeholder = { Text(s.locationHint) }, modifier = Modifier.fillMaxWidth(),
                    )
                    val known = repo.entries.filter { it.game == game && it.location.isNotBlank() }.map { it.location }.distinct().sorted()
                        .filter { it != location && (location.isBlank() || norm(it).contains(norm(location))) }.take(12)
                    if (known.isNotEmpty()) ChipRow(known, known, "") { location = it }
                }
                Spacer(Modifier.height(10.dp))
                Text(s.printing, color = Muted)
                when {
                    printings == null && !failed -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp))
                    failed -> Text(s.printingsFailed, color = Muted, fontSize = 12.sp)
                }
                PrintingPicker(game, list, target.id, { id -> repo.entry(game, id)?.total ?: 0 }) { targetId = it.id }
                Spacer(Modifier.height(4.dp))
                Text(details(target, s), color = Paper, fontSize = 13.sp)
                if (target.id != card.id && repo.entry(game, target.id) != null) Text(s.mergeNote, color = LocalPalette.current.accent, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = Danger)) { Text(s.delete) }
            }
        },
        confirmButton = {
            Button(shape = Shape, onClick = {
                val first = target.finishes.sortedBy { game.finishes.indexOf(it) }.first()
                val moved = HashMap<String, Int>()
                counts.forEach { (f, q) ->
                    val dest = if (f in target.finishes) f else first
                    moved[dest] = (moved[dest] ?: 0) + q
                }
                val grade = if (grader.isEmpty() || gradeValue.isBlank()) "" else "$grader ${gradeValue.trim()}"
                onSave(target, moved, location.trim(), condition, note.trim(), grade)
            }) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}

/* ---------------- Choose a set ---------------- */

@Composable
fun SetPickerDialog(game: Game, repo: Repo, current: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    var query by remember { mutableStateOf("") }
    var loadFailed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (repo.sets[game].isNullOrEmpty()) runCatching { repo.refreshSets(game, force = true) }.onFailure { loadFailed = true }
    }
    val ownedBySet = repo.owned(game).map { it.second }.groupBy { it.set }.mapValues { (_, l) -> l.map { it.slot }.toSet().size }
    val q = norm(query)
    val all = repo.sets[game].orEmpty().sortedByDescending { it.releasedAt }.filter { q.isEmpty() || norm(it.name + " " + it.code).contains(q) }
    val yours = if (q.isEmpty()) all.filter { (ownedBySet[it.code] ?: 0) > 0 }.sortedByDescending { ownedBySet[it.code] ?: 0 } else emptyList()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.chooseSet) },
        text = {
            Column {
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, label = { Text(s.searchSets) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                if (repo.sets[game].isNullOrEmpty()) Text(if (loadFailed) s.setsFailed else s.loadingSets, color = Muted)
                LazyColumn(Modifier.heightIn(max = 440.dp)) {
                    if (q.isEmpty() && !repo.sets[game].isNullOrEmpty()) {
                        item(key = "all-sets") {
                            val p = LocalPalette.current
                            Row(
                                Modifier.fillMaxWidth().clip(Shape).background(if (current == ALL_SETS) p.raised else Color.Transparent)
                                    .clickable { onPick(ALL_SETS) }.padding(vertical = 8.dp, horizontal = 4.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.allSetsOption(wholeGame(game)), color = p.accent, fontWeight = FontWeight.Bold)
                                    Text(s.allSetsNote(wholeGame(game)), color = Muted, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    if (yours.isNotEmpty()) {
                        item { Text(s.yourSets, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp)) }
                        items(yours, key = { "y-" + it.code + it.name }) { set -> SetRow(set, ownedBySet[set.code] ?: 0, set.code == current) { onPick(set.code) } }
                        item { Text(s.allSets, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)) }
                    }
                    items(all, key = { it.code + "|" + it.name }) { set -> SetRow(set, ownedBySet[set.code] ?: 0, set.code == current) { onPick(set.code) } }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

@Composable
fun SetRow(set: TSet, owned: Int, selected: Boolean, onClick: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(Shape).background(if (selected) p.raised else Color.Transparent).clickable { onClick() }.padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(set.name, color = Paper, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val year = if (set.releasedAt.contains("-")) set.releasedAt.take(4) else ""
            Text(listOf(set.code.uppercase(), year, if (set.cardCount > 0) s.cardsInSet(set.cardCount) else "").filter { it.isNotBlank() }.joinToString(" · "), color = Muted, fontSize = 12.sp)
        }
        if (owned > 0) Text(if (set.cardCount > 0) "$owned/${set.cardCount}" else "$owned", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

/* ---------------- Statistics ---------------- */

@Composable
fun ProgressRow(label: String, have: Int, total: Int, color: Color, big: Boolean = false, onClick: (() -> Unit)? = null) {
    val p = LocalPalette.current
    val pct = if (total == 0) 0f else (have.toFloat() / total).coerceAtMost(1f)
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier).padding(vertical = 5.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, color = Paper, fontWeight = if (big) FontWeight.Black else FontWeight.Bold, fontSize = if (big) 17.sp else 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$have / $total · ${(pct * 100).toInt()}%", color = if (have >= total && total > 0) p.accent else Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(3.dp))
        Box(Modifier.fillMaxWidth().height(if (big) 12.dp else 8.dp).clip(Shape).background(p.raised)) {
            Box(Modifier.fillMaxWidth(pct).fillMaxHeight().background(color))
        }
    }
}

/** A share of your copies (not a completion): "12 · 30 %". */
@Composable
fun ShareRow(label: String, n: Int, total: Int, color: Color) {
    val p = LocalPalette.current
    val pct = if (total == 0) 0f else (n.toFloat() / total).coerceAtMost(1f)
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, color = Paper, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$n · ${Math.round(pct * 100)} %", color = Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(3.dp))
        Box(Modifier.fillMaxWidth().height(5.dp).clip(Shape).background(p.raised)) {
            Box(Modifier.fillMaxWidth(pct).fillMaxHeight().background(color.copy(alpha = 0.75f)))
        }
    }
}

@Composable
fun StatsDialog(game: Game, repo: Repo, onOpenSet: (String) -> Unit, onDismiss: () -> Unit, almost: Boolean = false) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val owned = repo.owned(game)
    val copies = owned.sumOf { it.first.total }
    val special = owned.sumOf { it.first.special }
    val unique = owned.map { it.second.group }.toSet().size
    val setRows = owned.map { it.second }.filter { it.set.isNotBlank() }.groupBy { it.set }.map { (code, cards) ->
        val info = repo.setInfo(game, code)
        val have = cards.map { it.slot }.toSet().size
        val total = maxOf(info?.cardCount ?: 0, repo.setLists["${game.key}:$code"]?.size ?: 0, have)
        Triple(code, info?.name ?: cards.first().setName, have to total)
    }.sortedWith(compareByDescending<Triple<String, String, Pair<Int, Int>>> { it.third.first.toFloat() / maxOf(1, it.third.second) }.thenBy { it.second })

    // Cyberpunk: the whole card list is on the phone, so the game and each edition get a real completion.
    LaunchedEffect(game) {
        if (game == Game.CYBERPUNK) {
            runCatching { repo.refreshSets(game) }
            repo.sets[game].orEmpty().forEach { set ->
                if (repo.setLists["${game.key}:${set.code}"] == null) runCatching { repo.loadSet(game, set.code) }
            }
        }
    }
    val haveSlots = owned.map { it.second.slot }.toSet()
    val gameCards = if (game == Game.CYBERPUNK) repo.sets[game].orEmpty().flatMap { repo.setCards(game, it.code) } else emptyList()
    fun completion(cards: List<TCard>): Pair<Int, Int> {
        val slots = cards.map { it.slot }.toSet()
        return slots.count { it in haveSlots } to slots.size
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.menuStats) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatBox(s.statCards, "$unique", Modifier.weight(1f))
                    StatBox(s.statPrintings, "${owned.size}", Modifier.weight(1f))
                    StatBox(s.statCopies, "$copies", Modifier.weight(1f))
                    if (game.finishes.size > 1) StatBox(s.statSpecial(game), "$special", Modifier.weight(1f))
                }
                if (owned.isEmpty()) {
                    Spacer(Modifier.height(12.dp)); Text(s.statsEmpty, color = Muted)
                } else {
                    Spacer(Modifier.height(14.dp))
                    if (gameCards.isNotEmpty()) {
                        val (h, t) = completion(gameCards)
                        ProgressRow(s.wholeGameTitle, h, t, p.accent, big = true)
                        game.categories.forEach { e ->
                            val inE = gameCards.filter { it.category == e }
                            if (inE.isNotEmpty()) {
                                val (eh, et) = completion(inE)
                                ProgressRow(s.categoryLabel(game, e), eh, et, if (e == "Beta") p.second else p.accent)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    val near = setRows.filter { (_, _, pr) -> pr.second - pr.first in 1..5 }.sortedBy { it.third.second - it.third.first }
                    if (almost && near.isNotEmpty()) {
                        Text(s.almostTitle, fontWeight = FontWeight.Bold, color = Paper)
                        near.forEach { (code, name, pr) ->
                            Row(
                                Modifier.fillMaxWidth().clip(Shape).clickable { onOpenSet(code) }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("$name (${code.uppercase()})", color = Paper, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(s.almostLeft(pr.second - pr.first), color = p.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    Text(s.setProgressTitle, fontWeight = FontWeight.Bold, color = Paper)
                    Text(s.setProgressNote, fontSize = 12.sp, color = Muted)
                    setRows.forEach { (code, name, pr) -> ProgressRow("$name (${code.uppercase()})", pr.first, pr.second, p.accent) { onOpenSet(code) } }
                    Spacer(Modifier.height(14.dp))
                    Text(s.byRarity, fontWeight = FontWeight.Bold, color = Paper)
                    owned.groupBy { it.second.rarity }.toList()
                        .sortedByDescending { (r, _) -> game.rarityOrder.indexOf(r) }
                        .forEach { (r, l) -> if (r.isNotBlank()) ShareRow(s.rarityLabel(game, r), l.sumOf { it.first.total }, copies, p.second) }
                    Spacer(Modifier.height(14.dp))
                    Text(s.byCategory(game), fontWeight = FontWeight.Bold, color = Paper)
                    game.categories.forEach { c ->
                        val n = owned.filter { it.second.category == c }.sumOf { it.first.total }
                        if (n > 0) ShareRow(s.categoryLabel(game, c), n, copies, if (game == Game.MAGIC) manaColor(c) else p.accent)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

/* ---------------- Settings ---------------- */

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(settings: Settings, repo: Repo, onDismiss: () -> Unit, onProfiles: () -> Unit = {}, onRefresh: () -> Unit = {}) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.menuSettings) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onProfiles, shape = Shape) { Text(s.menuProfiles) }
                    OutlinedButton(onClick = onRefresh, shape = Shape) { Text(s.menuRefresh) }
                }
                Spacer(Modifier.height(12.dp))
                Text(s.appLanguage, fontWeight = FontWeight.Bold, color = Paper)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLanguage.values().forEach { l -> FilterChip(selected = settings.language == l, onClick = { settings.updateLanguage(l) }, label = { Text(l.label) }) }
                }
                Spacer(Modifier.height(12.dp))
                Text(s.themeTitle, fontWeight = FontWeight.Bold, color = Paper)
                ChipRow(listOf("dark", "light", "system"), listOf(s.themeDark, s.themeLight, s.themeSystem), settings.theme) { settings.updateTheme(it) }
                Spacer(Modifier.height(12.dp))
                AutoBackupSettings(settings, repo)
                Spacer(Modifier.height(12.dp))
                val ctx = LocalContext.current
                val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                    settings.updateSetAlerts(ok)
                    NewSets.schedule(ctx, ok)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.setAlertsTitle, fontWeight = FontWeight.Bold, color = Paper)
                        Text(s.setAlertsNote, color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = settings.setAlerts, onCheckedChange = { on ->
                        if (on && android.os.Build.VERSION.SDK_INT >= 33 &&
                            androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            settings.updateSetAlerts(on)
                            NewSets.schedule(ctx, on)
                        }
                    })
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().clickable { settings.updateUpdateCheck(!settings.updateCheck) }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.updateCheckTitle, fontWeight = FontWeight.Bold, color = Paper)
                        Text(s.updateCheckNote, color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = settings.updateCheck, onCheckedChange = { settings.updateUpdateCheck(it) })
                }
                Spacer(Modifier.height(12.dp))
                Text(s.experimentalTitle, fontWeight = FontWeight.Bold, color = Paper)
                Row(Modifier.fillMaxWidth().clickable { settings.updateLiveScan(!settings.liveScan) }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.experimentalLive, color = Paper, fontSize = 14.sp)
                        Text(s.experimentalLiveNote, color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = settings.liveScan, onCheckedChange = { settings.updateLiveScan(it) })
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp).clickable { settings.updatePageScan(!settings.pageScan) }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.experimentalPage, color = Paper, fontSize = 14.sp)
                        Text(s.experimentalPageNote, color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = settings.pageScan, onCheckedChange = { settings.updatePageScan(it) })
                }
                if (settings.liveScan) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp).clickable { settings.updateLiveSound(!settings.liveSound) }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.liveSoundTitle, color = Paper, fontSize = 14.sp)
                            Text(s.liveSoundNote, color = Muted, fontSize = 12.sp)
                        }
                        Switch(checked = settings.liveSound, onCheckedChange = { settings.updateLiveSound(it) })
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(s.bindersTitle, fontWeight = FontWeight.Bold, color = Paper)
                Text(s.bindersNote, fontSize = 12.sp, color = Muted)
                Game.values().forEach { g ->
                    val on = g in settings.games
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(Shape).background(g.palette.bar).clickable { settings.toggleGame(g) }.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) { Wordmark(g, 18.sp) }
                        Switch(checked = on, onCheckedChange = { settings.toggleGame(g) })
                    }
                }
                settings.games.forEach { g ->
                    val provider = repo.provider(g)
                    if (provider.languages.size > 1) {
                        Spacer(Modifier.height(14.dp))
                        Text(s.cardLanguagesTitle(g.title), fontWeight = FontWeight.Bold, color = Paper)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            val chosen = settings.languagesFor(g, provider.defaultLanguages)
                            provider.languages.forEach { l ->
                                FilterChip(
                                    selected = l.code in chosen,
                                    onClick = { settings.toggleCardLanguage(g, l.code, provider.defaultLanguages) },
                                    label = { Text("${l.printed} · ${l.label}") },
                                )
                            }
                        }
                    }
                }
                Text(s.cardLanguagesNote, fontSize = 12.sp, color = Muted, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(16.dp))
                Text(s.extrasTitle, fontWeight = FontWeight.Bold, color = Paper)
                Text(s.extrasNote, fontSize = 12.sp, color = Muted)
                settings.games.forEach { g ->
                    Text(g.title, color = LocalPalette.current.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    val opts = listOf("loc" to s.extraLoc, "cond" to s.extraCond, "grade" to s.extraGrade, "notes" to s.extraNotes, "almost" to s.extraAlmost, "cardmarket" to s.extraCardmarket, "binder" to s.extraBinder) +
                        (if (settings.has(g, "binder")) listOf("binderDefault" to s.extraBinderDefault) else emptyList()) +
                        listOf("decks" to s.extraDecks) +
                        (if (settings.has(g, "decks")) listOf("reserve" to s.extraReserve) else emptyList())
                    opts.forEach { (key, label) ->
                        Row(Modifier.fillMaxWidth().clickable { settings.toggleExtra(g, key) }, verticalAlignment = Alignment.CenterVertically) {
                            Text(label, color = Paper, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Switch(checked = settings.has(g, key), onCheckedChange = { settings.toggleExtra(g, key) })
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(s.tradeSettingsTitle, fontWeight = FontWeight.Bold, color = Paper)
                Text(s.tradeSettingsNote, fontSize = 12.sp, color = Muted)
                settings.games.forEach { g ->
                    val keep = settings.tradeKeep[g] ?: 0
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, color = Paper, modifier = Modifier.weight(1f))
                        Switch(checked = keep > 0, onCheckedChange = { on -> settings.updateTradeKeep(g, if (on) (if (g == Game.MAGIC || g == Game.POKEMON) 4 else 3) else 0) })
                    }
                    if (keep > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.tradeKeep, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Stepper(keep, 1, 20) { settings.updateTradeKeep(g, it) }
                        }
                        if (g == Game.CYBERPUNK) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(s.legendOwn, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Switch(checked = settings.legendKeep > 0, onCheckedChange = { on -> settings.updateLegendKeep(if (on) 1 else 0) })
                            }
                            if (settings.legendKeep > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(s.legendKeep, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    Stepper(settings.legendKeep, 1, 20) { settings.updateLegendKeep(it) }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

/* ---------------- Import ---------------- */

@Composable
fun ImportDialog(game: Game, repo: Repo, langs: Set<String>, onDone: (added: Int, notFound: Int) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val provider = repo.provider(game)
    var text by remember { mutableStateOf("") }
    var csvMode by remember { mutableStateOf(false) }
    var csvText by remember { mutableStateOf("") }
    var csvFile by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf(false) }
    var toWishlist by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<Pair<Int, List<ImportLine>>?>(null) }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: "" }.getOrElse { error = s.fileReadError; "" }
        }
    }
    val openCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            error = null
            csvText = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "" }.getOrElse { error = s.fileReadError; "" }
            csvFile = uri.lastPathSegment?.substringAfterLast('/') ?: ""
        }
    }
    val csvParsed = remember(csvText) { if (csvText.isBlank()) null else ListFormat.parseCsv(csvText, game) }
    val (rows, skipped) = remember(text, csvMode, csvParsed) {
        if (csvMode) csvParsed ?: (emptyList<ImportLine>() to 0) else provider.parse(text)
    }
    val done = result

    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = { Text(s.importTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (done != null) {
                    Text(s.importResult(done.first), color = p.accent, fontWeight = FontWeight.Bold)
                    if (done.second.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(s.notFoundTitle(done.second.size), color = Danger)
                        done.second.forEach { r -> Text("${r.qty} ${r.name}" + if (r.set.isNotEmpty()) " (${r.set.uppercase()}) ${r.number}" else "", color = Muted, fontSize = 13.sp) }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !csvMode, enabled = !running, onClick = { csvMode = false; error = null }, label = { Text(s.formatText) })
                        FilterChip(selected = csvMode, enabled = !running, onClick = { csvMode = true; error = null }, label = { Text(s.formatCsv) })
                    }
                    Spacer(Modifier.height(6.dp))
                    if (!csvMode) {
                        Text(s.importIntro, color = Muted)
                        Text(s.importExample(game), color = p.accent, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
                        Text(s.importOptional(game), color = Muted, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { openFile.launch(arrayOf("text/*")) }, shape = Shape, enabled = !running) { Text(s.openTextFile) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = text, onValueChange = { text = it; error = null }, enabled = !running, label = { Text(s.cardList) }, minLines = 5, maxLines = 12, modifier = Modifier.fillMaxWidth())
                        if (text.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(s.recognised(rows.size, skipped), color = if (rows.isEmpty()) Danger else p.accent, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(s.importCsvIntro, color = Muted)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { openCsv.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/vnd.ms-excel", "application/octet-stream")) },
                            shape = Shape, enabled = !running,
                        ) { Text(s.openCsvFile) }
                        if (csvFile.isNotEmpty()) Text(csvFile, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (csvText.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            if (csvParsed == null) Text(s.csvNoColumns, color = Danger)
                            else Text(s.recognised(rows.size, skipped), color = if (rows.isEmpty()) Danger else p.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                    error?.let { Text(it, color = Danger) }
                    if (running) {
                        Spacer(Modifier.height(8.dp))
                        Text(s.importing(progress, rows.size), color = Muted)
                        LinearProgressIndicator(progress = { if (rows.isEmpty()) 0f else progress.toFloat() / rows.size }, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(s.importTarget, fontWeight = FontWeight.Bold, color = Paper)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !toWishlist, enabled = !running, onClick = { toWishlist = false }, label = { Text(s.importToCollection) })
                        FilterChip(selected = toWishlist, enabled = !running, onClick = { toWishlist = true; replace = false }, label = { Text(s.importToWishlist) })
                    }
                    if (!toWishlist) Row(Modifier.fillMaxWidth().clickable(enabled = !running) { replace = false }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = !replace, onClick = { replace = false }, enabled = !running); Text(s.importAdd)
                    }
                    if (!toWishlist) Row(Modifier.fillMaxWidth().clickable(enabled = !running) { replace = true }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = replace, onClick = { replace = true }, enabled = !running); Text(s.importReplace)
                    }
                    if (replace) Text(s.importReplaceWarning, color = Danger, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            if (done != null) {
                Button(onClick = { onDone(done.first, done.second.size) }, shape = Shape) { Text(s.close) }
            } else {
                Button(
                    enabled = rows.isNotEmpty() && !running, shape = Shape,
                    onClick = {
                        scope.launch {
                            running = true
                            progress = 0
                            // Lines from a TCG Binder CSV carry the printing id; cards already on the phone need no lookup.
                            val known = rows.map { r -> if (r.id.isNotEmpty()) repo.card(game, r.id) else null }
                            val rest = rows.indices.filter { known[it] == null }
                            val already = rows.size - rest.size
                            val found = runCatching {
                                val looked: List<TCard?> = if (rest.isEmpty()) emptyList() else provider.resolve(rest.map { rows[it] }, langs) { progress = already + it }
                                rows.indices.map { i -> known[i] ?: looked.getOrNull(rest.indexOf(i)) }
                            }
                            running = false
                            found.onSuccess { cards ->
                                // Only clear once the lookup has worked, so a failed import loses nothing.
                                if (replace) repo.clear(game)
                                var added = 0
                                val missing = ArrayList<ImportLine>()
                                rows.forEachIndexed { i, r ->
                                    val c = cards.getOrNull(i)
                                    if (c == null) {
                                        missing += r
                                    } else if (toWishlist) {
                                        val any = r.set.isBlank() && r.number.isBlank() && r.extra.isBlank() && r.id.isBlank()
                                        val f = if (r.finish == game.finishes.first() || r.finish !in c.finishes) "" else r.finish
                                        val w = Wish(game, c.id, c.group, any, f, r.qty, System.currentTimeMillis())
                                        val old = repo.wishes.firstOrNull { it.key == w.key }
                                        repo.saveWish(if (old == null) w else old.copy(qty = old.qty + r.qty), c)
                                        added += r.qty
                                    } else {
                                        repo.add(c, if (r.finish in c.finishes) r.finish else c.finishes.first(), r.qty)
                                        added += r.qty
                                    }
                                }
                                if (missing.isEmpty()) onDone(added, 0) else result = added to missing
                            }.onFailure { error = s.importFailed }
                        }
                    },
                ) { Text(s.importButton) }
            }
        },
        dismissButton = { if (done == null) TextButton(onClick = onDismiss, enabled = !running) { Text(s.cancel) } },
    )
}

/* ---------------- About ---------------- */

const val KOFI_URL = "https://ko-fi.com/I3I24ELKD"

@Composable
fun AboutSection(title: String, body: String) {
    Spacer(Modifier.height(14.dp))
    Text(title, fontWeight = FontWeight.Bold, color = Paper)
    Spacer(Modifier.height(2.dp))
    Text(body, color = Muted, fontSize = 14.sp, lineHeight = 19.sp)
}

@Composable
fun AboutLink(text: String, onClick: () -> Unit) {
    Text(text, color = LocalPalette.current.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onClick() }.padding(vertical = 6.dp))
}

@Composable
fun ExportDialog(onText: () -> Unit, onCsv: () -> Unit, onWish: (() -> Unit)?, tradeOn: Boolean, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.exportTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExportChoice(s.formatText, s.exportTextBody, onText)
                ExportChoice(s.formatCsv, s.exportCsvBody, onCsv)
                if (onWish != null) ExportChoice(if (tradeOn) s.exportWishTrade else s.exportWish, s.exportWishBody, onWish)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}

@Composable
fun AboutDialog(games: List<Game>, onDismiss: () -> Unit, onCheckUpdate: () -> Unit = {}) {
    val s = LocalStrings.current
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }
    fun open(url: String) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            // No browser installed.
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.menuAbout) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("TCG Binder", fontSize = 22.sp, fontWeight = FontWeight.Black, color = LocalPalette.current.accent)
                Text(s.version(version), color = Muted)
                TextButton(onClick = onCheckUpdate, contentPadding = PaddingValues(0.dp)) { Text(s.updateCheckNow) }
                Spacer(Modifier.height(6.dp))
                Text(s.aboutIntro, color = Paper, fontSize = 14.sp, lineHeight = 19.sp)

                if (Game.CYBERPUNK in games) {
                    AboutSection("Cyberpunk TCG", s.aboutCyberpunk)
                    AboutLink("cyberpunktcg.com") { open("https://cyberpunktcg.com") }
                }
                if (Game.MAGIC in games) {
                    AboutSection("Magic: The Gathering", s.aboutMagic)
                    // Wording required by the Wizards of the Coast Fan Content Policy (kept in English).
                    Text(
                        "TCG Binder is unofficial Fan Content permitted under the Fan Content Policy. Not approved/endorsed by Wizards. " +
                            "Portions of the materials used are property of Wizards of the Coast. ©Wizards of the Coast LLC.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                    AboutLink("scryfall.com") { open("https://scryfall.com") }
                }
                if (Game.YUGIOH in games) {
                    AboutSection("Yu-Gi-Oh!", s.aboutYuGiOh)
                    AboutLink("ygoprodeck.com") { open("https://ygoprodeck.com") }
                }
                if (Game.POKEMON in games) {
                    AboutSection("Pokémon TCG", s.aboutPokemon)
                    AboutLink("tcgdex.dev") { open("https://www.tcgdex.dev") }
                }
                if (Game.LORCANA in games) {
                    AboutSection("Disney Lorcana", s.aboutLorcana)
                    AboutLink("lorcast.com") { open("https://lorcast.com") }
                }
                if (Game.ONEPIECE in games) {
                    AboutSection("One Piece Card Game", s.aboutOnePiece)
                    AboutLink("optcgapi.com") { open("https://optcgapi.com") }
                }
                if (Game.WEISS in games) {
                    AboutSection("Weiß Schwarz", s.aboutWeiss)
                    AboutLink("WeissSchwarz-ENG-DB") { open("https://github.com/CCondeluci/WeissSchwarz-ENG-DB") }
                }
                AboutSection(s.aboutUnofficialTitle, s.aboutUnofficialBody)
                Spacer(Modifier.height(18.dp))
                Button(onClick = { open(KOFI_URL) }, shape = Shape, modifier = Modifier.fillMaxWidth()) { Text(s.kofi, fontWeight = FontWeight.Bold) }
                Text(KOFI_URL, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

/** Opens a Cardmarket search for the card (Cyberpunk: a web search, as its Cardmarket address isn't known here). */
fun openCardmarket(ctx: android.content.Context, card: TCard, lang: AppLanguage) {
    val q = Uri.encode(card.name.substringBefore(" // "))
    val url = when (card.game) {
        Game.MAGIC -> "https://www.cardmarket.com/${lang.code}/Magic/Products/Search?searchString=$q"
        Game.YUGIOH -> "https://www.cardmarket.com/${lang.code}/YuGiOh/Products/Search?searchString=$q"
        Game.POKEMON -> "https://www.cardmarket.com/${lang.code}/Pokemon/Products/Search?searchString=$q"
        Game.CYBERPUNK -> "https://www.google.com/search?q=" + Uri.encode("cardmarket Cyberpunk TCG " + card.name)
        Game.LORCANA -> "https://www.cardmarket.com/${lang.code}/Lorcana/Products/Search?searchString=$q"
        Game.ONEPIECE -> "https://www.cardmarket.com/${lang.code}/OnePiece/Products/Search?searchString=$q"
        Game.WEISS -> "https://www.cardmarket.com/${lang.code}/WeissSchwarz/Products/Search?searchString=$q"
    }
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        // No browser installed: nothing to do.
    }
}
