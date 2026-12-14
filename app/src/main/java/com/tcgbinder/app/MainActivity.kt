package com.tcgbinder.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Main text colour of the open binder (light or dark design). */
val Paper: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.text

/** Secondary text colour of the open binder. */
val Muted: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.muted

/** Light badge background that stays light in both designs. */
val Chalk = Color(0xFFF2F0F7)
val Danger = Color(0xFFE2584B)
val Shape = RoundedCornerShape(10.dp)

/** Colours of the binder that is open. */
val LocalPalette = staticCompositionLocalOf { Game.MAGIC.palette }

/** Set choice that stands for "all sets" instead of one set. */
const val ALL_SETS = "*"

/** True where the whole game can sensibly be loaded onto the phone (few sets, small lists). */
fun wholeGame(game: Game) = game == Game.CYBERPUNK || game == Game.POKEMON

/** The sets behind the "all sets" choice: every set where that's practical, otherwise every set you own cards from. */
fun allSetCodes(game: Game, repo: Repo): List<String> =
    if (wholeGame(game)) repo.sets[game].orEmpty().map { it.code }
    else repo.owned(game).map { it.second.set }.filter { it.isNotBlank() }.distinct()

enum class Sort { NAME, QTY, RECENT, SET, NUMBER, DEX, RARITY }

/** Pokédex number of a Pokémon card, if known. */
fun dexOf(c: TCard): Int = c.stats.firstOrNull { it.first == "dex" }?.second?.toIntOrNull() ?: Int.MAX_VALUE

/** Which cards the binder shows: yours, the ones missing from a set, or a whole set. */
enum class Show {
    MINE, MISSING, ALL, WISH, TRADE;

    /** Views that show a set (or all sets). */
    val setView: Boolean get() = this == MISSING || this == ALL
}

/** A tile: a printing and your entry for it (null if you don't have it). */
data class Item(val card: TCard, val entry: Entry?, val wish: Wish? = null, val trade: Int = 0, val tradeFinish: String = "") {
    val gridKey: String get() = wish?.key ?: (card.id + "|" + tradeFinish)
}

sealed class ScanState {
    object Reading : ScanState()
    data class Done(val uri: Uri?, val result: ScanResult) : ScanState()
}

fun finishSymbol(game: Game, f: String) = when {
    f == game.finishes.first() -> ""
    f == "foil" -> "✦"
    f == "etched" -> "E"
    f == "reverse" -> "R"
    f == "holo" -> "H"
    f == "1st" -> "1st"
    else -> f.take(3)
}

/** The card databases of all games. */
fun providersFor(ctx: Context): Map<Game, Provider> = mapOf(
    Game.CYBERPUNK to CyberpunkProvider(ctx),
    Game.MAGIC to MagicProvider(),
    Game.YUGIOH to YuGiOhProvider(),
    Game.POKEMON to PokemonProvider(),
    Game.LORCANA to LorcanaProvider(ctx),
    Game.ONEPIECE to OnePieceProvider(ctx),
    Game.WEISS to WeissProvider(ctx),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ctx = applicationContext
        val profiles = ProfileStore(ctx)
        intent?.getStringExtra("profile")?.let { profiles.select(it) }
        profileStore = profiles
        val providers = providersFor(ctx)
        setContent {
            val pid = profiles.current
            key(pid) {
                val settings = remember { Settings(ctx, pid) }
                val repo = remember { Repo(ctx, providers, pid) }
                CompositionLocalProvider(LocalStrings provides stringsFor(settings.language)) {
                    if (!settings.setupDone || settings.games.isEmpty()) {
                        val back = profiles.list.firstOrNull { it.id != pid && Settings(ctx, it.id).setupDone }
                        Themed(Game.MAGIC, settings) { Onboarding(settings, profiles.profile(), onBack = back?.let { b -> { profiles.select(b.id) } }) }
                    } else {
                        val game = settings.current?.takeIf { it in settings.games } ?: settings.games.first()
                        Themed(game, settings) {
                            key(game) { BinderScreen(game, repo, settings, profiles) }
                        }
                    }
                }
            }
        }
    }

    private var profileStore: ProfileStore? = null

    /** Opened from a widget of another profile: switch to it. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra("profile")?.let { profileStore?.select(it) }
    }
}

@Composable
fun Themed(game: Game, settings: Settings, content: @Composable () -> Unit) {
    val light = settings.theme == "light" || (settings.theme == "system" && !isSystemInDarkTheme())
    val p = game.paletteFor(light)
    val scheme = if (light) {
        lightColorScheme(
            primary = p.accent, onPrimary = p.onAccent,
            secondary = p.second, onSecondary = Color.White,
            background = p.background, onBackground = p.text,
            surface = p.panel, onSurface = p.text,
            surfaceVariant = p.raised, onSurfaceVariant = p.muted,
        )
    } else {
        darkColorScheme(
            primary = p.accent, onPrimary = p.onAccent,
            secondary = p.second, onSecondary = Color.White,
            background = p.background, onBackground = p.text,
            surface = p.panel, onSurface = p.text,
            surfaceVariant = p.raised, onSurfaceVariant = p.muted,
        )
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPalette provides p) { content() }
    }
}

/** The game's name as a styled word (plain lettering in the game's colours, not the official logo). */
@Composable
fun Wordmark(game: Game, size: TextUnit, color: Color = game.palette.onBar) {
    when (game) {
        Game.CYBERPUNK -> Text(
            "CYBERPUNK", color = color, fontSize = size, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
            letterSpacing = 1.sp, maxLines = 1,
        )
        Game.MAGIC -> Text(
            "MAGIC", color = color, fontSize = size, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp, maxLines = 1,
        )
        Game.YUGIOH -> Text(
            "YU-GI-OH!", color = color, fontSize = size, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic, maxLines = 1,
        )
        Game.POKEMON -> Text(
            "POKÉMON", fontSize = size, fontWeight = FontWeight.Black, maxLines = 1,
            style = TextStyle(color = Color(0xFFFFCB05), shadow = Shadow(Color(0xFF2A5CAA), Offset(3f, 3f), 0f)),
        )
        Game.LORCANA -> Text(
            "LORCANA", color = if (color == Color.Unspecified) Color(0xFFD9A441) else color, fontSize = size, fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, letterSpacing = 3.sp, maxLines = 1,
        )
        Game.ONEPIECE -> Text(
            "ONE PIECE", color = color, fontSize = size, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, maxLines = 1,
            style = TextStyle(shadow = Shadow(Color(0x99000000), Offset(2f, 2f), 0f)),
        )
        Game.WEISS -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text("WEIß", color = color, fontSize = size, fontWeight = FontWeight.Light, letterSpacing = 2.sp, maxLines = 1)
            Text(" SCHWARZ", color = color, fontSize = size, fontWeight = FontWeight.Black, letterSpacing = 1.sp, maxLines = 1)
        }
    }
}

/* ---------------- First start ---------------- */

@Composable
fun Onboarding(settings: Settings, profile: Profile? = null, onBack: (() -> Unit)? = null) {
    val s = LocalStrings.current
    var chosen by remember { mutableStateOf(settings.games.toSet()) }
    Column(
        Modifier.fillMaxSize().background(LocalPalette.current.background).verticalScroll(rememberScrollState()).padding(20.dp),
    ) {
        if (onBack != null) TextButton(onClick = onBack) { Text("‹ " + s.tradeBack) }
        Spacer(Modifier.height(24.dp))
        Text("TCG Binder", color = Paper, fontSize = 34.sp, fontWeight = FontWeight.Black)
        if (profile != null && profile.name.isNotBlank()) Text(profile.icon + " " + profile.name, color = LocalPalette.current.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(s.welcome, color = Muted, fontSize = 16.sp)
        Spacer(Modifier.height(18.dp))
        Text(s.appLanguage, color = Paper, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AppLanguage.values().forEach { l ->
                FilterChip(selected = settings.language == l, onClick = { settings.updateLanguage(l) }, label = { Text(l.label) })
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(s.chooseBinders, color = Paper, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(s.chooseBindersNote, color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Game.values().forEach { g ->
            val on = g in chosen
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(Shape)
                    .border(BorderStroke(if (on) 3.dp else 1.dp, if (on) g.palette.accent else Color(0xFF3A3846)), Shape)
                    .background(g.palette.bar)
                    .clickable { chosen = if (on) chosen - g else chosen + g }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Wordmark(g, 24.sp)
                    Text(g.title, color = g.palette.onBar.copy(alpha = 0.8f), fontSize = 13.sp)
                }
                Checkbox(
                    checked = on, onCheckedChange = { chosen = if (on) chosen - g else chosen + g },
                    colors = CheckboxDefaults.colors(checkedColor = g.palette.onBar, checkmarkColor = g.palette.bar, uncheckedColor = g.palette.onBar),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { settings.finishSetup(chosen.toList()) }, enabled = chosen.isNotEmpty(), shape = Shape,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(s.start, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        Text(s.changeLater, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/* ---------------- One binder ---------------- */

@Composable
fun BinderScreen(game: Game, repo: Repo, settings: Settings, profiles: ProfileStore) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val provider = repo.provider(game)
    val langs = settings.languagesFor(game, provider.defaultLanguages)

    var query by rememberSaveable { mutableStateOf("") }
    var rarityFilter by rememberSaveable { mutableStateOf("All") }
    var locationFilter by rememberSaveable { mutableStateOf("All") }
    var binderMode by rememberSaveable { mutableStateOf(false) }
    var decksOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var tradeOpen by remember { mutableStateOf(false) }
    var profilesOpen by remember { mutableStateOf(false) }
    var achOpen by remember { mutableStateOf(false) }
    var packsOpen by remember { mutableStateOf(false) }
    var newDeck by remember { mutableStateOf(false) }
    var deckId by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryFilter by rememberSaveable { mutableStateOf("All") }
    var typeFilter by rememberSaveable { mutableStateOf("All") }
    var specialOnly by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(Sort.NAME) }
    var show by rememberSaveable { mutableStateOf(Show.MINE) }
    var selectedSet by rememberSaveable { mutableStateOf<String?>(null) }
    var moreFilters by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var binderMenu by remember { mutableStateOf(false) }
    var scan by remember { mutableStateOf<ScanState?>(null) }
    var manual by remember { mutableStateOf(false) }
    var manualDraft by remember { mutableStateOf<ManualDraft?>(null) }
    var foundPlaceholders by remember { mutableStateOf<List<Pair<TCard, TCard>>>(emptyList()) }
    var update by remember { mutableStateOf<AppRelease?>(null) }
    var statsOpen by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var backupOpen by remember { mutableStateOf(false) }
    var restoreText by remember { mutableStateOf<String?>(null) }
    var serialSetup by remember { mutableStateOf(false) }
    var serial by remember { mutableStateOf<SerialState?>(null) }
    var serialPreset by remember { mutableStateOf<SerialPreset?>(null) }
    var serialTick by remember { mutableIntStateOf(0) }
    var liveOpen by remember { mutableStateOf(false) }
    var pageSetup by remember { mutableStateOf(false) }
    var pagePreset by remember { mutableStateOf<SerialPreset?>(null) }
    var pageMode by remember { mutableStateOf(false) }
    var pageReading by remember { mutableStateOf(false) }
    var pageCells by remember { mutableStateOf<List<PageCell>?>(null) }
    var wishCard by remember { mutableStateOf<TCard?>(null) }
    var aboutOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var setPicker by remember { mutableStateOf(false) }
    var setLoading by remember { mutableStateOf(false) }
    var setLoadDone by remember { mutableIntStateOf(0) }
    var setLoadTotal by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var infoId by rememberSaveable { mutableStateOf<String?>(null) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var shotUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var lastFinish by rememberSaveable { mutableStateOf(game.finishes.first()) }

    fun msg(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }

    LaunchedEffect(game) {
        val new = runCatching { repo.refreshSets(game) }.getOrDefault(emptyList())
        if (new.isNotEmpty()) msg(s.newSetsFound(new.take(3).joinToString(", ") { it.name } + if (new.size > 3) " …" else ""))
    }
    // Achievements: announce newly reached ones once (the first time, everything already reached is taken as seen).
    val achKey = repo.entries.sumOf { it.total } * 31 + repo.packs.size * 7 + repo.decks.size * 3 + repo.wishes.size
    LaunchedEffect(achKey) {
        delay(800)
        runCatching { TcgWidget.refreshAll(ctx) }
        val done = achievements(repo, settings.games).filter { it.done }
        val ids = done.map { it.id }.toSet()
        if (!settings.achievementsInitialised) {
            settings.seenAchievements = ids
        } else {
            val fresh = done.filter { it.id !in settings.seenAchievements }
            if (fresh.isNotEmpty()) {
                settings.seenAchievements = settings.seenAchievements + ids
                val a = fresh.first()
                msg("🏆 " + s.achText(a.key, a.n, (a.game ?: game).title).first + if (fresh.size > 1) " (+${fresh.size - 1})" else "")
            }
        }
    }
    // Cards without a picture: look again once a day (databases add pictures of new sets later).
    LaunchedEffect(game) {
        val job = "images_" + game.key
        if (game in setOf(Game.MAGIC, Game.YUGIOH, Game.POKEMON) && System.currentTimeMillis() - settings.lastRun(job) > 24L * 60 * 60 * 1000) {
            if (runCatching { repo.refreshMissingImages(game) }.isSuccess) settings.markRun(job)
        }
    }
    // Placeholders (cards entered by hand): once a day, ask the database whether it knows them now.
    LaunchedEffect(game) {
        val job = "placeholders_" + game.key
        if (repo.placeholderCount(game) > 0 && System.currentTimeMillis() - settings.lastRun(job) > 20L * 60 * 60 * 1000) {
            val found = runCatching { repo.checkPlaceholders(game, langs) }
            if (found.isSuccess) {
                settings.markRun(job)
                if (found.getOrThrow().isNotEmpty()) foundPlaceholders = found.getOrThrow()
            }
        }
    }
    // New app version on GitHub: look once a day (unless switched off or that version was skipped).
    LaunchedEffect(Unit) {
        if (settings.updateCheck && System.currentTimeMillis() - settings.lastRun("update") > 24L * 60 * 60 * 1000) {
            val r = Updates.latest() ?: return@LaunchedEffect
            settings.markRun("update")
            if (Updates.isNewer(r.version, Updates.installedVersion(ctx)) && r.version != settings.skippedVersion) update = r
        }
    }
    // Pokémon texts are stored differently since this version (energy symbols, no HTML): reload owned cards once.
    LaunchedEffect(game) {
        if (game == Game.POKEMON && !settings.done("pokemon_text_2")) {
            if (runCatching { repo.refreshOwned(game) }.isSuccess) settings.markDone("pokemon_text_2")
        }
    }
    LaunchedEffect(Unit) {
        val r = runCatching { AutoBackup.runIfDue(ctx, repo, settings) }
        if (r.isFailure) msg(s.autoBackupFailed)
    }
    LaunchedEffect(settings.tradeKeep[game]) { if ((settings.tradeKeep[game] ?: 0) == 0 && show == Show.TRADE) show = Show.MINE }


    LaunchedEffect(show, repo.sets[game]) {
        if (show.setView && selectedSet == null) {
            selectedSet = repo.owned(game).groupingBy { it.second.set }.eachCount().filterKeys { it.isNotBlank() }.maxByOrNull { it.value }?.key
                ?: repo.sets[game].orEmpty().maxByOrNull { it.releasedAt }?.code
        }
    }
    LaunchedEffect(show, selectedSet, repo.sets[game]) {
        val code = selectedSet
        if (show.setView && code == ALL_SETS) {
            val todo = allSetCodes(game, repo).filter { repo.setLists["${game.key}:$it"] == null }
            if (todo.isNotEmpty()) {
                setLoading = true
                setLoadTotal = todo.size
                setLoadDone = 0
                var failed = 0
                for (c in todo) {
                    if (runCatching { repo.loadSet(game, c) }.isFailure) failed++
                    setLoadDone++
                }
                setLoading = false
                setLoadTotal = 0
                if (failed > 0) msg(s.setLoadFailed)
            }
        } else if (show.setView && code != null && repo.setLists["${game.key}:$code"] == null) {
            setLoading = true
            runCatching { repo.loadSet(game, code) }.onFailure { msg(s.setLoadFailed) }
            setLoading = false
        }
    }

    fun wishNote(w: Wish?, qty: Int): String = when {
        w == null -> ""
        w.qty - qty <= 0 -> " · " + s.wishFulfilled
        else -> " · " + s.wishLeft(w.qty - qty)
    }

    /** Adds a card during a serial scan and shows it in the bar. */
    fun serialAdd(card: TCard, finish: String, qty: Int) {
        scope.launch {
            val full = repo.complete(card)
            val f = if (finish in full.finishes) finish else full.finishes.first()
            val w = repo.add(full, f, qty)
            serial = serial?.let { st ->
                val pk = st.packWith(full, f, qty)
                if (pk != null && st.preset.packMode) repo.savePack(pk)
                st.copy(count = st.count + qty, last = SerialAdd(full, f, qty, w), paused = false, pack = pk)
            }
            serialTick++
        }
    }

    fun read(uri: Uri) {
        scan = ScanState.Reading
        scope.launch {
            val lines = runCatching { Photos.read(ctx, uri) }.getOrNull()
            val scanLangs = serial?.let { setOf(it.preset.lang) + langs } ?: langs
            val result = runCatching { provider.scan(lines.orEmpty(), scanLangs) }.getOrElse { ScanResult(null, false) }
            val st = serial
            val pick = if (st != null) serialPick(result, st.preset, repo) else null
            if (st != null && pick != null) {
                scan = null
                serialAdd(pick, st.preset.finish, 1)
            } else {
                scan = ScanState.Done(uri, result)
            }
        }
    }

    /** Experimental binder page scan: read a photo of a 9-pocket page. */
    fun readPage(uri: Uri) {
        val preset = pagePreset ?: return
        pageReading = true
        scope.launch {
            val cells = runCatching { scanPage(ctx, uri, game, repo, langs, preset) }.getOrNull()
            pageReading = false
            if (cells == null) msg(s.pageNoText) else pageCells = cells
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = shotUri
        if (pageMode) {
            pageMode = false
            if (ok && uri != null) readPage(uri)
        } else if (ok && uri != null) read(uri)
        else serial = serial?.copy(paused = true)
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) read(uri) }
    val pickPage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) readPage(uri) }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val sep = if (settings.language == AppLanguage.EN) ',' else ';'
        val text = ListFormat.csv(repo.owned(game), sep, s.csvHeader) { s.finishLabel(game, it) }
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: error("no stream") }.isSuccess
            }
            msg(if (ok) s.csvSaved else s.csvFailed)
        }
    }

    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = repo.backup(settings)
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } ?: error("no stream") }.isSuccess
            }
            msg(if (ok) s.backupSaved else s.backupFailed)
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } }.getOrNull() }
            if (text.isNullOrBlank()) msg(s.restoreFailed) else restoreText = text
        }
    }

    fun openCamera() {
        val dir = File(ctx.cacheDir, "shots").apply { mkdirs() }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", File(dir, "shot-${System.currentTimeMillis()}.jpg"))
        shotUri = uri
        try {
            takePicture.launch(uri)
        } catch (e: ActivityNotFoundException) {
            msg(s.noCamera)
            serial = serial?.copy(paused = true)
        }
    }

    // Serial scan: after a card was added, the camera opens again by itself unless paused.
    LaunchedEffect(serialTick) {
        if (serialTick > 0) {
            delay(2500)
            val st = serial
            if (st != null && !st.paused && scan == null && !liveOpen) openCamera()
        }
    }

    fun add(card: TCard, finish: String, qty: Int, next: Boolean) {
        scope.launch {
            val full = repo.complete(card)
            val f = if (finish in full.finishes) finish else full.finishes.first()
            if (serial != null) {
                val w = repo.add(full, f, qty)
                serial = serial?.let { st ->
                    val pk = st.packWith(full, f, qty)
                    if (pk != null && st.preset.packMode) repo.savePack(pk)
                    st.copy(count = st.count + qty, last = SerialAdd(full, f, qty, w), paused = !next, pack = pk)
                }
                if (next && !liveOpen) openCamera()
                return@launch
            }
            val w = repo.add(full, f, qty)
            lastFinish = f
            val tag = if (f != game.finishes.first()) ", " + s.finishLabel(game, f) else ""
            msg(s.added(qty, "${full.shownName} (${full.set.uppercase()} ${full.number}$tag)") + wishNote(w, qty))
            if (next) openCamera()
        }
    }

    /** Asks the database right now whether it knows one placeholder. */
    fun checkPlaceholder(id: String) {
        scope.launch {
            val found = runCatching { repo.checkPlaceholders(game, langs) }.getOrDefault(emptyList()).filter { it.first.id == id }
            if (found.isEmpty()) {
                msg(s.checkNothing)
            } else {
                infoId = null
                foundPlaceholders = found
            }
        }
    }

    fun change(card: TCard, finish: String, delta: Int) {
        if (repo.entry(game, card.id) == null && card.brief && delta > 0) {
            scope.launch {
                val w = repo.change(repo.complete(card), finish, delta)
                if (w != null) msg(card.shownName + wishNote(w, delta))
            }
        } else {
            val w = repo.change(card, finish, delta)
            if (w != null) msg(card.shownName + wishNote(w, delta))
        }
    }

    fun refreshAll() {
        if (refreshing) return
        refreshing = true
        scope.launch {
            val r = runCatching {
                repo.refreshSets(game, force = true)
                repo.refreshOwned(game)
            }
            refreshing = false
            msg(if (r.isSuccess) s.refreshed(r.getOrDefault(0)) else s.refreshFailed)
        }
    }

    // ---- what the grid shows ----
    val entriesSnap = repo.entries.filter { it.game == game }
    val code = selectedSet
    val codes = when (code) {
        null -> emptyList()
        ALL_SETS -> allSetCodes(game, repo)
        else -> listOf(code)
    }
    val loadedLists = codes.count { repo.setLists["${game.key}:$it"] != null }
    val tradeKeep = settings.tradeKeep[game] ?: 0
    val wishSnap = repo.wishes.filter { it.game == game }
    val pool: List<Item> = remember(entriesSnap, show, code, codes.size, loadedLists, repo.cards.size, wishSnap, tradeKeep, settings.legendKeep) {
        when (show) {
            Show.MINE -> entriesSnap.mapNotNull { e -> repo.card(game, e.id)?.let { Item(it, e) } }
            Show.WISH -> repo.wishes(game).mapNotNull { w -> repo.card(game, w.id)?.let { Item(it, repo.entry(game, it.id), wish = w) } }
            Show.TRADE -> repo.tradeable(game, tradeKeep, settings.has(game, "reserve"), settings.legendKeep).map { (c, f, n) -> Item(c, repo.entry(game, c.id), trade = n, tradeFinish = f) }
            Show.MISSING -> {
                val have = repo.ownedSlots(game)
                codes.flatMap { repo.setCards(game, it) }.filter { it.slot !in have }.distinctBy { it.id }.map { Item(it, null) }
            }
            Show.ALL -> {
                val ownedBySlot = entriesSnap.filter { it.total > 0 }.mapNotNull { e -> repo.card(game, e.id)?.let { Item(it, e) } }.groupBy { it.card.slot }
                codes.flatMap { repo.setCards(game, it) }.flatMap { c -> ownedBySlot[c.slot] ?: listOf(Item(c, null)) }.distinctBy { it.card.id }
            }
        }
    }
    val rarities = remember(pool) {
        val present = pool.map { it.card.rarity }.filter { it.isNotBlank() }.toSet()
        game.rarityOrder.filter { it in present } + present.filter { it !in game.rarityOrder }.sorted()
    }
    val extras = settings.extras[game].orEmpty()
    val binderDefault = "binder" in extras && "binderDefault" in extras
    val useLoc = "loc" in extras
    val locations = if (useLoc) entriesSnap.filter { it.total > 0 && it.location.isNotBlank() }.map { it.location }.distinct().sorted() else emptyList()
    LaunchedEffect(binderDefault) {
        if (binderDefault) {
            if (show == Show.MINE || show == Show.MISSING) show = Show.ALL
            binderMode = true
        }
    }
    val shown = remember(pool, query, rarityFilter, categoryFilter, typeFilter, specialOnly, sort, locationFilter, useLoc) {
        val q = norm(query)
        pool.filter { (c, e) ->
            (rarityFilter == "All" || c.rarity == rarityFilter) &&
                (!useLoc || locationFilter == "All" || e?.location == locationFilter) &&
                (categoryFilter == "All" || c.category == categoryFilter) &&
                (typeFilter == "All" || c.types.any { it.equals(typeFilter, true) } || c.typeLine.contains(typeFilter, true)) &&
                (!specialOnly || (e != null && e.special > 0)) &&
                (q.isEmpty() || norm(listOf(c.name, c.printedName, c.setName, c.set, c.number, c.typeLine, e?.location.orEmpty(), e?.note.orEmpty(), e?.grade.orEmpty()).joinToString(" ")).contains(q))
        }.let { list ->
            val byName = compareBy<Item>({ it.card.name.lowercase() }, { it.card.set }, { numberKey(it.card.number) }, { it.card.lang })
            val bySet = compareBy<Item>({ it.card.set }, { numberKey(it.card.number) }, { it.card.number }, { it.card.lang })
            when (sort) {
                Sort.NAME -> list.sortedWith(byName)
                Sort.QTY -> list.sortedWith(compareByDescending<Item> { it.entry?.total ?: 0 }.then(byName))
                Sort.RECENT -> list.sortedWith(compareByDescending<Item> { it.entry?.addedAt ?: 0L }.then(byName))
                Sort.SET -> list.sortedWith(if (show == Show.MINE) compareByDescending<Item> { it.card.releasedAt }.then(bySet) else bySet)
                Sort.NUMBER -> list.sortedWith(compareBy<Item>({ numberKey(it.card.number) }, { it.card.number }).then(bySet))
                Sort.DEX -> list.sortedWith(compareBy<Item> { dexOf(it.card) }.then(bySet))
                Sort.RARITY -> list.sortedWith(compareByDescending<Item> { game.rarityOrder.indexOf(it.card.rarity) }.then(byName))
            }
        }
    }
    val owned = repo.owned(game)
    val setProgress = if (codes.isEmpty() || setLoading) null else {
        val slots = codes.flatMap { repo.setCards(game, it) }.map { it.slot }.toSet()
        val have = owned.map { it.second.slot }.toSet()
        if (slots.isEmpty()) null else slots.count { it in have } to slots.size
    }
    val activeFilters = listOf(categoryFilter, typeFilter, if (useLoc) locationFilter else "All").count { it != "All" } + if (specialOnly) 1 else 0

    val serialBar: @Composable () -> Unit = {
            serial?.let { st ->
                SerialBar(
                    state = st,
                    onUndo = {
                        st.last?.let { l ->
                            repo.change(l.card, l.finish, -l.qty)
                            l.wish?.let { repo.saveWish(it) }
                            val pk = st.pack?.without(l.card.id, l.qty)?.also { if (it.cards.isEmpty()) repo.deletePack(it) else repo.savePack(it) }
                            serial = st.copy(count = maxOf(0, st.count - l.qty), last = null, paused = true, pack = pk?.takeIf { it.cards.isNotEmpty() })
                            msg(s.serialUndone)
                        }
                    },
                    onEdition = { ed ->
                        val l = st.last
                        if (l != null && ed != l.card.category) {
                            serial = st.copy(paused = true)
                            scope.launch {
                                val other = otherEdition(l.card, ed, repo)
                                if (other == null) {
                                    msg(s.printingsFailed)
                                } else {
                                    repo.change(l.card, l.finish, -l.qty)
                                    l.wish?.let { repo.saveWish(it) }
                                    val full = repo.complete(other)
                                    val f = if (l.finish in full.finishes) l.finish else full.finishes.first()
                                    val w = repo.add(full, f, l.qty)
                                    serial = serial?.let { cur ->
                                        val pk = cur.pack?.without(l.card.id, l.qty)?.let { it.copy(cards = it.cards + List(l.qty) { PackCard(full.id, f) }) }
                                        pk?.let { repo.savePack(it) }
                                        cur.copy(last = SerialAdd(full, f, l.qty, w), pack = pk ?: cur.pack)
                                    }
                                }
                            }
                        }
                    },
                    onFinish = { f ->
                        val l = st.last
                        if (l != null && f != l.finish) {
                            repo.change(l.card, l.finish, -l.qty)
                            l.wish?.let { repo.saveWish(it) }
                            val w = repo.add(l.card, f, l.qty)
                            val pk = st.pack?.without(l.card.id, l.qty)?.let { it.copy(cards = it.cards + List(l.qty) { PackCard(l.card.id, f) }) }
                            pk?.let { repo.savePack(it) }
                            serial = st.copy(last = l.copy(finish = f, wish = w), paused = true, pack = pk ?: st.pack)
                        }
                    },
                    onPause = { serial = st.copy(paused = true) },
                    onNext = { serial = st.copy(paused = false); if (!liveOpen) openCamera() },
                    onNextPack = {
                        serial = st.copy(pack = null, packNo = st.packNo + 1, last = null, paused = false)
                        msg(s.packClosed(st.packNo))
                        if (!liveOpen) openCamera()
                    },
                    onDone = {
                        serial = null
                        liveOpen = false
                        msg(s.serialSummary(st.count))
                    },
                )
            }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = p.background,
        bottomBar = { if (!liveOpen) serialBar() },
        floatingActionButton = {
            if (serial == null) {
                // "+": everything that adds cards.
                var addOpen by remember { mutableStateOf(false) }
                Box {
                    FloatingActionButton(onClick = { addOpen = true }, containerColor = p.accent, contentColor = p.onAccent, shape = CircleShape) {
                        Text("+", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(expanded = addOpen, onDismissRequest = { addOpen = false }) {
                        listOfNotNull<Pair<String, () -> Unit>>(
                            s.menuScanCamera to { openCamera() },
                            s.menuSerial to { serialSetup = true },
                            if (settings.pageScan) s.menuPageScan to { pageSetup = true } else null,
                            s.menuScanPhotos to { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            s.menuSearchAdd to { manual = true },
                        ).forEach { (text, action) ->
                            DropdownMenuItem(text = { Text(text) }, onClick = { addOpen = false; action() })
                        }
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            // ---- top bar: binder name with dropdown, counts, menu ----
            Row(
                Modifier.fillMaxWidth().background(p.bar).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    Row(
                        Modifier.clip(Shape).clickable(enabled = settings.games.size > 1) { binderMenu = true }.padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Wordmark(game, 22.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (profiles.list.size > 1) {
                                    // Tap the profile to switch.
                                    Text(
                                        profiles.profile().let { it.icon + " " + it.label(s) + " ▾" },
                                        color = p.onBar, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                                        modifier = Modifier.clip(Shape).clickable { profilesOpen = true }.padding(end = 8.dp),
                                    )
                                }
                                Text(
                                    s.topCounts(owned.size, owned.sumOf { it.first.total }) + if (refreshing) " · " + s.updating else "",
                                    color = p.onBar, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (settings.games.size > 1) Text("  ▾", color = p.onBar, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(expanded = binderMenu, onDismissRequest = { binderMenu = false }) {
                        settings.games.forEach { g ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(14.dp).clip(CircleShape).background(g.palette.bar))
                                        Spacer(Modifier.width(10.dp))
                                        Wordmark(g, 18.sp, color = if (g == Game.POKEMON) Color.Unspecified else Paper)
                                    }
                                },
                                onClick = { binderMenu = false; settings.select(g) },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text(s.manageBinders) }, onClick = { binderMenu = false; settingsOpen = true })
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(3) { Box(Modifier.width(22.dp).height(3.dp).background(p.onBar)) }
                        }
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        // Grouped menu; adding cards lives in the "+" button.
                        val groups: List<Pair<String, List<Pair<String, () -> Unit>>>> = listOf(
                            s.menuGroupCollection to listOfNotNull(
                                s.menuStats to { statsOpen = true },
                                s.menuAchievements to { achOpen = true },
                                s.menuHistory to { historyOpen = true },
                                if (repo.packs.any { it.game == game }) s.menuPacks to { packsOpen = true } else null,
                                if ("decks" in extras) s.menuDecks to { decksOpen = true } else null,
                            ),
                            s.menuGroupData to listOf(
                                s.menuTrade to { tradeOpen = true },
                                s.menuImport to { importing = true },
                                s.menuExport to { exporting = true },
                                s.menuBackup to { backupOpen = true },
                            ),
                            s.menuGroupApp to listOf(
                                s.menuSettings to { settingsOpen = true },
                                s.menuAbout to { aboutOpen = true },
                            ),
                        )
                        groups.forEachIndexed { i, (title, items) ->
                            if (i > 0) HorizontalDivider()
                            Text(title, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp))
                            items.forEach { (text, action) ->
                                DropdownMenuItem(text = { Text(text) }, onClick = { menuOpen = false; action() })
                            }
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Controls(
                        game = game,
                        query = query, onQuery = { query = it },
                        show = show, onShow = { show = it }, shownCount = shown.size, tradeOn = tradeKeep > 0,
                        setName = when (code) {
                            null -> null
                            ALL_SETS -> s.allSetsOption(wholeGame(game))
                            else -> repo.setInfo(game, code)?.name?.let { "$it (${code.uppercase()})" } ?: code.uppercase()
                        },
                        setProgress = setProgress, setLoading = setLoading,
                        setLoadText = if (setLoading && setLoadTotal > 1) s.loadingSetsProgress(setLoadDone, setLoadTotal) else null,
                        onPickSet = { setPicker = true },
                        rarities = rarities, rarity = rarityFilter, onRarity = { rarityFilter = it },
                        locations = locations, location = locationFilter, onLocation = { locationFilter = it },
                        binderOn = "binder" in extras, binderMode = binderMode, onBinderMode = { binderMode = it },
                        binderDefault = binderDefault,
                        more = moreFilters, onMore = { moreFilters = !moreFilters }, activeFilters = activeFilters,
                        category = categoryFilter, onCategory = { categoryFilter = it },
                        type = typeFilter, onType = { typeFilter = it },
                        specialOnly = specialOnly, onSpecialOnly = { specialOnly = it },
                        sort = sort, onSort = { sort = it },
                    )
                }
                val binderView = binderMode && "binder" in extras && show == Show.ALL
                if (binderView) {
                    val ownedBySlot = pool.filter { (it.entry?.total ?: 0) > 0 }.groupBy { it.card.slot }
                    // Pockets keep their place; search and filters dim what doesn't match and hide pages without a match.
                    val filtering = query.isNotBlank() || rarityFilter != "All" || activeFilters > 0
                    val matching = shown.map { it.card.slot }.toSet()
                    val pages = codes.flatMap { c ->
                        val slots = repo.setCards(game, c).sortedWith(compareBy({ numberKey(it.number) }, { it.number })).distinctBy { it.slot }
                        slots.map { card -> ownedBySlot[card.slot]?.first() ?: Item(card, null) }.chunked(9).mapIndexed { i, page -> Triple(c, i + 1, page) }
                    }.filter { (_, _, page) -> !filtering || page.any { it.card.slot in matching } }
                    if (pages.isEmpty() && !setLoading) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(if (code == null) s.pickSetFirst else s.noMatch, color = Muted, modifier = Modifier.padding(20.dp))
                        }
                    }
                    items(pages, key = { "page-${it.first}-${it.second}" }, span = { GridItemSpan(maxLineSpan) }) { (c, n, page) ->
                        val title = (repo.setInfo(game, c)?.name ?: c.uppercase())
                        BinderPage(title, n, page, dimmed = { filtering && it.card.slot !in matching }, onOpen = { infoId = it.card.id })
                    }
                } else if (show == Show.MINE && entriesSnap.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(vertical = 40.dp, horizontal = 10.dp)) {
                            Text(s.emptyTitle, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Paper)
                            Spacer(Modifier.height(8.dp))
                            Text(s.emptyBody(game), color = Muted, fontSize = 16.sp)
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { openCamera() }, shape = Shape) { Text(s.scanFirst) }
                        }
                    }
                } else if (shown.isEmpty() && !setLoading) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            when {
                                show.setView && code == null -> s.pickSetFirst
                                show == Show.WISH -> s.wishEmpty
                                show == Show.TRADE -> s.tradeEmpty
                                show == Show.MISSING && pool.isEmpty() -> s.nothingMissing
                                else -> s.noMatch
                            },
                            color = Muted, modifier = Modifier.padding(20.dp),
                        )
                    }
                }
                val wishedIds = wishSnap.filter { !it.anyPrinting }.map { it.id }.toSet()
                val wishedGroups = wishSnap.filter { it.anyPrinting }.map { it.group }.toSet()
                if (!binderView) items(shown, key = { it.gridKey }) { item ->
                    val wished = item.card.id in wishedIds || item.card.group in wishedGroups
                    CardTile(
                        item, onChange = { f, d -> change(item.card, f, d) }, onOpen = { infoId = item.card.id },
                        wished = if (show == Show.MINE || show == Show.TRADE) null else wished,
                        showCondition = "cond" in extras,
                        showGrade = "grade" in extras,
                        onWish = {
                            val w = repo.wishFor(item.card)
                            if (w != null) {
                                repo.deleteWish(w)
                                msg(s.wishRemoved(item.card.shownName))
                            } else {
                                repo.saveWish(Wish(game, item.card.id, item.card.group, false, "", 1, System.currentTimeMillis()), item.card)
                                msg(s.wishAdded(item.card.shownName))
                            }
                        },
                    )
                }
            }
        }
    }

    when (val st = scan) {
        is ScanState.Reading -> AlertDialog(
            onDismissRequest = {},
            title = { Text(s.readingTitle) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Spacer(Modifier.width(16.dp))
                    Text(s.readingBody)
                }
            },
            confirmButton = {},
        )
        is ScanState.Done -> AddDialog(
            game = game, initial = st.result.card, candidates = st.result.candidates, exact = st.result.exact, photo = st.uri,
            repo = repo, langs = langs, lastFinish = serial?.preset?.finish ?: lastFinish,
            onAdd = { card, f, q, next -> scan = null; add(card, f, q, next) },
            onDismiss = { scan = null; serial = serial?.copy(paused = true) },
            onManual = { name -> manualDraft = ManualDraft(st.uri, name); scan = null; serial = serial?.copy(paused = true) },
        )
        null -> {}
    }

    if (manual) {
        AddDialog(
            game = game, initial = null, candidates = emptyList(), exact = false, photo = null, repo = repo, langs = langs, lastFinish = lastFinish,
            onAdd = { card, f, q, _ -> manual = false; add(card, f, q, false) },
            onDismiss = { manual = false },
            onManual = { name -> manualDraft = ManualDraft(null, name); manual = false },
        )
    }

    manualDraft?.let { d ->
        ManualCardDialog(
            game = game, draft = d, repo = repo, langs = langs, lastFinish = lastFinish,
            onDone = { card, f, q ->
                manualDraft = null
                lastFinish = f
                msg(s.added(q, card.shownName))
            },
            onDismiss = { manualDraft = null },
        )
    }

    if (foundPlaceholders.isNotEmpty()) {
        PlaceholderFoundDialog(
            found = foundPlaceholders,
            onSwitch = { pairs ->
                pairs.forEach { (ph, real) -> repo.migratePlaceholder(ph, real) }
                foundPlaceholders = emptyList()
                msg(s.switched(pairs.size))
            },
            onLater = { foundPlaceholders = emptyList() },
        )
    }

    val info = infoId?.let { repo.card(game, it) }
    if (info != null) {
        InfoDialog(
            card = info, repo = repo, langs = langs,
            onShow = { c -> repo.keep(listOf(c)); infoId = c.id },
            onAdd = { c, f -> add(c, f, 1, false) },
            onEdit = { infoId = null; editId = info.id },
            onWish = { wishCard = info },
            extras = extras,
            onDismiss = { infoId = null },
            onCheck = if (info.manual) ({ checkPlaceholder(info.id) }) else null,
        )
    }

    val editEntry = editId?.let { repo.entry(game, it) }
    val editCard = editId?.let { repo.card(game, it) }
    if (editEntry != null && editCard != null) {
        EditDialog(
            entry = editEntry, card = editCard, repo = repo, langs = langs, extras = extras,
            onSave = { to, counts, loc, cond, note, grade -> repo.move(editEntry, to, counts, loc, cond, note, grade); editId = null; msg(s.saved) },
            onDelete = {
                editId = null
                repo.delete(editEntry)
                scope.launch {
                    val r = snackbar.showSnackbar(s.deleted(editCard.shownName), actionLabel = s.undo, duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) repo.save(editEntry)
                }
            },
            onDismiss = { editId = null },
        )
    }

    if (setPicker) {
        SetPickerDialog(
            game = game, repo = repo, current = selectedSet,
            onPick = { c -> selectedSet = c; setPicker = false; if (!show.setView) show = if (binderDefault) Show.ALL else Show.MISSING },
            onDismiss = { setPicker = false },
        )
    }
    if (statsOpen) StatsDialog(game, repo, onOpenSet = { c -> statsOpen = false; selectedSet = c; show = if (binderDefault) Show.ALL else Show.MISSING }, onDismiss = { statsOpen = false }, almost = "almost" in extras)
    if (settingsOpen) SettingsDialog(
        settings, repo, onDismiss = { settingsOpen = false },
        onProfiles = { settingsOpen = false; profilesOpen = true },
        onRefresh = { settingsOpen = false; refreshAll() },
    )
    if (aboutOpen) AboutDialog(settings.games, onDismiss = { aboutOpen = false }, onCheckUpdate = {
        scope.launch {
            val r = Updates.latest()
            when {
                r == null -> msg(s.updateFailed)
                Updates.isNewer(r.version, Updates.installedVersion(ctx)) -> { aboutOpen = false; update = r }
                else -> msg(s.updateNone)
            }
        }
    })
    update?.let { r ->
        UpdateDialog(
            release = r, installed = Updates.installedVersion(ctx),
            onSkip = { settings.skipVersion(r.version); update = null },
            onDismiss = { update = null },
        )
    }
    if (exporting) {
        ExportDialog(
            onText = {
                exporting = false
                val text = repo.owned(game).sortedWith(compareBy({ it.second.name.lowercase() }, { it.second.set }, { numberKey(it.second.number) }))
                    .flatMap { (e, c) -> e.counts.filterValues { it > 0 }.map { (f, q) -> provider.exportLine(c, f, q) } }
                    .joinToString("\n")
                shareList(ctx, text, s.exportChooser)
            },
            onCsv = {
                exporting = false
                val day = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                saveCsv.launch("tcg-binder-${game.key}-$day.csv")
            },
            onWish = if (repo.wishes(game).isEmpty() && tradeKeep == 0) null else {
                {
                    exporting = false
                    shareList(ctx, wishShareText(game, repo, s, tradeKeep, settings.has(game, "reserve"), settings.legendKeep), s.exportChooser)
                }
            },
            tradeOn = tradeKeep > 0,
            onDismiss = { exporting = false },
        )
    }
    if (profilesOpen) {
        ProfilesDialog(profiles, onDismiss = { profilesOpen = false })
    }
    if (tradeOpen) {
        TradeDialog(game, repo, settings, langs, onShare = { text -> shareList(ctx, text, s.exportChooser) }, onDismiss = { tradeOpen = false })
    }
    if (achOpen) {
        AchievementsDialog(game, repo, settings.games, onDismiss = { achOpen = false })
    }
    if (historyOpen) {
        HistoryDialog(game, repo, onOpenCard = { c -> repo.keep(listOf(c)); infoId = c.id }, onMessage = { msg(it) }, onDismiss = { historyOpen = false })
    }
    if (packsOpen) {
        PackDiaryDialog(game, repo, onOpenCard = { c -> repo.keep(listOf(c)); infoId = c.id }, onDismiss = { packsOpen = false })
    }
    if (decksOpen) {
        DecksDialog(
            game, repo,
            onOpen = { id -> decksOpen = false; deckId = id },
            onNew = { decksOpen = false; newDeck = true },
            onDismiss = { decksOpen = false },
        )
    }
    if (newDeck) {
        NewDeckDialog(game, repo, langs, onCreated = { d -> newDeck = false; deckId = d.id }, onDismiss = { newDeck = false; decksOpen = true })
    }
    deckId?.let { id -> repo.decks.firstOrNull { it.id == id } }?.let { d ->
        DeckDialog(
            deck = d, repo = repo, langs = langs,
            onOpenCard = { c -> repo.keep(listOf(c)); infoId = c.id },
            onMessage = { msg(it) },
            onShare = { text -> shareList(ctx, text, s.exportChooser) },
            onDismiss = { deckId = null; decksOpen = true },
        )
    }
    serial?.let { st ->
        if (liveOpen) {
            LiveScanDialog(
                game = game, repo = repo, langs = langs, state = st, sound = settings.liveSound,
                onAdd = { c -> serialAdd(c, st.preset.finish, 1) },
                onUnclear = { r ->
                    serial = serial?.copy(paused = true)
                    scan = ScanState.Done(null, r)
                },
                onClose = {
                    liveOpen = false
                    serial?.let { msg(s.serialSummary(it.count)) }
                    serial = null
                },
                bar = serialBar,
            )
        }
    }
    if (pageSetup) {
        SerialSetupDialog(
            game = game, repo = repo, langs = langs, initial = pagePreset ?: serialPreset, page = true,
            onStart = { preset -> pageSetup = false; pagePreset = preset; pageMode = true; openCamera() },
            onGallery = { preset ->
                pageSetup = false
                pagePreset = preset
                pickPage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { pageSetup = false },
        )
    }
    if (pageReading) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(s.pageReading) },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = {},
        )
    }
    pageCells?.let { cells ->
        val preset = pagePreset ?: SerialPreset(game.finishes.first(), preferredLang(langs))
        PageReviewDialog(
            game = game, repo = repo, langs = langs, preset = preset, initial = cells,
            onAdd = { cards, next ->
                pageCells = null
                scope.launch {
                    cards.forEach { c ->
                        val full = repo.complete(c)
                        repo.add(full, if (preset.finish in full.finishes) preset.finish else full.finishes.first(), 1)
                    }
                    msg(s.pageAdded(cards.size))
                    if (next) {
                        pageMode = true
                        openCamera()
                    }
                }
            },
            onRetake = { pageCells = null; pageMode = true; openCamera() },
            onDismiss = { pageCells = null },
        )
    }
    if (serialSetup) {
        SerialSetupDialog(
            game = game, repo = repo, langs = langs, initial = serialPreset,
            onStart = { preset ->
                serialSetup = false
                serialPreset = preset
                serial = SerialState(preset)
                if (settings.liveScan) liveOpen = true else openCamera()
            },
            onDismiss = { serialSetup = false },
        )
    }
    wishCard?.let { c ->
        WishDialog(c, repo, onSaved = { text -> wishCard = null; msg(text) }, onDismiss = { wishCard = null })
    }
    if (backupOpen) {
        BackupDialog(
            onCreate = {
                backupOpen = false
                val day = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                saveBackup.launch("tcg-binder-backup-$day.json")
            },
            onRestore = { backupOpen = false; openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            onDismiss = { backupOpen = false },
        )
    }
    restoreText?.let { text ->
        RestoreDialog(
            onRestore = { replace ->
                restoreText = null
                val r = runCatching { repo.restore(text, settings, replace) }
                r.onSuccess { (e, w) -> msg(s.restored(e, w)) }.onFailure { msg(s.restoreFailed) }
            },
            onDismiss = { restoreText = null },
        )
    }
    if (importing) {
        ImportDialog(
            game = game, repo = repo, langs = langs,
            onDone = { added, notFound -> importing = false; msg(s.imported(added, notFound)) },
            onDismiss = { importing = false },
        )
    }
}

fun shareList(ctx: Context, text: String, chooserTitle: String) {
    if (text.isEmpty()) return
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(send, chooserTitle))
}

/** A row of filter chips. Values are internal keys; labels are what the user sees. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChipRow(values: List<String>, labels: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { i, v ->
            FilterChip(selected = selected == v, onClick = { onSelect(v) }, label = { Text(labels.getOrElse(i) { v }) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Controls(
    game: Game,
    query: String, onQuery: (String) -> Unit,
    show: Show, onShow: (Show) -> Unit, shownCount: Int, tradeOn: Boolean,
    setName: String?, setProgress: Pair<Int, Int>?, setLoading: Boolean, setLoadText: String?, onPickSet: () -> Unit,
    rarities: List<String>, rarity: String, onRarity: (String) -> Unit,
    locations: List<String>, location: String, onLocation: (String) -> Unit,
    binderOn: Boolean, binderMode: Boolean, onBinderMode: (Boolean) -> Unit, binderDefault: Boolean,
    more: Boolean, onMore: () -> Unit, activeFilters: Int,
    category: String, onCategory: (String) -> Unit,
    type: String, onType: (String) -> Unit,
    specialOnly: Boolean, onSpecialOnly: (Boolean) -> Unit,
    sort: Sort, onSort: (Sort) -> Unit,
) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = query, onValueChange = onQuery, singleLine = true, placeholder = { Text(s.search) }, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onMore, shape = Shape) { Text(if (activeFilters > 0) "${s.filters} ($activeFilters)" else s.filters) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                val views = Show.values().filter { (it != Show.TRADE || tradeOn) && !(binderDefault && (it == Show.MINE || it == Show.MISSING)) }
                val viewLabels = views.map { v ->
                    when (v) {
                        Show.MINE -> s.showMine
                        Show.MISSING -> s.showMissing
                        Show.ALL -> s.showSet
                        Show.WISH -> s.showWish
                        Show.TRADE -> s.showTrade
                    }
                }
                ChipRow(views.map { it.name }, viewLabels, show.name) { onShow(Show.valueOf(it)) }
            }
            Text("$shownCount", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
        }
        if (show.setView) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onPickSet, shape = Shape, modifier = Modifier.weight(1f)) {
                    Text(setName ?: s.chooseSet, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("  ▾")
                }
                Spacer(Modifier.width(8.dp))
                if (setLoading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else if (setProgress != null) Text("${setProgress.first}/${setProgress.second}", color = p.accent, fontWeight = FontWeight.Bold)
            }
            if (setLoadText != null) Text(setLoadText, color = Muted, fontSize = 12.sp)
            if (binderOn && show == Show.ALL) {
                ChipRow(listOf("grid", "binder"), listOf(s.viewGrid, s.viewBinder), if (binderMode) "binder" else "grid") { onBinderMode(it == "binder") }
            }
        }
        if (rarities.isNotEmpty()) ChipRow(listOf("All") + rarities, listOf(s.allRarities) + rarities.map { s.rarityLabel(game, it) }, rarity, onRarity)
        if (more) {
            if (locations.isNotEmpty()) {
                Text(s.locationTitle, color = Muted, fontSize = 13.sp)
                ChipRow(listOf("All") + locations, listOf(s.all) + locations, location, onLocation)
            }
            Text(s.categoryTitle(game), color = Muted, fontSize = 13.sp)
            ChipRow(listOf("All") + game.categories, listOf(s.all) + game.categories.map { s.categoryLabel(game, it) }, category, onCategory)
            Text(s.cardType, color = Muted, fontSize = 13.sp)
            ChipRow(listOf("All") + game.types, listOf(s.all) + game.types.map { s.typeLabel(game, it) }, type, onType)
            if (game.finishes.size > 1) FilterChip(selected = specialOnly, onClick = { onSpecialOnly(!specialOnly) }, label = { Text(s.specialOnly(game)) })
            Text(s.sortBy, color = Muted, fontSize = 13.sp)
            val sorts = Sort.values().filter { it != Sort.DEX || game == Game.POKEMON }
            val sortLabels = sorts.map { o ->
                when (o) {
                    Sort.NAME -> s.sortName
                    Sort.QTY -> s.sortQty
                    Sort.RECENT -> s.sortRecent
                    Sort.SET -> s.sortSet
                    Sort.NUMBER -> s.sortNumber
                    Sort.DEX -> s.sortDex
                    Sort.RARITY -> s.sortRarity
                }
            }
            ChipRow(sorts.map { it.name }, sortLabels, sort.name) { onSort(Sort.valueOf(it)) }
        }
    }
}

@Composable
fun CardTile(
    item: Item,
    onChange: (finish: String, delta: Int) -> Unit,
    onOpen: () -> Unit,
    wished: Boolean? = null,
    onWish: () -> Unit = {},
    showCondition: Boolean = false,
    showGrade: Boolean = false,
) {
    val p = LocalPalette.current
    val c = item.card
    val game = c.game
    val e = item.entry
    val total = e?.total ?: 0
    Surface(color = p.panel, shape = Shape, modifier = Modifier.alpha(if (total > 0 || item.wish != null) 1f else 0.55f)) {
        Column {
            Box(Modifier.fillMaxWidth().clickable { onOpen() }.padding(6.dp)) {
                CardPicture(c.imageFront, c.shownName, Modifier.fillMaxWidth().aspectRatio(game.aspect))
                if (total > 0) {
                    Text(
                        "×$total", color = p.onAccent, fontWeight = FontWeight.Black, fontSize = 16.sp,
                        modifier = Modifier.align(Alignment.TopEnd).clip(Shape).background(p.accent).padding(horizontal = 8.dp, vertical = 1.dp),
                    )
                }
                if (wished != null) {
                    Text(
                        if (wished) "★" else "☆", color = if (wished) Color(0xFFFFD54F) else Color.White, fontSize = 22.sp,
                        modifier = Modifier.align(Alignment.TopStart).clip(CircleShape).background(Color(0x99000000)).clickable { onWish() }.padding(horizontal = 6.dp),
                    )
                }
                Row(Modifier.align(Alignment.BottomStart), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    item.wish?.let { w -> SmallBadge(LocalStrings.current.wishBadge(w.qty, w.anyPrinting, if (w.finish.isNotEmpty()) finishSymbol(game, w.finish) else ""), p.accent, p.onAccent) }
                    if (showCondition && e != null && e.condition.isNotBlank() && total > 0) SmallBadge(e.condition, Chalk, Color.Black)
                    if (showGrade && e != null && e.grade.isNotBlank() && total > 0) SmallBadge(e.grade, Color(0xFFE8C55A), Color.Black)
                    if (item.trade > 0) SmallBadge("⇄ ${item.trade}" + finishSymbol(game, item.tradeFinish).let { if (it.isEmpty()) "" else " $it" }, p.second, Color.White)
                    if ((e?.special ?: 0) > 0) SmallBadge("✦ ${e?.special}", p.second, Color.White)
                    if (c.manual) SmallBadge(LocalStrings.current.unverifiedBadge, UnverifiedColor, Color.Black)
                    if (c.lang != "en") SmallBadge(langLabel(c.lang), Chalk, Color.Black)
                    if (game == Game.CYBERPUNK && c.category != "Retail" && !c.manual) SmallBadge(c.category.uppercase(), p.second, Color.White)
                }
            }
            Column(Modifier.padding(horizontal = 10.dp)) {
                Text(c.shownName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Paper, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(c.set.uppercase(), c.number).filter { it.isNotBlank() }.joinToString(" · ") + if (c.rarity.isNotBlank()) " · ${c.rarity}" else "",
                    fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            c.finishes.sortedBy { game.finishes.indexOf(it) }.take(2).forEach { f ->
                Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(finishSymbol(game, f), color = p.second, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(30.dp).padding(start = 8.dp), maxLines = 1)
                    TextButton(onClick = { onChange(f, -1) }, enabled = (e?.count(f) ?: 0) > 0, modifier = Modifier.weight(1f)) { Text("−", fontSize = 22.sp) }
                    Text("${e?.count(f) ?: 0}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (f == game.finishes.first()) Paper else p.second)
                    TextButton(onClick = { onChange(f, +1) }, modifier = Modifier.weight(1f)) { Text("+", fontSize = 22.sp) }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
