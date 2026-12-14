package com.tcgbinder.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/* ---------------- Serial scan ---------------- */

/** What a serial scan assumes for every card: finish, language and (Cyberpunk) edition and product. Empty = any. */
data class SerialPreset(val finish: String, val lang: String, val edition: String = "", val product: String = "", val packMode: Boolean = false)

/** The last card a serial scan added, so it can be undone or corrected. */
data class SerialAdd(val card: TCard, val finish: String, val qty: Int, val wish: Wish?)

data class SerialState(
    val preset: SerialPreset,
    val count: Int = 0,
    val last: SerialAdd? = null,
    val paused: Boolean = false,
    /** Booster mode: the booster being opened (null until its first card) and its number in this round. */
    val pack: Pack? = null,
    val packNo: Int = 1,
)

/** The booster with one more card (booster mode only); creates the booster with its first card. */
fun SerialState.packWith(card: TCard, finish: String, qty: Int): Pack? {
    if (!preset.packMode) return pack
    val base = pack ?: Pack(java.util.UUID.randomUUID().toString(), card.game, preset.product.ifEmpty { card.set }, System.currentTimeMillis(), emptyList())
    return base.copy(cards = base.cards + List(qty) { PackCard(card.id, finish) })
}

/** The booster without the last [qty] copies of this card (for undo and corrections). */
fun Pack.without(id: String, qty: Int): Pack {
    val list = cards.toMutableList()
    repeat(qty) { val i = list.indexOfLast { it.id == id }; if (i >= 0) list.removeAt(i) }
    return copy(cards = list)
}

/**
 * Picks the printing for a serial scan without asking, or returns null when the scan isn't clear enough.
 * Codes on Magic, Yu-Gi-Oh! and Pokémon cards give the exact printing; Cyberpunk needs a sure name and a single
 * printing that fits the preset.
 */
suspend fun serialPick(result: ScanResult, preset: SerialPreset, repo: Repo): TCard? {
    val c = result.card ?: return null
    if (c.game != Game.CYBERPUNK) return if (result.exact) c else null
    if (!result.sure) return null
    val list = runCatching { repo.provider(c.game).printings(c, setOf(preset.lang)) }.getOrNull().orEmpty()
    var pool = list.filter { it.lang == preset.lang }.ifEmpty { return null }
    if (preset.edition.isNotEmpty()) pool = pool.filter { it.category == preset.edition }.ifEmpty { return null }
    if (preset.product.isNotEmpty()) pool = pool.filter { it.set == preset.product }.ifEmpty { return null }
    if (pool.size == 1) return pool.first()
    val plain = pool.filter { it.number.lastOrNull()?.isLetter() != true }
    if (plain.size == 1) return plain.first()
    if (preset.product.isEmpty()) {
        val main = plain.filter { it.set.startsWith("welcometonightcity") }
        if (main.size == 1) return main.first()
    }
    return null
}

/** The same Cyberpunk card in another edition (for correcting a serial scan). */
suspend fun otherEdition(card: TCard, edition: String, repo: Repo): TCard? {
    val list = runCatching { repo.provider(card.game).printings(card, setOf(card.lang)) }.getOrNull().orEmpty()
        .filter { it.lang == card.lang && it.category == edition }
    val plain = list.filter { it.number.lastOrNull()?.isLetter() != true }.ifEmpty { list }
    return plain.firstOrNull { it.set.startsWith("welcometonightcity") } ?: plain.firstOrNull()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SerialSetupDialog(
    game: Game, repo: Repo, langs: Set<String>, initial: SerialPreset?, onStart: (SerialPreset) -> Unit, onDismiss: () -> Unit,
    page: Boolean = false, onGallery: ((SerialPreset) -> Unit)? = null,
) {
    val s = LocalStrings.current
    var finish by remember { mutableStateOf(initial?.finish ?: game.finishes.first()) }
    var lang by remember { mutableStateOf(initial?.lang?.takeIf { it in langs } ?: if ("en" in langs) "en" else langs.first()) }
    var edition by remember { mutableStateOf(initial?.edition ?: "Retail") }
    var product by remember { mutableStateOf(initial?.product ?: "") }
    var packMode by remember { mutableStateOf(initial?.packMode ?: false) }
    LaunchedEffect(game) { if (game == Game.CYBERPUNK) runCatching { repo.refreshSets(game) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (page) s.pageScanTitle else s.serialTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(if (page) s.pageScanNote else s.serialNote(game), color = Muted, fontSize = 13.sp)
                if (game == Game.CYBERPUNK) {
                    Spacer(Modifier.height(12.dp))
                    Text(s.categoryTitle(game), fontWeight = FontWeight.Bold, color = Paper)
                    ChipRow(listOf("") + game.categories, listOf(s.anyOption) + game.categories, edition) { edition = it; product = "" }
                    val products = repo.sets[game].orEmpty().filter { edition.isEmpty() || cyberpunkEdition(it.code) == edition }
                    if (products.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(s.serialProduct, fontWeight = FontWeight.Bold, color = Paper)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = product.isEmpty(), onClick = { product = "" }, label = { Text(s.anyOption) })
                            products.forEach { set -> FilterChip(selected = product == set.code, onClick = { product = set.code }, label = { Text(set.name) }) }
                        }
                    }
                }
                if (game.finishes.size > 1) {
                    Spacer(Modifier.height(12.dp))
                    Text(s.finishTitle, fontWeight = FontWeight.Bold, color = Paper)
                    ChipRow(game.finishes, game.finishes.map { s.finishLabel(game, it) }, finish) { finish = it }
                }
                if (langs.size > 1) {
                    Spacer(Modifier.height(12.dp))
                    Text(s.serialLanguage, fontWeight = FontWeight.Bold, color = Paper)
                    ChipRow(langs.toList(), langs.map { langLabel(it) }, lang) { lang = it }
                }
                if (!page) Spacer(Modifier.height(12.dp))
                if (!page) Row(Modifier.fillMaxWidth().clickable { packMode = !packMode }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.packModeTitle, fontWeight = FontWeight.Bold, color = Paper)
                        Text(s.packModeNote, color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = packMode, onCheckedChange = { packMode = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onStart(SerialPreset(finish, lang, edition, product, packMode && !page)) }, shape = Shape) {
                Text(if (page) s.pageScanTake else s.serialStart)
            }
        },
        dismissButton = {
            Row {
                if (onGallery != null) TextButton(onClick = { onGallery(SerialPreset(finish, lang, edition, product, false)) }) { Text(s.pageScanGallery) }
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        },
    )
}

/** Edition from a Cyberpunk set code (same rule as the card list). */
fun cyberpunkEdition(code: String): String = when {
    code.contains("beta", ignoreCase = true) -> "Beta"
    code.contains("retail", ignoreCase = true) -> "Retail"
    else -> "Promo"
}

@Composable
fun SerialBar(
    state: SerialState,
    onUndo: () -> Unit,
    onEdition: (String) -> Unit,
    onFinish: (String) -> Unit,
    onPause: () -> Unit,
    onNext: () -> Unit,
    onNextPack: () -> Unit,
    onDone: () -> Unit,
) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val last = state.last
    Surface(color = p.raised, shadowElevation = 8.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.serialCount(state.count), color = p.accent, fontWeight = FontWeight.Bold)
                    if (state.preset.packMode) Text(s.packStatus(state.packNo, state.pack?.cards?.size ?: 0), color = Paper, fontSize = 12.sp)
                }
                if (state.preset.packMode) TextButton(onClick = onNextPack, enabled = (state.pack?.cards?.size ?: 0) > 0) { Text(s.packNext) }
                TextButton(onClick = onDone) { Text(s.serialDone) }
            }
            if (last != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CardPicture(last.card.imageFront, last.card.shownName, Modifier.width(40.dp).aspectRatio(last.card.game.aspect))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("✓ " + last.card.shownName, color = Paper, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(
                                last.card.setName.ifBlank { last.card.set.uppercase() }, last.card.number, langLabel(last.card.lang),
                                if (last.finish != last.card.game.finishes.first()) s.finishLabel(last.card.game, last.finish) else "",
                            ).filter { it.isNotBlank() }.joinToString(" · ") + " · +${last.qty}",
                            color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        last.wish?.let { w ->
                            val left = w.qty - last.qty
                            Text(if (left <= 0) s.wishFulfilled else s.wishLeft(left), color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(onClick = onUndo) { Text(s.undo) }
                }
                val game = last.card.game
                if (game == Game.CYBERPUNK) {
                    ChipRow(game.categories, game.categories, last.card.category, onEdition)
                } else if (last.card.finishes.size > 1) {
                    val fs = last.card.finishes.sortedBy { game.finishes.indexOf(it) }
                    ChipRow(fs, fs.map { s.finishLabel(game, it) }, last.finish, onFinish)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (state.paused || last == null) s.serialPaused else s.serialNextSoon, color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                if (!state.paused && last != null) TextButton(onClick = onPause) { Text(s.serialPause) }
                Button(onClick = onNext, shape = Shape) { Text(s.serialContinue) }
            }
        }
    }
}

/* ---------------- Wishlist ---------------- */

@Composable
fun WishDialog(card: TCard, repo: Repo, onSaved: (String) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val game = card.game
    val existing = repo.wishFor(card)
    var any by remember { mutableStateOf(existing?.anyPrinting ?: false) }
    var finish by remember { mutableStateOf(existing?.finish ?: "") }
    var qty by remember { mutableIntStateOf(existing?.qty ?: 1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.wishTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(card.shownName, fontWeight = FontWeight.Bold, color = Paper)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().clickable { any = false }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !any, onClick = { any = false })
                    Column {
                        Text(s.wishThisPrinting)
                        Text(listOf(card.setName.ifBlank { card.set.uppercase() }, card.number, langLabel(card.lang)).filter { it.isNotBlank() }.joinToString(" · "), color = Muted, fontSize = 12.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().clickable { any = true }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = any, onClick = { any = true })
                    Text(s.wishAnyPrinting)
                }
                if (game.finishes.size > 1) {
                    Spacer(Modifier.height(8.dp))
                    Text(s.finishTitle, fontWeight = FontWeight.Bold, color = Paper)
                    val fs = if (any) game.finishes else card.finishes.sortedBy { game.finishes.indexOf(it) }
                    ChipRow(listOf("") + fs, listOf(s.anyOption) + fs.map { s.finishLabel(game, it) }, finish) { finish = it }
                }
                Spacer(Modifier.height(8.dp))
                Text(s.wishQty, fontWeight = FontWeight.Bold, color = Paper)
                Stepper(qty, 1, 99) { qty = it }
            }
        },
        confirmButton = {
            Button(
                shape = Shape,
                onClick = {
                    val w = Wish(game, card.id, card.group, any, finish, qty, existing?.addedAt ?: System.currentTimeMillis())
                    if (existing != null && existing.key != w.key) repo.deleteWish(existing)
                    repo.saveWish(w, card)
                    onSaved(s.wishAdded(card.shownName))
                },
            ) { Text(s.save) }
        },
        dismissButton = {
            Row {
                if (existing != null) TextButton(onClick = { repo.deleteWish(existing); onSaved(s.wishRemoved(card.shownName)) }) { Text(s.delete, color = Danger) }
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        },
    )
}

/** A wish as a line of the game's list format: any printing → just amount and name. */
fun wishLine(provider: Provider, card: TCard, w: Wish): String = when {
    !w.anyPrinting -> provider.exportLine(card, w.finish.ifEmpty { card.finishes.firstOrNull() ?: card.game.finishes.first() }, w.qty)
    card.game == Game.CYBERPUNK -> "${w.qty}x ${card.name}"
    else -> "${w.qty} ${card.name}"
}

/** Text to share: what you're looking for and (if the trade list is on) what you offer. */
fun wishShareText(game: Game, repo: Repo, s: Strings, withTrade: Int, reserve: Boolean = false, legendKeep: Int = 0): String {
    val provider = repo.provider(game)
    val wants = repo.wishes(game).mapNotNull { w -> repo.card(game, w.id)?.let { wishLine(provider, it, w) } }.sorted()
    val offers = repo.tradeable(game, withTrade, reserve, legendKeep).sortedBy { it.first.name.lowercase() }.map { (c, f, n) -> provider.exportLine(c, f, n) }
    val out = StringBuilder()
    if (wants.isNotEmpty()) {
        out.append(s.wishHeader(game.title)).append('\n')
        wants.forEach { out.append(it).append('\n') }
    }
    if (offers.isNotEmpty()) {
        if (out.isNotEmpty()) out.append('\n')
        out.append(s.tradeHeader(game.title)).append('\n')
        offers.forEach { out.append(it).append('\n') }
    }
    return out.toString().trimEnd()
}

/* ---------------- Backup ---------------- */

@Composable
fun BackupDialog(onCreate: () -> Unit, onRestore: () -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.backupTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(s.backupBody, color = Muted, fontSize = 13.sp)
                ExportChoice(s.backupCreate, s.backupCreateBody, onCreate)
                ExportChoice(s.backupRestore, s.backupRestoreBody, onRestore)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

@Composable
fun RestoreDialog(onRestore: (replace: Boolean) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    var replace by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.backupRestore) },
        text = {
            Column {
                Row(Modifier.fillMaxWidth().clickable { replace = false }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !replace, onClick = { replace = false }); Text(s.restoreAdd)
                }
                Row(Modifier.fillMaxWidth().clickable { replace = true }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = replace, onClick = { replace = true }); Text(s.restoreReplace)
                }
                if (replace) Text(s.restoreReplaceWarning, color = Danger, fontSize = 13.sp)
            }
        },
        confirmButton = { Button(onClick = { onRestore(replace) }, shape = Shape) { Text(s.backupRestore) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}

/** A big choice button with a title and a line of explanation. */
@Composable
fun ExportChoice(title: String, body: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    OutlinedButton(onClick = onClick, shape = Shape, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(title, color = p.accent, fontWeight = FontWeight.Bold)
            Text(body, color = Muted, fontSize = 13.sp)
        }
    }
}

/* ---------------- Binder view ---------------- */

/** One binder page: 3 × 3 pockets in set order; empty pockets for cards you don't have. */
@Composable
fun BinderPage(setTitle: String, page: Int, items: List<Item>, dimmed: (Item) -> Boolean = { false }, onOpen: (Item) -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    Surface(color = p.panel, shape = Shape, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp)) {
            Text("$setTitle · ${s.page(page)}", color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            items.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { item ->
                        val c = item.card
                        val n = item.entry?.total ?: 0
                        Box(Modifier.weight(1f).aspectRatio(c.game.aspect).alpha(if (dimmed(item)) 0.18f else 1f).clip(Shape).background(p.raised).clickable { onOpen(item) }) {
                            if (n > 0) {
                                CardPicture(c.imageFront, c.shownName, Modifier.fillMaxSize())
                                Text(
                                    "×$n", color = p.onAccent, fontWeight = FontWeight.Black, fontSize = 12.sp,
                                    modifier = Modifier.align(Alignment.TopEnd).clip(Shape).background(p.accent).padding(horizontal = 5.dp),
                                )
                            } else {
                                Column(Modifier.align(Alignment.Center).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(c.number, color = Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(c.shownName, color = Muted, fontSize = 10.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 12.sp)
                                }
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

/* ---------------- Automatic backup ---------------- */

object AutoBackup {
    private const val DAY = 24L * 60 * 60 * 1000
    private const val PREFIX = "tcg-binder-auto-"

    /** Writes a backup into the chosen folder when one is due (or [force]), then keeps only the newest files. */
    suspend fun runIfDue(ctx: android.content.Context, repo: Repo, settings: Settings, force: Boolean = false): Boolean {
        val folder = settings.autoBackupFolder
        if (folder.isBlank()) return false
        val now = System.currentTimeMillis()
        if (!force && now - settings.autoBackupLast < settings.autoBackupDays * DAY) return false
        val text = repo.backup(settings)
        val keep = settings.autoBackupKeep
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val resolver = ctx.contentResolver
            val tree = android.net.Uri.parse(folder)
            val treeId = android.provider.DocumentsContract.getTreeDocumentId(tree)
            val dir = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, treeId)
            // Each profile gets its own file names, so keeping "the newest n" never deletes another profile's backups.
            val prefix = if (settings.profileId == MAIN_PROFILE) PREFIX else "$PREFIX${settings.profileId}-"
            val name = prefix + java.text.SimpleDateFormat("yyyy-MM-dd_HHmm", java.util.Locale.ROOT).format(java.util.Date(now)) + ".json"
            val doc = android.provider.DocumentsContract.createDocument(resolver, dir, "application/json", name) ?: error("no file")
            resolver.openOutputStream(doc)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: error("no stream")
            val children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
            val found = ArrayList<Pair<String, String>>()
            resolver.query(
                children,
                arrayOf(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID, android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null,
            )?.use { c -> while (c.moveToNext()) found += c.getString(0) to (c.getString(1) ?: "") }
            found.filter { (_, n) -> n.startsWith(prefix) && (settings.profileId != MAIN_PROFILE || n.removePrefix(PREFIX).firstOrNull()?.isDigit() == true) }
                .sortedByDescending { it.second }.drop(keep).forEach { (id, _) ->
                runCatching { android.provider.DocumentsContract.deleteDocument(resolver, android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id)) }
            }
        }
        settings.autoBackupDone(now)
        return true
    }
}

@Composable
fun AutoBackupSettings(settings: Settings, repo: Repo) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    val pickFolder = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            settings.updateAutoBackup(folder = uri.toString())
        }
    }
    val on = settings.autoBackupFolder.isNotBlank()
    Text(s.autoBackupTitle, fontWeight = FontWeight.Bold, color = Paper)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(s.autoBackupNote, fontSize = 12.sp, color = Muted, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = { want -> if (want) pickFolder.launch(null) else settings.updateAutoBackup(folder = "") })
    }
    if (on) {
        val folderName = android.net.Uri.decode(settings.autoBackupFolder).substringAfterLast(':').substringAfterLast('/').ifBlank { "…" }
        Text(s.autoBackupFolder(folderName), color = Paper, fontSize = 13.sp, modifier = Modifier.clickable { pickFolder.launch(null) })
        ChipRow(listOf("1", "7", "30"), listOf(s.autoDaily, s.autoWeekly, s.autoMonthly), settings.autoBackupDays.toString()) {
            settings.updateAutoBackup(days = it.toInt())
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.autoBackupKeep, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Stepper(settings.autoBackupKeep, 1, 30) { settings.updateAutoBackup(keep = it) }
        }
        val last = settings.autoBackupLast
        Text(
            if (last == 0L) s.autoBackupNever
            else s.autoBackupLast(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(last))),
            color = Muted, fontSize = 12.sp,
        )
        TextButton(onClick = {
            scope.launch {
                val ok = runCatching { AutoBackup.runIfDue(ctx, repo, settings, force = true) }.getOrDefault(false)
                status = if (ok) s.autoBackupDone else s.autoBackupFailed
            }
        }) { Text(s.autoBackupNow, color = p.accent) }
        status?.let { Text(it, color = Muted, fontSize = 12.sp) }
    }
}

/* ---------------- History ---------------- */

@Composable
fun HistoryDialog(game: Game, repo: Repo, onOpenCard: (TCard) -> Unit, onMessage: (String) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    LaunchedEffect(Unit) { repo.loadHistory() }
    val rows = repo.history.filter { it.game == game }
    val day = java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL)
    val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.historyTitle) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 480.dp)) {
                if (rows.isEmpty()) item { Text(s.historyEmpty, color = Muted) }
                rows.groupBy { day.format(java.util.Date(it.time)) }.forEach { (d, list) ->
                    item(key = "d-$d") {
                        Text(d, color = p.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                    }
                    items(list.size, key = { list[it].rowId }) { i ->
                        val r = list[i]
                        val c = repo.card(game, r.id)
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(time.format(java.util.Date(r.time)), color = Muted, fontSize = 12.sp, modifier = Modifier.width(48.dp))
                            Column(Modifier.weight(1f).clickable { c?.let(onOpenCard) }) {
                                Text(c?.shownName ?: r.id, color = Paper, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (c != null) {
                                    Text(
                                        listOf(c.set.uppercase(), c.number, if (r.finish != game.finishes.first()) s.finishLabel(game, r.finish) else "").filter { it.isNotBlank() }.joinToString(" · "),
                                        color = Muted, fontSize = 11.sp, maxLines = 1,
                                    )
                                }
                            }
                            Text(if (r.delta > 0) "+${r.delta}" else "${r.delta}", color = if (r.delta > 0) p.accent else Danger, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { repo.undoHistory(r); onMessage(s.historyUndone) }) { Text(s.undo, fontSize = 12.sp) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

/* ---------------- Booster diary ---------------- */

/** Rarity rank for "best pull": position in the game's rarity order (unknown rarities count lowest). */
fun rarityRank(game: Game, r: String): Int = game.rarityOrder.indexOfFirst { it.equals(r, ignoreCase = true) }

@Composable
fun PackDiaryDialog(game: Game, repo: Repo, onOpenCard: (TCard) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val packs = repo.packs(game).sortedByDescending { it.openedAt }
    val pulls = packs.flatMap { pk -> pk.cards.mapNotNull { pc -> repo.card(game, pc.id)?.let { it to pc.finish } } }
    var open by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Pack?>(null) }
    val date = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.packsTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(s.packsSummary(packs.size, pulls.size), color = Paper, fontWeight = FontWeight.Bold)
                if (packs.isNotEmpty()) {
                    Text(s.packsAverage(pulls.size.toFloat() / packs.size), color = Muted, fontSize = 13.sp)
                }
                val top = pulls.filter { rarityRank(game, it.first.rarity) >= 0 }
                    .sortedWith(compareByDescending<Pair<TCard, String>> { rarityRank(game, it.first.rarity) }.thenByDescending { if (it.second != game.finishes.first()) 1 else 0 })
                    .distinctBy { it.first.id + it.second }.take(5)
                if (top.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(s.packsTopPulls, fontWeight = FontWeight.Bold, color = Paper)
                    top.forEach { (c, f) ->
                        Row(Modifier.fillMaxWidth().clickable { onOpenCard(c) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            CardPicture(c.imageFront, c.shownName, Modifier.width(30.dp).aspectRatio(game.aspect))
                            Spacer(Modifier.width(8.dp))
                            Text(c.shownName + if (f != game.finishes.first()) " · " + s.finishLabel(game, f) else "", color = Paper, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.rarityLabel(game, c.rarity), color = p.accent, fontSize = 12.sp)
                        }
                    }
                }
                if (pulls.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(s.packsByRarity, fontWeight = FontWeight.Bold, color = Paper)
                    pulls.groupBy { it.first.rarity }.toList().sortedByDescending { rarityRank(game, it.first) }.forEach { (r, l) ->
                        if (r.isNotBlank()) ShareRow(s.rarityLabel(game, r), l.size, pulls.size, p.second)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(s.packsList, fontWeight = FontWeight.Bold, color = Paper)
                if (packs.isEmpty()) Text(s.packsEmpty, color = Muted, fontSize = 13.sp)
                packs.forEachIndexed { i, pk ->
                    val cards = pk.cards.mapNotNull { pc -> repo.card(game, pc.id)?.let { it to pc.finish } }
                    val best = cards.maxByOrNull { rarityRank(game, it.first.rarity) }
                    Column(Modifier.fillMaxWidth().clip(Shape).clickable { open = if (open == pk.id) null else pk.id }.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("#${packs.size - i} · " + (repo.setInfo(game, pk.product)?.name ?: pk.product.uppercase()), color = Paper, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(s.packCards(pk.cards.size), color = Muted, fontSize = 12.sp)
                        }
                        Text(date.format(java.util.Date(pk.openedAt)) + (best?.let { " · ★ " + it.first.shownName } ?: ""), color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (open == pk.id) {
                        cards.forEach { (c, f) ->
                            Row(Modifier.fillMaxWidth().clickable { onOpenCard(c) }.padding(start = 12.dp, top = 2.dp, bottom = 2.dp)) {
                                Text(c.shownName + if (f != game.finishes.first()) " · " + s.finishLabel(game, f) else "", color = Paper, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(s.rarityLabel(game, c.rarity), color = Muted, fontSize = 12.sp)
                            }
                        }
                        TextButton(onClick = { confirm = pk }) { Text(s.packDelete, color = Danger) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
    confirm?.let { pk ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(s.packDelete) },
            text = { Text(s.packDeleteNote) },
            confirmButton = { Button(onClick = { repo.deletePack(pk); confirm = null }, shape = Shape) { Text(s.delete) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(s.cancel) } },
        )
    }
}
