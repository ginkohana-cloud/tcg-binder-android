package com.tcgbinder.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/* ---------------- Reading deck lists ---------------- */

/** A line of a pasted deck list before lookup: a list line, or a Yu-Gi-Oh! passcode from a .ydk file. */
data class DeckRow(val section: String, val qty: Int, val line: ImportLine?, val passcode: String? = null)

private val headerWords = mapOf(
    "deck" to "main", "main" to "main", "main deck" to "main", "maindeck" to "main", "mainboard" to "main",
    "sideboard" to "side", "side" to "side", "side deck" to "side", "companion" to "side",
    "extra" to "extra", "extra deck" to "extra", "commander" to "commander",
    "pokemon" to "main", "trainer" to "main", "energy" to "main",
)

/** PTCG Live lines: "4 Pikachu ex SVI 57" (the set abbreviation isn't TCGdex's set id, so only the name is used). */
private val ptcgLine = Regex("""^(\d+)\s+(.+?)\s+([A-Z][A-Z0-9-]{1,6})\s+(\d+[a-zA-Z]?)$""")
private val genericLine = Regex("""^(\d+)\s*[x×]?\s+(.+?)\s*$""", RegexOption.IGNORE_CASE)

/** Reads a deck list (Arena/Moxfield text, .ydk, PTCG Live, "3x Name" lines). Returns rows and the number of lines not understood. */
fun parseDeck(game: Game, provider: Provider, text: String): Pair<List<DeckRow>, Int> {
    val rows = ArrayList<DeckRow>()
    var skipped = 0
    var section = "main"
    for (raw in text.lines()) {
        val l = raw.trim()
        if (l.isEmpty()) continue
        val lower = l.lowercase()
        // .ydk sections
        if (lower.startsWith("#") || lower.startsWith("!")) {
            when {
                lower.startsWith("#main") -> section = "main"
                lower.startsWith("#extra") -> section = "extra"
                lower.startsWith("!side") -> section = "side"
            }
            continue
        }
        if (game == Game.YUGIOH && l.all { it.isDigit() } && l.length >= 5) {
            rows += DeckRow(section, 1, null, l)
            continue
        }
        if (!l.first().isDigit()) {
            val head = norm(l.substringBefore(":").substringBefore("(")).trim()
            val sec = headerWords[head]
            if (sec != null) section = sec else if (!head.startsWith("total")) skipped++
            continue
        }
        val pm = if (game == Game.POKEMON) ptcgLine.matchEntire(l) else null
        if (pm != null) {
            val q = pm.groupValues[1].toIntOrNull() ?: 0
            if (q > 0) rows += DeckRow(section, q, ImportLine(q, pm.groupValues[2].trim(), "", "", game.finishes.first(), "en"))
            continue
        }
        val parsed = provider.parse(l).first.firstOrNull()
        if (parsed != null) {
            rows += DeckRow(section, parsed.qty, parsed)
            continue
        }
        val m = genericLine.matchEntire(l)
        val q = m?.groupValues?.get(1)?.toIntOrNull() ?: 0
        if (m == null || q <= 0) {
            skipped++
            continue
        }
        rows += DeckRow(section, q, ImportLine(q, m.groupValues[2].trim(), "", "", game.finishes.first(), "en"))
    }
    return rows to skipped
}

/** Looks up the rows of a deck list. Returns the deck lines, the cards behind them and the rows not found. */
suspend fun resolveDeck(game: Game, repo: Repo, langs: Set<String>, rows: List<DeckRow>, onProgress: (Int) -> Unit): Triple<List<DeckLine>, List<TCard>, List<DeckRow>> {
    val provider = repo.provider(game)
    val cards = arrayOfNulls<TCard>(rows.size)
    val codes = rows.mapNotNull { it.passcode }
    if (codes.isNotEmpty() && provider is YuGiOhProvider) {
        val found = provider.byPasscodes(codes)
        rows.forEachIndexed { i, r -> r.passcode?.let { cards[i] = found[it.trim().toLongOrNull()?.toString() ?: it] } }
    }
    val idx = rows.indices.filter { rows[it].line != null }
    if (idx.isNotEmpty()) {
        val got = provider.resolve(idx.map { rows[it].line!! }, setOf("en") + langs) { onProgress(codes.size + it) }
        idx.forEachIndexed { k, i -> cards[i] = got.getOrNull(k) }
    }
    val missing = rows.filterIndexed { i, _ -> cards[i] == null }
    val merged = LinkedHashMap<String, DeckLine>()
    rows.forEachIndexed { i, r ->
        val c = cards[i] ?: return@forEachIndexed
        val k = r.section + "|" + c.group
        val old = merged[k]
        merged[k] = if (old == null) DeckLine(r.section, c.id, c.group, r.qty) else old.copy(qty = old.qty + r.qty)
    }
    return Triple(merged.values.toList(), cards.filterNotNull().distinctBy { it.id }, missing)
}

/** The deck as text in the usual format of the game. */
fun deckText(deck: Deck, repo: Repo): String {
    val g = deck.game
    val order = listOf("commander", "main", "extra", "side")
    val bySection = deck.lines.groupBy { it.section }.toSortedMap(compareBy { order.indexOf(it).let { i -> if (i < 0) 99 else i } })
    if (g == Game.YUGIOH) {
        val sb = StringBuilder()
        listOf("main" to "#main", "extra" to "#extra", "side" to "!side").forEach { (sec, head) ->
            sb.append(head).append('\n')
            bySection[sec].orEmpty().forEach { l -> repeat(l.qty) { sb.append(l.group).append('\n') } }
        }
        return sb.toString().trimEnd()
    }
    val heads = mapOf("commander" to "Commander", "main" to "Deck", "extra" to "Extra", "side" to "Sideboard")
    return bySection.entries.joinToString("\n\n") { (sec, lines) ->
        val body = lines.joinToString("\n") { l ->
            val name = repo.card(g, l.id)?.name ?: l.group
            if (g == Game.CYBERPUNK) "${l.qty}x $name" else "${l.qty} $name"
        }
        if (bySection.size > 1 || sec != "main") (heads[sec] ?: sec) + "\n" + body else body
    }
}

/* ---------------- Screens ---------------- */

@Composable
fun DecksDialog(game: Game, repo: Repo, onOpen: (String) -> Unit, onNew: () -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val decks = repo.decks(game).sortedBy { it.name.lowercase() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.decksTitle) },
        text = {
            LazyColumn(Modifier.heightIn(max = 460.dp)) {
                if (decks.isEmpty()) item { Text(s.decksEmpty, color = Muted) }
                items(decks, key = { it.id }) { d ->
                    val total = d.lines.sumOf { it.qty }
                    val have = d.lines.groupBy { it.pinned to (if (it.pinned) it.id else it.group) }.values.sumOf { ls ->
                        minOf(ls.sumOf { it.qty }, repo.ownedFor(game, ls.first()))
                    }
                    Row(
                        Modifier.fillMaxWidth().clip(Shape).clickable { onOpen(d.id) }.padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(d.name, color = Paper, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$have / $total", color = if (have >= total) p.accent else Muted, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onNew, shape = Shape) { Text(s.deckNew) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

@Composable
fun NewDeckDialog(game: Game, repo: Repo, langs: Set<String>, onCreated: (Deck) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val provider = repo.provider(game)
    var name by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var notFound by remember { mutableStateOf<List<DeckRow>?>(null) }
    var created by remember { mutableStateOf<Deck?>(null) }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: "" }.getOrElse { error = s.fileReadError; "" }
            if (name.isBlank()) name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.').orEmpty()
        }
    }
    val (rows, skipped) = remember(text) { parseDeck(game, provider, text) }
    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = { Text(s.deckNew) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val nf = notFound
                if (nf != null) {
                    Text(s.notFoundTitle(nf.size), color = Danger)
                    nf.forEach { r -> Text("${r.qty} ${r.line?.name ?: r.passcode.orEmpty()}", color = Muted, fontSize = 13.sp) }
                } else {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, singleLine = true, label = { Text(s.deckName) }, modifier = Modifier.fillMaxWidth(), enabled = !running)
                    Spacer(Modifier.height(8.dp))
                    Text(s.deckListIntro(game), color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { openFile.launch(arrayOf("text/*", "application/octet-stream")) }, shape = Shape, enabled = !running) { Text(s.openTextFile) }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = text, onValueChange = { text = it; error = null }, label = { Text(s.cardList) }, minLines = 5, maxLines = 12, modifier = Modifier.fillMaxWidth(), enabled = !running)
                    if (text.isNotBlank()) Text(s.recognised(rows.size, skipped), color = if (rows.isEmpty()) Danger else p.accent, fontWeight = FontWeight.Bold)
                    error?.let { Text(it, color = Danger) }
                    if (running) {
                        Text(s.importing(progress, rows.size), color = Muted)
                        LinearProgressIndicator(progress = { if (rows.isEmpty()) 0f else progress.toFloat() / rows.size }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            val c = created
            if (c != null) {
                Button(onClick = { onCreated(c) }, shape = Shape) { Text(s.deckOpen) }
            } else {
                Button(
                    enabled = name.isNotBlank() && !running, shape = Shape,
                    onClick = {
                        if (rows.isEmpty()) {
                            val d = Deck(UUID.randomUUID().toString(), game, name.trim(), emptyList(), System.currentTimeMillis())
                            repo.saveDeck(d)
                            onCreated(d)
                        } else scope.launch {
                            running = true
                            val r = runCatching { resolveDeck(game, repo, langs, rows) { progress = it } }
                            running = false
                            r.onSuccess { (lines, cards, missing) ->
                                val d = Deck(UUID.randomUUID().toString(), game, name.trim(), lines, System.currentTimeMillis())
                                repo.saveDeck(d, cards)
                                if (missing.isEmpty()) onCreated(d) else {
                                    notFound = missing
                                    created = d
                                }
                            }.onFailure { error = s.importFailed }
                        }
                    },
                ) { Text(s.deckCreate) }
            }
        },
        dismissButton = { if (created == null) TextButton(onClick = onDismiss, enabled = !running) { Text(s.cancel) } },
    )
}

@Composable
fun DeckDialog(
    deck: Deck,
    repo: Repo,
    langs: Set<String>,
    onOpenCard: (TCard) -> Unit,
    onMessage: (String) -> Unit,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val game = deck.game
    val provider = repo.provider(game)
    var query by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        if (query.trim().length < 2) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        suggestions = runCatching { provider.autocomplete(query.trim(), langs) }.getOrDefault(emptyList()).take(8)
    }

    fun update(lines: List<DeckLine>) = repo.saveDeck(deck.copy(lines = lines.filter { it.qty > 0 }))

    val total = deck.lines.sumOf { it.qty }
    val have = deck.lines.groupBy { it.pinned to (if (it.pinned) it.id else it.group) }.values.sumOf { ls -> minOf(ls.sumOf { it.qty }, repo.ownedFor(game, ls.first())) }
    val order = listOf("commander", "main", "extra", "side")

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = p.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(p.bar).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("←", color = p.onBar, fontSize = 22.sp) }
                    Column(Modifier.weight(1f).clickable { renaming = true }) {
                        Text(deck.name, color = p.onBar, fontWeight = FontWeight.Black, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.deckSummary(have, total), color = p.onBar, fontSize = 12.sp)
                    }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                shape = Shape, enabled = have < total,
                                onClick = {
                                    var n = 0
                                    deck.lines.groupBy { it.pinned to (if (it.pinned) it.id else it.group) }.values.forEach { ls ->
                                        val l = ls.first()
                                        val miss = ls.sumOf { it.qty } - repo.ownedFor(game, l)
                                        if (miss > 0) {
                                            val w = Wish(game, l.id, l.group, !l.pinned, "", miss, System.currentTimeMillis())
                                            val old = repo.wishes.firstOrNull { it.key == w.key }
                                            repo.saveWish(if (old == null) w else old.copy(qty = maxOf(old.qty, miss)))
                                            n += miss
                                        }
                                    }
                                    onMessage(s.deckWished(n))
                                },
                            ) { Text(s.deckMissingToWish) }
                            OutlinedButton(onClick = { onShare(deckText(deck, repo)) }, shape = Shape) { Text(s.deckShare) }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, label = { Text(s.deckAddCard) }, modifier = Modifier.fillMaxWidth())
                        suggestions.forEach { name ->
                            Text(
                                name, color = Paper,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    query = ""
                                    suggestions = emptyList()
                                    scope.launch {
                                        val c = runCatching { provider.byName(name, langs) }.getOrNull()
                                        if (c == null) {
                                            onMessage(s.lookupFailed)
                                        } else {
                                            repo.store(listOf(c))
                                            val existing = deck.lines.firstOrNull { it.section == "main" && it.group == c.group && !it.pinned }
                                            update(
                                                if (existing != null) deck.lines.map { if (it === existing) it.copy(qty = it.qty + 1) else it }
                                                else deck.lines + DeckLine("main", c.id, c.group, 1),
                                            )
                                        }
                                    }
                                }.padding(vertical = 8.dp, horizontal = 4.dp),
                            )
                        }
                    }
                    deck.lines.groupBy { it.section }.toSortedMap(compareBy { order.indexOf(it).let { i -> if (i < 0) 99 else i } }).forEach { (sec, lines) ->
                        item(key = "h-$sec") {
                            Text(s.deckSection(sec) + " · " + lines.sumOf { it.qty }, color = p.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                        }
                        items(lines.sortedBy { (repo.card(game, it.id)?.name ?: it.group).lowercase() }, key = { "$sec|${it.id}|${it.pinned}" }) { l ->
                            val c = repo.card(game, l.id)
                            val owned = repo.ownedFor(game, l)
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(38.dp).clickable { c?.let(onOpenCard) }) {
                                    if (c != null) CardPicture(c.imageFront, c.shownName, Modifier.fillMaxWidth().aspectRatio(game.aspect))
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f).clickable { c?.let(onOpenCard) }) {
                                    Text(c?.shownName ?: l.group, color = Paper, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val status = when {
                                        owned >= l.qty -> "✓ " + s.deckOwned(owned)
                                        owned > 0 -> "◐ " + s.deckOwned(owned)
                                        else -> "✗ " + s.deckOwned(0)
                                    }
                                    Text(
                                        status + if (l.pinned && c != null) " · 📌 ${c.set.uppercase()} ${c.number}" else "",
                                        color = if (owned >= l.qty) p.accent else if (owned > 0) Paper else Danger, fontSize = 12.sp, maxLines = 1,
                                    )
                                }
                                TextButton(onClick = { update(deck.lines.map { if (it === l) it.copy(pinned = !it.pinned) else it }) }) {
                                    Text(if (l.pinned) "📌" else "○", fontSize = 16.sp)
                                }
                                TextButton(onClick = { update(deck.lines.map { if (it === l) it.copy(qty = it.qty - 1) else it }) }) { Text("−", fontSize = 20.sp) }
                                Text("${l.qty}", color = Paper, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { update(deck.lines.map { if (it === l) it.copy(qty = it.qty + 1) else it }) }) { Text("+", fontSize = 20.sp) }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(16.dp))
                        Text(s.deckPinNote, color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { confirmDelete = true }) { Text(s.deckDelete, color = Danger) }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(s.deckDelete) },
            text = { Text(s.deckDeleteConfirm(deck.name)) },
            confirmButton = { Button(onClick = { confirmDelete = false; repo.deleteDeck(deck); onDismiss() }, shape = Shape) { Text(s.delete) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(s.cancel) } },
        )
    }
    if (renaming) {
        var n by remember { mutableStateOf(deck.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(s.deckName) },
            text = { OutlinedTextField(value = n, onValueChange = { n = it.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { Button(enabled = n.isNotBlank(), onClick = { renaming = false; repo.saveDeck(deck.copy(name = n.trim())) }, shape = Shape) { Text(s.save) } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text(s.cancel) } },
        )
    }
}
