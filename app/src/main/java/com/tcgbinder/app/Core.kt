package com.tcgbinder.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/* ---------------- The four games ---------------- */

/** Colours of one binder. All dark themes; the bar carries the game's signature colour. */
data class Palette(
    val bar: Color,
    val onBar: Color,
    val accent: Color,
    val onAccent: Color,
    val second: Color,
    val background: Color,
    val panel: Color,
    val raised: Color,
    val text: Color = Color(0xFFECE9F2),
    val muted: Color = Color(0xFF9C98A8),
)

enum class Game(
    val key: String,
    val title: String,
    val palette: Palette,
    /** Width / height of a card image. */
    val aspect: Float,
    /** Finishes a printing can have, in display order. */
    val finishes: List<String>,
    /** Filter "category" values (colour / energy type / card kind / edition). */
    val categories: List<String>,
    /** Filter "type" values. */
    val types: List<String>,
    /** Rarities from low to high (others are sorted after these). */
    val rarityOrder: List<String>,
) {
    CYBERPUNK(
        "cyberpunk", "Cyberpunk TCG",
        Palette(Color(0xFFFCEE0A), Color(0xFF0F1012), Color(0xFFFCEE0A), Color(0xFF0F1012), Color(0xFFE4003A), Color(0xFF0F1012), Color(0xFF1A1C1F), Color(0xFF26292D)),
        733f / 1024f,
        listOf("nonfoil"),
        listOf("Retail", "Beta", "Promo"),
        listOf("Legend", "Unit", "Gear", "Program"),
        listOf("Common", "Uncommon", "Rare", "Epic", "Secret", "Nova Rare", "Iconic Legend", "Iconic Other", "Iconic Secret"),
    ),
    MAGIC(
        "magic", "Magic: The Gathering",
        Palette(Color(0xFFD9B45A), Color(0xFF121118), Color(0xFFD9B45A), Color(0xFF121118), Color(0xFF8FD3FF), Color(0xFF121118), Color(0xFF1E1C26), Color(0xFF2A2833)),
        488f / 680f,
        listOf("nonfoil", "foil", "etched"),
        listOf("W", "U", "B", "R", "G", "M", "C"),
        listOf("Creature", "Instant", "Sorcery", "Artifact", "Enchantment", "Planeswalker", "Land", "Battle"),
        listOf("common", "uncommon", "rare", "mythic", "special", "bonus"),
    ),
    YUGIOH(
        "yugioh", "Yu-Gi-Oh!",
        Palette(Color(0xFF7A4A1E), Color(0xFFFFF1D6), Color(0xFFE8B04A), Color(0xFF1A120B), Color(0xFFC0392B), Color(0xFF140E09), Color(0xFF221810), Color(0xFF322418)),
        421f / 614f,
        listOf("unlimited", "1st"),
        listOf("Monster", "Spell", "Trap"),
        listOf("Normal", "Effect", "Ritual", "Fusion", "Synchro", "Xyz", "Link", "Pendulum", "Spell", "Trap"),
        listOf(
            "Common", "Short Print", "Rare", "Super Rare", "Ultra Rare", "Ultimate Rare", "Secret Rare", "Prismatic Secret Rare",
            "Collector's Rare", "Starlight Rare", "Ghost Rare", "Quarter Century Secret Rare",
        ),
    ),
    POKEMON(
        "pokemon", "Pokémon TCG",
        Palette(Color(0xFFE3350D), Color(0xFFFFFFFF), Color(0xFFFFCB05), Color(0xFF13203A), Color(0xFF3D7DCA), Color(0xFF0E1626), Color(0xFF18223A), Color(0xFF22304F)),
        600f / 825f,
        listOf("normal", "reverse", "holo", "1st"),
        listOf("Grass", "Fire", "Water", "Lightning", "Psychic", "Fighting", "Darkness", "Metal", "Dragon", "Fairy", "Colorless", "Trainer", "Energy"),
        listOf("Pokemon", "Trainer", "Energy"),
        listOf(
            "Common", "Uncommon", "Rare", "Rare Holo", "Double rare", "Ultra Rare", "Illustration rare",
            "Special illustration rare", "Hyper rare", "Secret Rare", "Promo",
        ),
    ),
    LORCANA(
        "lorcana", "Disney Lorcana",
        Palette(Color(0xFF1B2A4A), Color(0xFFF3E2B3), Color(0xFFD9A441), Color(0xFF0D1424), Color(0xFF6CA6D9), Color(0xFF0D1424), Color(0xFF16203A), Color(0xFF1F2C4D)),
        734f / 1024f,
        listOf("normal", "foil"),
        listOf("Amber", "Amethyst", "Emerald", "Ruby", "Sapphire", "Steel"),
        listOf("Character", "Action", "Song", "Item", "Location"),
        listOf("Common", "Uncommon", "Rare", "Super Rare", "Legendary", "Epic", "Enchanted", "Iconic", "Promo"),
    ),
    ONEPIECE(
        "onepiece", "One Piece Card Game",
        Palette(Color(0xFFC8102E), Color(0xFFFFFFFF), Color(0xFFF2C14E), Color(0xFF1A1208), Color(0xFF4F8BD6), Color(0xFF12100F), Color(0xFF1E1A18), Color(0xFF2A2522)),
        734f / 1024f,
        listOf("normal"),
        listOf("Red", "Green", "Blue", "Purple", "Black", "Yellow", "Multicolor"),
        listOf("Leader", "Character", "Event", "Stage", "DON!!"),
        listOf("C", "UC", "R", "SR", "L", "SEC", "SP", "TR", "P"),
    ),
    WEISS(
        "weiss", "Weiß Schwarz",
        Palette(Color(0xFF111114), Color(0xFFFFFFFF), Color(0xFFE23A4E), Color(0xFFFFFFFF), Color(0xFFB8BCC6), Color(0xFF0E0E10), Color(0xFF1B1B1F), Color(0xFF26262B)),
        734f / 1024f,
        listOf("normal"),
        listOf("Yellow", "Green", "Red", "Blue"),
        listOf("Character", "Event", "Climax"),
        listOf("TD", "C", "CC", "U", "CU", "R", "CR", "RR", "RRR", "SR", "SP", "SSP", "SEC", "OFR", "PR"),
    );

    /** Colours for the light design: same bar, light background, darker accents that stay readable on white. */
    val lightPalette: Palette
        get() = when (this) {
            CYBERPUNK -> palette.copy(
                accent = Color(0xFFD4003A), onAccent = Color.White, second = Color(0xFF3A3B40),
                background = Color(0xFFF4F3EC), panel = Color.White, raised = Color(0xFFE6E4D8), text = Color(0xFF15161A), muted = Color(0xFF5E6068),
            )
            MAGIC -> palette.copy(
                accent = Color(0xFF8A6A1F), onAccent = Color.White, second = Color(0xFF1F6FA8),
                background = Color(0xFFF6F3EC), panel = Color.White, raised = Color(0xFFE9E4D8), text = Color(0xFF1B1A22), muted = Color(0xFF66626F),
            )
            YUGIOH -> palette.copy(
                accent = Color(0xFF9A5B12), onAccent = Color.White, second = Color(0xFFC0392B),
                background = Color(0xFFF7F1E8), panel = Color.White, raised = Color(0xFFEDE2D2), text = Color(0xFF22180F), muted = Color(0xFF6E6255),
            )
            POKEMON -> palette.copy(
                accent = Color(0xFF2E63A8), onAccent = Color.White, second = Color(0xFFE3350D),
                background = Color(0xFFF2F5FA), panel = Color.White, raised = Color(0xFFE1E8F2), text = Color(0xFF13203A), muted = Color(0xFF5C6880),
            )
            LORCANA -> palette.copy(
                accent = Color(0xFF8F6418), onAccent = Color.White, second = Color(0xFF2E6CA8),
                background = Color(0xFFF4F2EC), panel = Color.White, raised = Color(0xFFE7E2D4), text = Color(0xFF16203A), muted = Color(0xFF5E6577),
            )
            ONEPIECE -> palette.copy(
                accent = Color(0xFFB0122C), onAccent = Color.White, second = Color(0xFF1E5AA8),
                background = Color(0xFFF7F3EE), panel = Color.White, raised = Color(0xFFEDE5DC), text = Color(0xFF1E1714), muted = Color(0xFF6B605A),
            )
            WEISS -> palette.copy(
                accent = Color(0xFFB11226), onAccent = Color.White, second = Color(0xFF55575E),
                background = Color(0xFFF3F3F5), panel = Color.White, raised = Color(0xFFE4E4E8), text = Color(0xFF111114), muted = Color(0xFF5F6168),
            )
        }

    fun paletteFor(light: Boolean) = if (light) lightPalette else palette

    companion object {
        fun of(key: String?) = values().firstOrNull { it.key == key }
    }
}

/** A card language a game offers, with the code printed on cards where there is one. */
data class CardLanguage(val code: String, val printed: String, val label: String)

val ALL_LANGUAGES = listOf(
    CardLanguage("en", "EN", "English"),
    CardLanguage("de", "DE", "Deutsch"),
    CardLanguage("fr", "FR", "Français"),
    CardLanguage("it", "IT", "Italiano"),
    CardLanguage("es", "SP", "Español"),
    CardLanguage("pt", "PT", "Português"),
    CardLanguage("ja", "JP", "日本語"),
    CardLanguage("ko", "KR", "한국어"),
    CardLanguage("ru", "RU", "Русский"),
    CardLanguage("zhs", "CS", "简体中文"),
    CardLanguage("zht", "CT", "繁體中文"),
)

fun langLabel(code: String) = ALL_LANGUAGES.firstOrNull { it.code == code }?.printed ?: code.uppercase()

fun norm(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()

/** Collector numbers sort as numbers ("2" before "10"). */
fun numberKey(n: String): Int = n.filter { it.isDigit() }.take(6).toIntOrNull() ?: 999_999

/* ---------------- Cards, sets, entries ---------------- */

/**
 * One printing of a card, the same shape for every game.
 * id is unique within a game and includes the language where a game has the same printing in several languages.
 */
data class TCard(
    val game: Game,
    val id: String,
    /** Same value for all printings of the same card. */
    val group: String,
    val name: String,
    val printedName: String,
    val lang: String,
    val set: String,
    val setName: String,
    val number: String,
    val rarity: String,
    val typeLine: String,
    /** Mana cost in Scryfall notation (Magic) or similar; shown as symbols. */
    val cost: String,
    val category: String,
    val types: List<String>,
    /** Pairs of (stat key, value), e.g. ("atk", "2500"). */
    val stats: List<Pair<String, String>>,
    val text: String,
    val printedText: String,
    val artist: String,
    val finishes: List<String>,
    val imageFront: String,
    val imageBack: String,
    val releasedAt: String,
    /** Set + collector number without language: what counts for set completion. */
    val slot: String,
    /** True when only a short version is known (some lists don't include all details). */
    val brief: Boolean = false,
    /** Entered by hand because the database doesn't know the card (yet): a placeholder, not verified. */
    val manual: Boolean = false,
) {
    val shownName: String get() = printedName.ifBlank { name }
    val isLegend: Boolean get() = game == Game.CYBERPUNK && types.firstOrNull() == "Legend"
    val key: String get() = "${game.key}:$id"

    fun toJson(): String = JSONObject()
        .put("g", game.key).put("id", id).put("grp", group).put("n", name).put("pn", printedName).put("l", lang)
        .put("s", set).put("sn", setName).put("no", number).put("r", rarity).put("tl", typeLine).put("c", cost)
        .put("cat", category).put("ty", JSONArray(types))
        .put("st", JSONArray(stats.map { JSONArray().put(it.first).put(it.second) }))
        .put("tx", text).put("ptx", printedText).put("a", artist).put("f", JSONArray(finishes))
        .put("if", imageFront).put("ib", imageBack).put("d", releasedAt).put("sl", slot).put("b", brief).put("m", manual)
        .toString()

    companion object {
        private fun list(o: JSONObject, k: String): List<String> {
            val a = o.optJSONArray(k) ?: return emptyList()
            return (0 until a.length()).map { a.optString(it) }
        }

        fun fromJson(json: String): TCard? = runCatching {
            val o = JSONObject(json)
            val st = o.optJSONArray("st")
            TCard(
                game = Game.of(o.getString("g")) ?: return null,
                id = o.getString("id"), group = o.optString("grp"), name = o.optString("n"), printedName = o.optString("pn"),
                lang = o.optString("l", "en"), set = o.optString("s"), setName = o.optString("sn"), number = o.optString("no"),
                rarity = o.optString("r"), typeLine = o.optString("tl"), cost = o.optString("c"), category = o.optString("cat"),
                types = list(o, "ty"),
                stats = if (st == null) emptyList() else (0 until st.length()).mapNotNull { i ->
                    st.optJSONArray(i)?.let { it.optString(0) to it.optString(1) }
                },
                text = o.optString("tx"), printedText = o.optString("ptx"), artist = o.optString("a"),
                finishes = list(o, "f").ifEmpty { listOf(Game.of(o.getString("g"))!!.finishes.first()) },
                imageFront = o.optString("if"), imageBack = o.optString("ib"), releasedAt = o.optString("d"),
                slot = o.optString("sl"), brief = o.optBoolean("b", false), manual = o.optBoolean("m", false),
            )
        }.getOrNull()
    }
}

data class TSet(val code: String, val name: String, val releasedAt: String, val cardCount: Int) {
    fun toJson(): JSONObject = JSONObject().put("c", code).put("n", name).put("r", releasedAt).put("k", cardCount)

    companion object {
        fun fromJson(o: JSONObject) = TSet(o.getString("c"), o.optString("n"), o.optString("r"), o.optInt("k"))
    }
}

/** Your copies of one printing, by finish. */
data class Entry(
    val game: Game,
    val id: String,
    val counts: Map<String, Int>,
    val addedAt: Long,
    /** Where the copies are kept, e.g. "Folder 2, page 14" (optional feature). */
    val location: String = "",
    /** Condition code (MT, NM, EX, GD, LP, PL, PO), empty if not set (optional feature). */
    val condition: String = "",
    /** Free note, e.g. "signed" (optional feature). */
    val note: String = "",
    /** Grading, e.g. "PSA 10" (optional feature). */
    val grade: String = "",
) {
    val total: Int get() = counts.values.sum()
    val key: String get() = "${game.key}:$id"
    fun count(f: String) = counts[f] ?: 0
    fun with(f: String, v: Int) = copy(counts = counts + (f to v.coerceIn(0, 999)))

    /** Copies in anything but the game's first (plain) finish. */
    val special: Int get() = counts.filterKeys { it != game.finishes.first() }.values.sum()
}

/**
 * A card on the wishlist. [id] is the printing shown; with [anyPrinting] every printing of the card ([group]) counts.
 * [finish] is empty when any finish will do. [qty] is how many you're still looking for.
 */
data class Wish(
    val game: Game,
    val id: String,
    val group: String,
    val anyPrinting: Boolean,
    val finish: String,
    val qty: Int,
    val addedAt: Long,
) {
    val key: String get() = game.key + ":" + if (anyPrinting) "g:$group" else "p:$id"
    val cardKey: String get() = "${game.key}:$id"

    fun matches(card: TCard, f: String): Boolean =
        card.game == game && (if (anyPrinting) card.group == group else card.id == id) && (finish.isEmpty() || finish == f)

    fun toJson(): JSONObject = JSONObject().put("g", game.key).put("id", id).put("grp", group).put("any", anyPrinting)
        .put("f", finish).put("q", qty).put("t", addedAt)

    companion object {
        fun fromJson(o: JSONObject): Wish? {
            val g = Game.of(o.optString("g")) ?: return null
            return Wish(g, o.optString("id"), o.optString("grp"), o.optBoolean("any"), o.optString("f"), o.optInt("q", 1), o.optLong("t"))
        }
    }
}

/** A line of a deck: [qty] copies of a card ([group]); [id] is the printing shown, or the one required when [pinned]. */
data class DeckLine(val section: String, val id: String, val group: String, val qty: Int, val pinned: Boolean = false) {
    fun toJson(): JSONObject = JSONObject().put("s", section).put("id", id).put("g", group).put("q", qty).put("p", pinned)

    companion object {
        fun fromJson(o: JSONObject) = DeckLine(o.optString("s", "main"), o.optString("id"), o.optString("g"), o.optInt("q", 1), o.optBoolean("p"))
    }
}

data class Deck(val id: String, val game: Game, val name: String, val lines: List<DeckLine>, val createdAt: Long) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("g", game.key).put("n", name).put("t", createdAt)
        .put("l", JSONArray().apply { lines.forEach { put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject): Deck? {
            val g = Game.of(o.optString("g")) ?: return null
            val a = o.optJSONArray("l") ?: JSONArray()
            return Deck(o.optString("id"), g, o.optString("n"), (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let { j -> DeckLine.fromJson(j) } }, o.optLong("t"))
        }
    }
}

/** One change of your collection, for the history. */
data class HistoryRow(val rowId: Long, val time: Long, val game: Game, val id: String, val finish: String, val delta: Int)

/** A card pulled from a booster. */
data class PackCard(val id: String, val finish: String)

/** An opened booster: what came out of it. */
data class Pack(val id: String, val game: Game, val product: String, val openedAt: Long, val cards: List<PackCard>) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("g", game.key).put("p", product).put("t", openedAt)
        .put("c", JSONArray().apply { cards.forEach { put(JSONObject().put("id", it.id).put("f", it.finish)) } })

    companion object {
        fun fromJson(o: JSONObject): Pack? {
            val g = Game.of(o.optString("g")) ?: return null
            val a = o.optJSONArray("c") ?: JSONArray()
            val cards = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { PackCard(it.optString("id"), it.optString("f")) }
            return Pack(o.optString("id"), g, o.optString("p"), o.optLong("t"), cards)
        }
    }
}

/** Grading companies offered in the grading field. */
val GRADERS = listOf("PSA", "BGS", "CGC", "SGC", "TAG")

/** Card conditions from best to worst (Cardmarket scale). */
val CONDITIONS = listOf("MT", "NM", "EX", "GD", "LP", "PL", "PO")

data class OcrLine(val text: String, val top: Int, val left: Int, val height: Int, val width: Int = 0)

/** What a scan found: the card (if any), whether it's the exact printing, and other likely cards. */
data class ScanResult(
    val card: TCard?,
    val exact: Boolean,
    val candidates: List<TCard> = emptyList(),
    /** The card (not necessarily the printing) was recognised with high confidence. */
    val sure: Boolean = exact,
)

/** A line of an imported list. */
data class ImportLine(
    val qty: Int,
    val name: String,
    val set: String,
    val number: String,
    val finish: String,
    val lang: String,
    /** Anything else the game's own format carries (e.g. the product name of a Cyberpunk printing). */
    val extra: String = "",
    /** The app's own printing id, when the line comes from a TCG Binder CSV export. */
    val id: String = "",
)

/* ---------------- Network ---------------- */

class NotFound : Exception()

/** HTTP with a minimum gap between requests per host, so every database stays within its rate limit. */
object Http {
    private val gates = ConcurrentHashMap<String, Mutex>()
    private val last = ConcurrentHashMap<String, Long>()
    const val AGENT = "TCGBinder/1.0 (Android collection app)"

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    suspend fun get(url: String, gapMs: Long, body: String? = null): String = withContext(Dispatchers.IO) {
        val host = URL(url).host
        gates.getOrPut(host) { Mutex() }.withLock {
            val wait = gapMs - (System.currentTimeMillis() - (last[host] ?: 0L))
            if (wait > 0) delay(wait)
            last[host] = System.currentTimeMillis()
        }
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("User-Agent", AGENT)
        conn.setRequestProperty("Accept", "application/json")
        try {
            if (body != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            if (code == 404) throw NotFound()
            if (code == 400 && url.contains("ygoprodeck")) throw NotFound() // YGOPRODeck answers 400 for "no card found"
            if (code !in 200..299) error("HTTP $code")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun json(url: String, gapMs: Long, body: String? = null): JSONObject = JSONObject(get(url, gapMs, body))
    suspend fun array(url: String, gapMs: Long): JSONArray = JSONArray(get(url, gapMs))
}

/* ---------------- Images ---------------- */

/** Card images: downloaded once, then kept on the phone. Always shown whole. */
object CardImages {
    private val memory = object : android.util.LruCache<String, Bitmap>(28 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val gate = Semaphore(4)
    private val locks = ConcurrentHashMap<String, Mutex>()

    private fun key(url: String): String =
        MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }

    fun cached(url: String): Bitmap? = if (url.isBlank()) null else memory.get(url)

    suspend fun load(ctx: Context, url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        memory.get(url)?.let { return@withContext it }
        if (url.startsWith("file://")) {
            // A photo kept on the phone (placeholder cards): no download.
            val local = File(url.removePrefix("file://"))
            val bmp = if (local.exists()) decode(local) else null
            if (bmp != null) memory.put(url, bmp)
            return@withContext bmp
        }
        val dir = File(ctx.filesDir, "images").apply { mkdirs() }
        val file = File(dir, key(url) + ".img")
        locks.getOrPut(url) { Mutex() }.withLock {
            if (!file.exists()) gate.withPermit { runCatching { download(url, file) } }
        }
        if (!file.exists()) return@withContext null
        val bmp = decode(file)
        if (bmp == null) file.delete() else memory.put(url, bmp)
        bmp
    }

    private fun download(url: String, file: File) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 20_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", Http.AGENT)
        try {
            if (conn.responseCode !in 200..299) return
            val tmp = File(file.parentFile, file.name + ".part")
            conn.inputStream.use { input -> FileOutputStream(tmp).use { input.copyTo(it) } }
            if (tmp.length() > 1000) tmp.renameTo(file) else tmp.delete()
        } finally {
            conn.disconnect()
        }
    }

    private fun decode(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 360) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        })
    }
}

/** Photos taken with the camera. */
object Photos {
    /** Decodes a photo at most [maxSide] px on its long side, upright. */
    fun load(ctx: Context, uri: Uri, maxSide: Int): Bitmap? {
        val resolver = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val bmp = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val rotation = try {
            resolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (e: Exception) {
            0f
        }
        val upright = if (rotation == 0f) bmp else
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation) }, true)
        val scale = maxSide.toFloat() / maxOf(upright.width, upright.height)
        return if (scale < 1f) Bitmap.createScaledBitmap(
            upright, (upright.width * scale).toInt().coerceAtLeast(1), (upright.height * scale).toInt().coerceAtLeast(1), true
        ) else upright
    }

    /** Reads the text in a photo on the phone (Google ML Kit, works offline). */
    suspend fun read(ctx: Context, uri: Uri): List<OcrLine> {
        val bmp = load(ctx, uri, 2000) ?: return emptyList()
        return readBitmap(bmp)
    }

    /** Reads the text in a picture (Google ML Kit, works offline). */
    suspend fun readBitmap(bmp: Bitmap): List<OcrLine> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val text = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
            return text.textBlocks.flatMap { b ->
                b.lines.map { l ->
                    val box = l.boundingBox
                    OcrLine(l.text.trim(), box?.top ?: 0, box?.left ?: 0, box?.height() ?: 0, box?.width() ?: 0)
                }
            }.filter { it.text.isNotBlank() }
        } finally {
            recognizer.close()
        }
    }

    /** The top lines of the card, which usually hold its name. */
    fun nameCandidates(lines: List<OcrLine>, max: Int = 3): List<String> =
        lines.sortedBy { it.top }
            .map { it.text.replace(Regex("""[{}()•·*|]"""), " ").replace(Regex("\\s+"), " ").trim() }
            .filter { t -> t.count { it.isLetter() } >= 3 }
            .take(max)
}

/* ---------------- What every game module provides ---------------- */

interface Provider {
    val game: Game

    /** Card languages this game's database offers. */
    val languages: List<CardLanguage>

    /** Default card languages (switchable in the settings). */
    val defaultLanguages: Set<String> get() = setOf("en")

    /** Name suggestions while typing. */
    suspend fun autocomplete(query: String, langs: Set<String>): List<String>

    /** The usual printing of a card with this name (the name as offered by [autocomplete]). */
    suspend fun byName(name: String, langs: Set<String>): TCard?

    /** All printings of this card in the given languages. */
    suspend fun printings(card: TCard, langs: Set<String>): List<TCard>

    suspend fun sets(): List<TSet>

    /** The cards of a set (one language), in set order. May be short versions ([TCard.brief]). */
    suspend fun setCards(code: String): List<TCard>

    /** Full details for a short version; returns the card unchanged when it's already complete. */
    suspend fun details(card: TCard): TCard = card

    suspend fun scan(lines: List<OcrLine>, langs: Set<String>): ScanResult

    /** Fresh data for cards you own (names, texts, images). */
    suspend fun refresh(cards: List<TCard>): List<TCard>

    /** Finds the cards of imported lines. Returns one result per line (null = not found). */
    suspend fun resolve(lines: List<ImportLine>, langs: Set<String>, onProgress: (Int) -> Unit): List<TCard?>

    fun exportLine(card: TCard, finish: String, qty: Int): String = ListFormat.line(card, finish, qty)
    fun parse(text: String): Pair<List<ImportLine>, Int> = ListFormat.parse(text, game)
}

/**
 * The card language to offer first: a language the person switched on besides English (they collect those cards),
 * otherwise English.
 */
fun preferredLang(langs: Set<String>): String = langs.firstOrNull { it != "en" } ?: "en"

/** Languages to try, the preferred one first and English last as a fallback for finding a card at all. */
fun langOrder(langs: Set<String>, first: String? = null): List<String> =
    (listOfNotNull(first) + listOf(preferredLang(langs)) + langs + "en").distinct()

/* ---------------- Shared text format ---------------- */

/**
 * The usual collection text format (Moxfield, Archidekt, Arena style), one line per printing and finish:
 *   2 Lightning Bolt (M10) 146
 *   1 Lightning Bolt (M10) 146 *F*
 *   1 Dark Magician (LOB) EN005 *1st* [DE]
 */
object ListFormat {
    private val line = Regex(
        """^\s*(\d+)\s*x?\s+(.+?)(?:\s+\(([^()]{1,12})\)(?:\s+([A-Za-z0-9★†\-]+))?)?(?:\s+\*([A-Za-z0-9 ]{1,12})\*)?(?:\s+\[([A-Za-z]{2,3})\])?\s*$""",
        RegexOption.IGNORE_CASE
    )

    fun finishTag(game: Game, f: String): String = when {
        f == game.finishes.first() -> ""
        f == "foil" -> "F"
        f == "etched" -> "E"
        f == "reverse" -> "R"
        f == "holo" -> "H"
        f == "1st" -> "1st"
        else -> f
    }

    fun finishFromTag(game: Game, tag: String): String {
        val t = tag.trim().lowercase()
        if (t.isEmpty()) return game.finishes.first()
        val f = when (t) {
            "f", "foil" -> "foil"
            "e", "etched" -> "etched"
            "r", "reverse", "reverse holo" -> "reverse"
            "h", "holo" -> "holo"
            "1st", "1", "first", "1st edition" -> "1st"
            else -> t
        }
        return if (f in game.finishes) f else game.finishes.first()
    }

    fun line(card: TCard, finish: String, qty: Int): String {
        val tag = finishTag(card.game, finish)
        return "$qty ${card.name} (${card.set.uppercase()}) ${card.number}" +
            (if (tag.isNotEmpty()) " *$tag*" else "") +
            (if (card.lang != "en") " [${langLabel(card.lang)}]" else "")
    }

    fun parse(text: String, game: Game): Pair<List<ImportLine>, Int> {
        val rows = ArrayList<ImportLine>()
        var skipped = 0
        for (raw in text.lines()) {
            val l = raw.trim()
            if (l.isEmpty() || l.startsWith("//") || l.startsWith("#")) continue
            val m = line.matchEntire(l)
            val qty = m?.groupValues?.get(1)?.toIntOrNull() ?: 0
            if (m == null || qty <= 0) {
                skipped++; continue
            }
            val printed = m.groupValues[6].uppercase()
            val lang = ALL_LANGUAGES.firstOrNull { it.printed == printed || it.code.equals(printed, ignoreCase = true) }?.code ?: "en"
            rows += ImportLine(
                qty.coerceAtMost(999), m.groupValues[2].trim(), m.groupValues[3].trim().lowercase(), m.groupValues[4].trim(),
                finishFromTag(game, m.groupValues[5]), lang,
            )
        }
        return rows to skipped
    }

    /** Splits CSV text into rows of cells. Handles quotes, doubled quotes and line breaks inside quotes. */
    fun csvRows(text: String, separator: Char): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        val t = text.removePrefix("\uFEFF")
        while (i < t.length) {
            val ch = t[i]
            if (quoted) {
                if (ch == '"' && i + 1 < t.length && t[i + 1] == '"') {
                    cell.append('"'); i++
                } else if (ch == '"') {
                    quoted = false
                } else {
                    cell.append(ch)
                }
            } else if (ch == '"') {
                quoted = true
            } else if (ch == separator) {
                row += cell.toString().trim(); cell.clear()
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < t.length && t[i + 1] == '\n') i++
                row += cell.toString().trim(); cell.clear()
                if (row.any { it.isNotEmpty() }) rows += row
                row = ArrayList()
            } else {
                cell.append(ch)
            }
            i++
        }
        row += cell.toString().trim()
        if (row.any { it.isNotEmpty() }) rows += row
        return rows
    }

    /** Header names this app writes (in all app languages) plus common names from other collection apps. */
    private val csvColumns: Map<String, Set<String>> = run {
        val keys = listOf("qty", "finish", "name", "printed", "set", "setname", "number", "lang", "rarity", "type", "artist", "id", "location", "condition")
        val m = keys.associateWith { HashSet<String>() }
        listOf(EnglishStrings, GermanStrings, FrenchStrings).forEach { st -> st.csvHeader.forEachIndexed { i, h -> m.getValue(keys[i]) += norm(h) } }
        m.getValue("qty") += listOf("count", "qty", "amount", "menge", "quantity", "anzahl")
        m.getValue("finish") += listOf("foil", "printing", "variant", "variante")
        m.getValue("name") += listOf("card name", "card", "karte", "kartenname")
        m.getValue("set") += listOf("set code", "setcode", "set id", "edition code", "expansion code")
        m.getValue("setname") += listOf("edition", "expansion", "set title")
        m.getValue("number") += listOf("collector number", "card number", "collector #", "no", "nr", "#", "localid")
        m.getValue("lang") += listOf("lang", "language code")
        m.mapValues { (_, v) -> v.map { norm(it) }.filter { it.isNotEmpty() }.toSet() }
    }

    /** Reads a CSV file (for example a TCG Binder CSV export) into import lines. Returns null when no name column is found. */
    fun parseCsv(text: String, game: Game): Pair<List<ImportLine>, Int>? {
        val first = text.removePrefix("\uFEFF").lineSequence().firstOrNull { it.isNotBlank() } ?: return null
        val separator = listOf(';', ',', '\t').maxByOrNull { sep -> first.count { it == sep } } ?: ','
        val rows = csvRows(text, separator)
        if (rows.isEmpty()) return null
        val header = rows.first().map { norm(it) }
        fun col(key: String): Int = header.indexOfFirst { it in csvColumns.getValue(key) }
        val iName = col("name")
        if (iName < 0) return null
        val iQty = col("qty")
        val iFinish = col("finish")
        val iSet = col("set")
        val iSetName = col("setname").takeIf { it != iFinish }
        val iNumber = col("number")
        val iLang = col("lang")
        val iId = col("id")
        var skipped = 0
        val out = ArrayList<ImportLine>()
        for (r in rows.drop(1)) {
            fun at(i: Int?): String = if (i == null || i < 0) "" else r.getOrElse(i) { "" }
            val name = at(iName)
            val qty = if (iQty < 0) 1 else at(iQty).filter { it.isDigit() }.toIntOrNull() ?: 0
            if (name.isBlank() || qty <= 0) {
                skipped++
                continue
            }
            val finish = csvFinish(game, at(iFinish))
            val langCell = at(iLang)
            val lang = ALL_LANGUAGES.firstOrNull {
                it.printed.equals(langCell, true) || it.code.equals(langCell, true) || it.label.equals(langCell, true)
            }?.code ?: "en"
            val number = at(iNumber).removePrefix("#")
            val line = if (game == Game.CYBERPUNK) {
                // Cyberpunk printings are found by product (set name) and number, like in the text format.
                ImportLine(qty.coerceAtMost(999), name.replace(" – ", " — ").replace(" - ", " — "), "", number.removePrefix("β"), finish, lang, at(iSetName), at(iId))
            } else if (game == Game.YUGIOH && Regex("^[A-Za-z0-9]{2,5}-[A-Za-z]{0,2}\\d{3}$").matches(number.ifBlank { at(iSet) })) {
                // Full set code like LOB-EN005 in one cell.
                val code = number.ifBlank { at(iSet) }
                ImportLine(qty.coerceAtMost(999), name, code.substringBefore('-').lowercase(), code.substringAfter('-').uppercase(), finish, lang, "", at(iId))
            } else {
                ImportLine(qty.coerceAtMost(999), name, at(iSet).lowercase(), number, finish, lang, "", at(iId))
            }
            out += line
        }
        return out to skipped
    }

    /** A finish cell back to the app's finish key: the key itself, its name in any app language, or yes/no for foil. */
    private fun csvFinish(game: Game, cell: String): String {
        val c = norm(cell)
        if (c.isEmpty()) return game.finishes.first()
        game.finishes.firstOrNull { f ->
            norm(f) == c || AppLanguage.values().any { norm(Terms.finish(it, f)) == c }
        }?.let { return it }
        val yes = c in setOf("yes", "true", "ja", "oui", "1", "x")
        return when {
            game == Game.MAGIC && yes -> "foil"
            game == Game.MAGIC && c.contains("etch") -> "etched"
            game == Game.MAGIC && c.contains("foil") -> "foil"
            game == Game.POKEMON && c.contains("reverse") -> "reverse"
            game == Game.POKEMON && c.contains("holo") -> "holo"
            c.contains("1st") || c.contains("first") || c.contains("1.") || c.contains("1re") -> game.finishes.firstOrNull { it == "1st" } ?: game.finishes.first()
            else -> game.finishes.first()
        }
    }

    /** CSV table (UTF-8 with BOM so Excel shows special characters correctly). */
    fun csv(rows: List<Pair<Entry, TCard>>, separator: Char, header: List<String>, finishLabel: (String) -> String): String {
        fun cell(v: String): String =
            if (v.any { it == separator || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
        val body = rows.sortedWith(compareBy({ it.second.name.lowercase() }, { it.second.set }, { numberKey(it.second.number) }))
            .flatMap { (e, c) ->
                e.counts.filterValues { it > 0 }.map { (f, q) ->
                    listOf(
                        q.toString(), finishLabel(f), c.name, c.printedName, c.set.uppercase(), c.setName, c.number,
                        langLabel(c.lang), c.rarity, c.typeLine, c.artist, c.id, e.location, e.condition,
                    )
                }
            }
        return "﻿" + (listOf(header) + body).joinToString("\r\n") { r -> r.joinToString(separator.toString()) { cell(it) } } + "\r\n"
    }
}

/** Name of the database a game's cards come from, for messages. */
fun dataSource(game: Game): String = when (game) {
    Game.CYBERPUNK -> "Netdeck.gg"
    Game.MAGIC -> "Scryfall"
    Game.YUGIOH -> "YGOPRODeck"
    Game.POKEMON -> "TCGdex"
    Game.LORCANA -> "Lorcast"
    Game.ONEPIECE -> "OPTCG API"
    Game.WEISS -> "WeissSchwarz-ENG-DB"
}

/* ---------------- Database on the phone ---------------- */

class Db(ctx: Context, name: String = "tcgbinder.db") : SQLiteOpenHelper(ctx, name, null, 5) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE history (rowid INTEGER PRIMARY KEY AUTOINCREMENT, t INTEGER NOT NULL, game TEXT NOT NULL, id TEXT NOT NULL, finish TEXT NOT NULL, delta INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE packs (k TEXT PRIMARY KEY, game TEXT NOT NULL, json TEXT NOT NULL)")
        db.execSQL("CREATE TABLE wishes (k TEXT PRIMARY KEY, game TEXT NOT NULL, json TEXT NOT NULL)")
        db.execSQL("CREATE TABLE decks (k TEXT PRIMARY KEY, game TEXT NOT NULL, json TEXT NOT NULL)")
        db.execSQL("CREATE TABLE cards (k TEXT PRIMARY KEY, game TEXT NOT NULL, json TEXT NOT NULL, updated INTEGER NOT NULL, manual INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE entries (k TEXT PRIMARY KEY, game TEXT NOT NULL, id TEXT NOT NULL, counts TEXT NOT NULL, added_at INTEGER NOT NULL, loc TEXT NOT NULL DEFAULT '', cond TEXT NOT NULL DEFAULT '', note TEXT NOT NULL DEFAULT '', grade TEXT NOT NULL DEFAULT '')")
        db.execSQL("CREATE TABLE setlists (k TEXT PRIMARY KEY, ids TEXT NOT NULL, updated INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("CREATE TABLE IF NOT EXISTS wishes (k TEXT PRIMARY KEY, game TEXT NOT NULL, json TEXT NOT NULL)")
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE entries ADD COLUMN loc TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE entries ADD COLUMN cond TEXT NOT NULL DEFAULT ''")
            db.execSQL("CREATE TABLE IF NOT EXISTS decks (k TEXT PRIMARY KEY, game TEXT NOT NULL, json TEXT NOT NULL)")
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE entries ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE entries ADD COLUMN grade TEXT NOT NULL DEFAULT ''")
            db.execSQL("CREATE TABLE IF NOT EXISTS history (rowid INTEGER PRIMARY KEY AUTOINCREMENT, t INTEGER NOT NULL, game TEXT NOT NULL, id TEXT NOT NULL, finish TEXT NOT NULL, delta INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS packs (k TEXT PRIMARY KEY, game TEXT NOT NULL, json TEXT NOT NULL)")
        }
        // Placeholder flag: lets the background check look only at cards entered by hand.
        if (oldVersion < 5) db.execSQL("ALTER TABLE cards ADD COLUMN manual INTEGER NOT NULL DEFAULT 0")
    }

    fun history(limit: Int): List<HistoryRow> {
        val out = ArrayList<HistoryRow>()
        readableDatabase.rawQuery("SELECT rowid, t, game, id, finish, delta FROM history ORDER BY rowid DESC LIMIT $limit", null).use { c ->
            while (c.moveToNext()) {
                val g = Game.of(c.getString(2)) ?: continue
                out += HistoryRow(c.getLong(0), c.getLong(1), g, c.getString(3), c.getString(4), c.getInt(5))
            }
        }
        return out
    }

    fun addHistory(t: Long, game: Game, id: String, finish: String, delta: Int): Long {
        val v = ContentValues().apply { put("t", t); put("game", game.key); put("id", id); put("finish", finish); put("delta", delta) }
        val row = writableDatabase.insert("history", null, v)
        // Keep the history small: the newest 3000 changes.
        writableDatabase.execSQL("DELETE FROM history WHERE rowid <= (SELECT rowid FROM history ORDER BY rowid DESC LIMIT 1 OFFSET 3000)")
        return row
    }

    fun deleteHistory(rowId: Long) {
        writableDatabase.delete("history", "rowid = ?", arrayOf(rowId.toString()))
    }

    fun packs(): List<Pack> {
        val out = ArrayList<Pack>()
        readableDatabase.rawQuery("SELECT json FROM packs", null).use { c ->
            while (c.moveToNext()) runCatching { Pack.fromJson(JSONObject(c.getString(0))) }.getOrNull()?.let { out += it }
        }
        return out
    }

    fun savePack(p: Pack) {
        val v = ContentValues().apply { put("k", p.id); put("game", p.game.key); put("json", p.toJson().toString()) }
        writableDatabase.insertWithOnConflict("packs", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deletePack(id: String) {
        writableDatabase.delete("packs", "k = ?", arrayOf(id))
    }

    fun decks(): List<Deck> {
        val out = ArrayList<Deck>()
        readableDatabase.rawQuery("SELECT json FROM decks", null).use { c ->
            while (c.moveToNext()) runCatching { Deck.fromJson(JSONObject(c.getString(0))) }.getOrNull()?.let { out += it }
        }
        return out
    }

    fun saveDeck(d: Deck) {
        val v = ContentValues().apply { put("k", d.id); put("game", d.game.key); put("json", d.toJson().toString()) }
        writableDatabase.insertWithOnConflict("decks", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteDeck(id: String) {
        writableDatabase.delete("decks", "k = ?", arrayOf(id))
    }

    fun wishes(): List<Wish> {
        val out = ArrayList<Wish>()
        readableDatabase.rawQuery("SELECT json FROM wishes", null).use { c ->
            while (c.moveToNext()) runCatching { Wish.fromJson(JSONObject(c.getString(0))) }.getOrNull()?.let { out += it }
        }
        return out
    }

    fun saveWish(w: Wish) {
        val v = ContentValues().apply { put("k", w.key); put("game", w.game.key); put("json", w.toJson().toString()) }
        writableDatabase.insertWithOnConflict("wishes", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteWish(key: String) {
        writableDatabase.delete("wishes", "k = ?", arrayOf(key))
    }

    fun clearAll() {
        writableDatabase.delete("entries", null, null)
        writableDatabase.delete("wishes", null, null)
        writableDatabase.delete("decks", null, null)
        writableDatabase.delete("packs", null, null)
        writableDatabase.delete("history", null, null)
    }

    fun entries(): List<Entry> {
        val out = ArrayList<Entry>()
        readableDatabase.rawQuery("SELECT game, id, counts, added_at, loc, cond, note, grade FROM entries", null).use { c ->
            while (c.moveToNext()) {
                val g = Game.of(c.getString(0)) ?: continue
                val o = runCatching { JSONObject(c.getString(2)) }.getOrNull() ?: JSONObject()
                val counts = o.keys().asSequence().associateWith { o.optInt(it) }
                out += Entry(g, c.getString(1), counts, c.getLong(3), c.getString(4) ?: "", c.getString(5) ?: "", c.getString(6) ?: "", c.getString(7) ?: "")
            }
        }
        return out
    }

    fun saveEntry(e: Entry) {
        val counts = JSONObject().apply { e.counts.filterValues { it > 0 }.forEach { (k, v) -> put(k, v) } }
        val v = ContentValues().apply {
            put("k", e.key); put("game", e.game.key); put("id", e.id); put("counts", counts.toString()); put("added_at", e.addedAt)
            put("loc", e.location); put("cond", e.condition); put("note", e.note); put("grade", e.grade)
        }
        writableDatabase.insertWithOnConflict("entries", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteEntry(key: String) {
        writableDatabase.delete("entries", "k = ?", arrayOf(key))
    }

    fun clearEntries(game: Game) {
        writableDatabase.delete("entries", "game = ?", arrayOf(game.key))
    }

    fun cards(keys: Collection<String>): List<TCard> {
        val out = ArrayList<TCard>()
        for (chunk in keys.chunked(400)) {
            val marks = chunk.joinToString(",") { "?" }
            readableDatabase.rawQuery("SELECT json FROM cards WHERE k IN ($marks)", chunk.toTypedArray()).use { c ->
                while (c.moveToNext()) TCard.fromJson(c.getString(0))?.let { out += it }
            }
        }
        return out
    }

    fun saveCards(cards: Collection<TCard>) {
        if (cards.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            val now = System.currentTimeMillis()
            for (card in cards) {
                val v = ContentValues().apply { put("k", card.key); put("game", card.game.key); put("json", card.toJson()); put("updated", now); put("manual", if (card.manual) 1 else 0) }
                db.insertWithOnConflict("cards", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Placeholder cards (entered by hand) of a game. */
    fun manualCards(game: Game): List<TCard> {
        val out = ArrayList<TCard>()
        readableDatabase.rawQuery("SELECT json FROM cards WHERE manual = 1 AND game = ?", arrayOf(game.key)).use { c ->
            while (c.moveToNext()) TCard.fromJson(c.getString(0))?.let { out += it }
        }
        return out
    }

    fun deleteCard(key: String) {
        writableDatabase.delete("cards", "k = ?", arrayOf(key))
    }

    /** Points the history of a placeholder at the real card. */
    fun renameInHistory(game: Game, from: String, to: String) {
        writableDatabase.execSQL("UPDATE history SET id = ? WHERE game = ? AND id = ?", arrayOf(to, game.key, from))
    }

    fun setList(key: String): Pair<List<String>, Long>? =
        readableDatabase.rawQuery("SELECT ids, updated FROM setlists WHERE k = ?", arrayOf(key)).use { c ->
            if (c.moveToFirst()) c.getString(0).split("\n").filter { it.isNotBlank() } to c.getLong(1) else null
        }

    fun saveSetList(key: String, ids: List<String>) {
        val v = ContentValues().apply { put("k", key); put("ids", ids.joinToString("\n")); put("updated", System.currentTimeMillis()) }
        writableDatabase.insertWithOnConflict("setlists", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }
}

/* ---------------- Settings ---------------- */

enum class AppLanguage(val code: String, val label: String) {
    EN("en", "English"), DE("de", "Deutsch"), FR("fr", "Français");

    companion object {
        fun of(code: String?) = values().firstOrNull { it.code == code } ?: EN
    }
}

class Settings(ctx: Context, val profileId: String = MAIN_PROFILE) {
    private val prefs = ctx.getSharedPreferences(settingsName(profileId), Context.MODE_PRIVATE)

    var language by mutableStateOf(AppLanguage.of(prefs.getString("language", "en")))
        private set

    /** Binders switched on. Empty until the first-start choice has been made. */
    var games by mutableStateOf(
        (prefs.getString("games", "") ?: "").split(",").mapNotNull { Game.of(it) }.toList()
    )
        private set

    var current by mutableStateOf(Game.of(prefs.getString("current", null)))
        private set

    var setupDone by mutableStateOf(prefs.getBoolean("setupDone", false))
        private set

    /** Card languages per game. */
    var cardLanguages by mutableStateOf(
        Game.values().associateWith { g ->
            (prefs.getString("langs_" + g.key, null) ?: "").split(",").filter { it.isNotBlank() }.toSet()
        }
    )
        private set

    fun languagesFor(game: Game, defaults: Set<String>): Set<String> = cardLanguages[game].orEmpty().ifEmpty { defaults }

    /** Trade list per game: copies kept per printing and finish; everything above is offered. 0 = trade list off. */
    var tradeKeep by mutableStateOf(Game.values().associateWith { g -> prefs.getInt("trade_" + g.key, 0) })
        private set

    fun updateTradeKeep(game: Game, keep: Int) {
        val v = keep.coerceIn(0, 20)
        tradeKeep = tradeKeep + (game to v)
        prefs.edit().putInt("trade_" + game.key, v).apply()
    }

    /** Cyberpunk: copies of each Legend kept before it's offered for trade. 0 = same as the other cards. */
    var legendKeep by mutableStateOf(prefs.getInt("trade_legend", 0))
        private set

    fun updateLegendKeep(keep: Int) {
        legendKeep = keep.coerceIn(0, 20)
        prefs.edit().putInt("trade_legend", legendKeep).apply()
    }

    /** Optional features per game: "loc" storage locations, "cond" condition, "binder" binder view, "decks" decks, "reserve" cards in decks reserved. */
    var extras by mutableStateOf(Game.values().associateWith { g -> prefs.getStringSet("extras_" + g.key, emptySet()).orEmpty().toSet() })
        private set

    fun has(game: Game, extra: String): Boolean = extra in extras[game].orEmpty()

    fun toggleExtra(game: Game, extra: String) {
        val now = extras[game].orEmpty()
        val next = if (extra in now) now - extra else now + extra
        extras = extras + (game to next)
        prefs.edit().putStringSet("extras_" + game.key, next).apply()
    }

    /** Time of the last run of a repeating job (0 = never). */
    fun lastRun(job: String): Long = prefs.getLong("run_$job", 0L)

    fun markRun(job: String) {
        prefs.edit().putLong("run_$job", System.currentTimeMillis()).apply()
    }

    /** One-time jobs after an update (e.g. reloading card texts once). */
    fun done(job: String): Boolean = prefs.getBoolean("job_$job", false)

    fun markDone(job: String) {
        prefs.edit().putBoolean("job_$job", true).apply()
    }

    /** Experimental: serial scan with the camera inside the app (live recognition). */
    var liveScan by mutableStateOf(prefs.getBoolean("live_scan", false))
        private set

    fun updateLiveScan(on: Boolean) {
        liveScan = on
        prefs.edit().putBoolean("live_scan", on).apply()
    }

    /** Experimental: scan a whole 9-pocket binder page from one photo. */
    var pageScan by mutableStateOf(prefs.getBoolean("page_scan", false))
        private set

    fun updatePageScan(on: Boolean) {
        pageScan = on
        prefs.edit().putBoolean("page_scan", on).apply()
    }

    /** Daily background check for new sets (notification). */
    var setAlerts by mutableStateOf(prefs.getBoolean("set_alerts", false))
        private set

    fun updateSetAlerts(on: Boolean) {
        setAlerts = on
        prefs.edit().putBoolean("set_alerts", on).apply()
    }

    /** Achievements already shown as unlocked (so each is announced once). */
    var seenAchievements: Set<String>
        get() = prefs.getStringSet("ach_seen", null)?.toSet() ?: emptySet()
        set(v) {
            prefs.edit().putStringSet("ach_seen", v).putBoolean("ach_init", true).apply()
        }
    val achievementsInitialised: Boolean get() = prefs.getBoolean("ach_init", false)

    /** Live scan: short "ping" when a card was added. */
    var liveSound by mutableStateOf(prefs.getBoolean("live_sound", true))
        private set

    fun updateLiveSound(on: Boolean) {
        liveSound = on
        prefs.edit().putBoolean("live_sound", on).apply()
    }

    /** Look on GitHub once a day for a newer version of the app. */
    var updateCheck by mutableStateOf(prefs.getBoolean("update_check", true))
        private set

    fun updateUpdateCheck(on: Boolean) {
        updateCheck = on
        prefs.edit().putBoolean("update_check", on).apply()
    }

    /** A version the user chose to skip ("Skip this version"). */
    var skippedVersion by mutableStateOf(prefs.getString("update_skip", "") ?: "")
        private set

    fun skipVersion(v: String) {
        skippedVersion = v
        prefs.edit().putString("update_skip", v).apply()
    }

    /** "dark", "light" or "system". */
    var theme by mutableStateOf(prefs.getString("theme", "dark") ?: "dark")
        private set

    fun updateTheme(t: String) {
        theme = t
        prefs.edit().putString("theme", t).apply()
    }

    /** Automatic backup: folder (tree URI, empty = off), every n days, how many files to keep, time of the last one. */
    var autoBackupFolder by mutableStateOf(prefs.getString("ab_folder", "") ?: "")
        private set
    var autoBackupDays by mutableStateOf(prefs.getInt("ab_days", 7))
        private set
    var autoBackupKeep by mutableStateOf(prefs.getInt("ab_keep", 5))
        private set
    var autoBackupLast by mutableStateOf(prefs.getLong("ab_last", 0L))
        private set

    fun updateAutoBackup(folder: String = autoBackupFolder, days: Int = autoBackupDays, keep: Int = autoBackupKeep) {
        autoBackupFolder = folder
        autoBackupDays = days
        autoBackupKeep = keep.coerceIn(1, 30)
        prefs.edit().putString("ab_folder", folder).putInt("ab_days", days).putInt("ab_keep", autoBackupKeep).apply()
    }

    fun autoBackupDone(t: Long) {
        autoBackupLast = t
        prefs.edit().putLong("ab_last", t).apply()
    }

    /** Settings for a backup. */
    fun toJson(): JSONObject = JSONObject()
        .put("language", language.code)
        .put("games", JSONArray(games.map { it.key }))
        .put("current", current?.key)
        .put("langs", JSONObject().apply { cardLanguages.forEach { (g, l) -> if (l.isNotEmpty()) put(g.key, JSONArray(l.toList())) } })
        .put("trade", JSONObject().apply { tradeKeep.forEach { (g, k) -> put(g.key, k) } })
        .put("tradeLegend", legendKeep)
        .put("theme", theme)
        .put("extras", JSONObject().apply { extras.forEach { (g, e) -> if (e.isNotEmpty()) put(g.key, JSONArray(e.toList())) } })

    fun restore(o: JSONObject) {
        updateLanguage(AppLanguage.of(o.optString("language", language.code)))
        val gs = o.optJSONArray("games")?.let { a -> (0 until a.length()).mapNotNull { Game.of(a.optString(it)) } }.orEmpty()
        if (gs.isNotEmpty()) finishSetup(gs)
        Game.of(o.optString("current"))?.takeIf { it in games }?.let { select(it) }
        o.optJSONObject("langs")?.let { l ->
            val next = Game.values().associateWith { g ->
                l.optJSONArray(g.key)?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet() } ?: cardLanguages[g].orEmpty()
            }
            cardLanguages = next
            prefs.edit().apply { next.forEach { (g, v) -> putString("langs_" + g.key, v.joinToString(",")) } }.apply()
        }
        o.optJSONObject("trade")?.let { t -> Game.values().forEach { g -> if (t.has(g.key)) updateTradeKeep(g, t.optInt(g.key)) } }
        if (o.has("tradeLegend")) updateLegendKeep(o.optInt("tradeLegend"))
        if (o.has("theme")) updateTheme(o.optString("theme", theme))
        o.optJSONObject("extras")?.let { x ->
            val next = Game.values().associateWith { g ->
                x.optJSONArray(g.key)?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: extras[g].orEmpty()
            }
            extras = next
            prefs.edit().apply { next.forEach { (g, v) -> putStringSet("extras_" + g.key, v) } }.apply()
        }
    }

    fun updateLanguage(l: AppLanguage) {
        language = l
        prefs.edit().putString("language", l.code).apply()
    }

    fun finishSetup(chosen: List<Game>) {
        chooseGames(chosen)
        setupDone = true
        prefs.edit().putBoolean("setupDone", true).apply()
    }

    fun chooseGames(chosen: List<Game>) {
        val ordered = Game.values().filter { it in chosen }
        games = ordered
        prefs.edit().putString("games", ordered.joinToString(",") { it.key }).apply()
        if (current !in ordered) select(ordered.firstOrNull())
    }

    fun toggleGame(g: Game) {
        val next = if (g in games) games - g else games + g
        if (next.isEmpty()) return
        chooseGames(next)
    }

    fun select(g: Game?) {
        current = g
        prefs.edit().putString("current", g?.key).apply()
    }

    fun toggleCardLanguage(game: Game, code: String, defaults: Set<String>) {
        val now = languagesFor(game, defaults)
        val next = if (code in now) now - code else now + code
        if (next.isEmpty()) return
        cardLanguages = cardLanguages + (game to next)
        prefs.edit().putString("langs_" + game.key, next.joinToString(",")).apply()
    }
}

/* ---------------- Your collection (all games) ---------------- */

private const val WEEK = 7L * 24 * 60 * 60 * 1000

class Repo(private val ctx: Context, val providers: Map<Game, Provider>, val profileId: String = MAIN_PROFILE) {
    private val db = Db(ctx, dbName(profileId))

    val entries = mutableStateListOf<Entry>()

    /** Every printing the app knows about, by [TCard.key]. */
    val cards = mutableStateMapOf<String, TCard>()

    /** Loaded set lists, by "game:code". */
    val setLists = mutableStateMapOf<String, List<String>>()

    val sets = mutableStateMapOf<Game, List<TSet>>()

    val wishes = mutableStateListOf<Wish>()
    val decks = mutableStateListOf<Deck>()
    val packs = mutableStateListOf<Pack>()

    /** Newest changes first (loaded when needed). */
    val history = mutableStateListOf<HistoryRow>()

    init {
        packs.addAll(db.packs())
        entries.addAll(db.entries())
        wishes.addAll(db.wishes())
        decks.addAll(db.decks())
        db.cards(entries.map { it.key } + wishes.map { it.cardKey } + decks.flatMap { d -> d.lines.map { "${d.game.key}:${it.id}" } } +
            packs.flatMap { pk -> pk.cards.map { "${pk.game.key}:${it.id}" } }).forEach { cards[it.key] = it }
        Game.values().forEach { g -> loadSetsFile(g)?.let { sets[g] = it } }
    }

    fun provider(g: Game): Provider = providers.getValue(g)

    fun entries(g: Game): List<Entry> = entries.filter { it.game == g }
    fun entry(g: Game, id: String): Entry? = entries.firstOrNull { it.game == g && it.id == id }
    fun card(g: Game, id: String): TCard? = cards["${g.key}:$id"]

    fun owned(g: Game): List<Pair<Entry, TCard>> =
        entries.filter { it.game == g && it.total > 0 }.mapNotNull { e -> cards[e.key]?.let { e to it } }

    fun ownedSlots(g: Game): Set<String> = owned(g).map { it.second.slot }.toSet()

    fun store(list: Collection<TCard>) {
        if (list.isEmpty()) return
        db.saveCards(list)
        list.forEach { cards[it.key] = it }
    }

    /** Keeps cards in memory only (e.g. other printings while browsing). */
    fun keep(list: Collection<TCard>) = list.forEach { if (it.key !in cards || cards[it.key]?.brief == true) cards[it.key] = it }

    fun save(e: Entry) {
        db.saveEntry(e)
        val i = entries.indexOfFirst { it.key == e.key }
        if (i >= 0) entries[i] = e else entries.add(e)
    }

    fun delete(e: Entry) {
        db.deleteEntry(e.key)
        entries.removeAll { it.key == e.key }
    }

    fun clear(g: Game) {
        db.clearEntries(g)
        entries.removeAll { it.game == g }
    }

    /** Adds copies. Returns the wish this counted against (as it was before), if any. */
    fun add(card: TCard, finish: String, qty: Int, log: Boolean = true): Wish? {
        store(listOf(card))
        val e = entry(card.game, card.id) ?: Entry(card.game, card.id, emptyMap(), System.currentTimeMillis())
        save(e.with(finish, e.count(finish) + qty).copy(addedAt = System.currentTimeMillis()))
        if (log) log(card.game, card.id, finish, qty)
        return fulfil(card, finish, qty)
    }

    fun change(card: TCard, finish: String, delta: Int, log: Boolean = true): Wish? {
        val e = entry(card.game, card.id)
        if (e == null) {
            return if (delta > 0) add(card, finish, delta, log) else null
        }
        val before = e.count(finish)
        save(e.with(finish, before + delta))
        val real = e.with(finish, before + delta).count(finish) - before
        if (log && real != 0) log(card.game, card.id, finish, real)
        return if (delta > 0) fulfil(card, finish, delta) else null
    }

    /* ----- history ----- */

    private fun log(g: Game, id: String, finish: String, delta: Int) {
        val t = System.currentTimeMillis()
        val row = db.addHistory(t, g, id, finish, delta)
        // Merge quick repeats of the same card (e.g. tapping + three times) into one line.
        val top = history.firstOrNull()
        if (top != null && top.game == g && top.id == id && top.finish == finish && t - top.time < 60_000 && (top.delta > 0) == (delta > 0)) {
            db.deleteHistory(top.rowId)
            db.deleteHistory(row)
            val merged = db.addHistory(t, g, id, finish, top.delta + delta)
            history[0] = HistoryRow(merged, t, g, id, finish, top.delta + delta)
        } else {
            history.add(0, HistoryRow(row, t, g, id, finish, delta))
        }
    }

    fun loadHistory() {
        history.clear()
        history.addAll(db.history(500))
        val keys = history.map { "${it.game.key}:${it.id}" }.filter { it !in cards }.distinct()
        if (keys.isNotEmpty()) db.cards(keys).forEach { cards[it.key] = it }
    }

    /** Takes back one change of the history. */
    fun undoHistory(r: HistoryRow) {
        val c = card(r.game, r.id)
        val e = entry(r.game, r.id)
        if (c != null && e != null) save(e.with(r.finish, e.count(r.finish) - r.delta))
        else if (c != null && r.delta < 0) add(c, r.finish, -r.delta, log = false)
        db.deleteHistory(r.rowId)
        history.removeAll { it.rowId == r.rowId }
    }

    /* ----- booster diary ----- */

    fun packs(g: Game): List<Pack> = packs.filter { it.game == g }

    fun savePack(p: Pack) {
        db.savePack(p)
        val i = packs.indexOfFirst { it.id == p.id }
        if (i >= 0) packs[i] = p else packs.add(p)
    }

    fun deletePack(p: Pack) {
        db.deletePack(p.id)
        packs.removeAll { it.id == p.id }
    }

    /* ----- wishlist ----- */

    fun wishes(g: Game): List<Wish> = wishes.filter { it.game == g }

    /** The wish that covers this printing: one for exactly this printing first, then one for any printing. */
    fun wishFor(card: TCard): Wish? =
        wishes.firstOrNull { it.game == card.game && !it.anyPrinting && it.id == card.id }
            ?: wishes.firstOrNull { it.game == card.game && it.anyPrinting && it.group == card.group }

    fun saveWish(w: Wish, card: TCard? = null) {
        card?.let { store(listOf(it)) }
        if (w.qty <= 0) {
            deleteWish(w)
            return
        }
        db.saveWish(w)
        val i = wishes.indexOfFirst { it.key == w.key }
        if (i >= 0) wishes[i] = w else wishes.add(w)
    }

    fun deleteWish(w: Wish) {
        db.deleteWish(w.key)
        wishes.removeAll { it.key == w.key }
    }

    /** Counts new copies against the wishlist. */
    private fun fulfil(card: TCard, finish: String, qty: Int): Wish? {
        val w = wishes.firstOrNull { !it.anyPrinting && it.matches(card, finish) }
            ?: wishes.firstOrNull { it.anyPrinting && it.matches(card, finish) }
            ?: return null
        val left = w.qty - qty
        if (left <= 0) deleteWish(w) else saveWish(w.copy(qty = left))
        return w
    }

    /* ----- decks ----- */

    fun decks(g: Game): List<Deck> = decks.filter { it.game == g }

    fun saveDeck(d: Deck, cardsToKeep: Collection<TCard> = emptyList()) {
        store(cardsToKeep)
        db.saveDeck(d)
        val i = decks.indexOfFirst { it.id == d.id }
        if (i >= 0) decks[i] = d else decks.add(d)
    }

    fun deleteDeck(d: Deck) {
        db.deleteDeck(d.id)
        decks.removeAll { it.id == d.id }
    }

    /** Copies you own for a deck line: of exactly that printing when pinned, else of any printing of the card. */
    fun ownedFor(g: Game, line: DeckLine): Int =
        if (line.pinned) entry(g, line.id)?.total ?: 0
        else owned(g).filter { it.second.group == line.group }.sumOf { it.first.total }

    /** Copies of a card (any printing) used in all decks of a game. */
    fun inDecks(g: Game, group: String): Int = decks(g).sumOf { d -> d.lines.filter { it.group == group }.sumOf { it.qty } }

    /* ----- trade list ----- */

    /**
     * Copies above [keep] per printing and finish. With [reserve], copies used in decks are not offered either.
     */
    fun tradeable(g: Game, keep: Int, reserve: Boolean = false, legendKeep: Int = 0): List<Triple<TCard, String, Int>> {
        if (keep <= 0) return emptyList()
        val raw = owned(g).flatMap { (e, c) ->
            // Cyberpunk Legends can have a keep limit of their own.
            val k = if (legendKeep > 0 && c.isLegend) legendKeep else keep
            e.counts.filter { it.value > k }.map { (f, n) -> Triple(c, f, n - k) }
        }
        if (!reserve) return raw
        val out = ArrayList<Triple<TCard, String, Int>>()
        raw.groupBy { it.first.group }.forEach { (group, items) ->
            val owned = owned(g).filter { it.second.group == group }.sumOf { it.first.total }
            // Offer what's above "keep", but never copies that a deck uses.
            val free = maxOf(0, owned - inDecks(g, group))
            var room = items.sumOf { it.third }.coerceAtMost(free)
            for (t in items) {
                if (room <= 0) break
                val n = minOf(t.third, room)
                out += Triple(t.first, t.second, n)
                room -= n
            }
        }
        return out
    }

    /* ----- backup ----- */

    fun backup(settings: Settings): String {
        val keys = (entries.filter { it.total > 0 }.map { it.key } + wishes.map { it.cardKey } + decks.flatMap { d -> d.lines.map { "${d.game.key}:${it.id}" } } +
            packs.flatMap { pk -> pk.cards.map { "${pk.game.key}:${it.id}" } }).toSet()
        val o = JSONObject()
            .put("app", "TCG Binder").put("format", 1).put("created", System.currentTimeMillis())
            .put("settings", settings.toJson())
            .put("entries", JSONArray().apply {
                entries.filter { it.total > 0 }.forEach { e ->
                    put(JSONObject().put("g", e.game.key).put("id", e.id).put("t", e.addedAt).put("loc", e.location).put("cond", e.condition).put("note", e.note).put("grade", e.grade)
                        .put("c", JSONObject().apply { e.counts.filterValues { it > 0 }.forEach { (k, v) -> put(k, v) } }))
                }
            })
            .put("wishes", JSONArray().apply { wishes.forEach { put(it.toJson()) } })
            .put("decks", JSONArray().apply { decks.forEach { put(it.toJson()) } })
            .put("packs", JSONArray().apply { packs.forEach { put(it.toJson()) } })
            .put("cards", JSONArray().apply { keys.mapNotNull { cards[it] }.forEach { put(it.toJson()) } })
        return o.toString()
    }

    /** Reads a backup. With [replace] everything on the phone is replaced (settings too), otherwise amounts are added. */
    fun restore(text: String, settings: Settings, replace: Boolean): Pair<Int, Int> {
        val o = JSONObject(text)
        require(o.optString("app") == "TCG Binder") { "not a TCG Binder backup" }
        val cardList = o.optJSONArray("cards")?.let { a -> (0 until a.length()).mapNotNull { TCard.fromJson(a.optString(it)) } }.orEmpty()
        val newEntries = o.optJSONArray("entries")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                val e = a.optJSONObject(i) ?: return@mapNotNull null
                val g = Game.of(e.optString("g")) ?: return@mapNotNull null
                val c = e.optJSONObject("c") ?: JSONObject()
                Entry(g, e.optString("id"), c.keys().asSequence().associateWith { c.optInt(it) }, e.optLong("t"), e.optString("loc"), e.optString("cond"), e.optString("note"), e.optString("grade"))
            }
        }.orEmpty()
        val newPacks = o.optJSONArray("packs")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Pack.fromJson(it) } } }.orEmpty()
        val newDecks = o.optJSONArray("decks")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Deck.fromJson(it) } } }.orEmpty()
        val newWishes = o.optJSONArray("wishes")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Wish.fromJson(it) } } }.orEmpty()
        if (replace) {
            db.clearAll()
            entries.clear()
            wishes.clear()
            decks.clear()
            packs.clear()
            history.clear()
            o.optJSONObject("settings")?.let { settings.restore(it) }
        }
        store(cardList)
        newEntries.forEach { n ->
            val old = entries.firstOrNull { it.key == n.key }
            if (old == null) save(n)
            else save(old.copy(
                counts = (old.counts.keys + n.counts.keys).associateWith { (old.counts[it] ?: 0) + (n.counts[it] ?: 0) },
                location = old.location.ifEmpty { n.location },
                condition = old.condition.ifEmpty { n.condition },
                note = old.note.ifEmpty { n.note },
                grade = old.grade.ifEmpty { n.grade },
            ))
        }
        newDecks.forEach { d -> if (decks.none { it.id == d.id }) saveDeck(d) }
        newPacks.forEach { pk -> if (packs.none { it.id == pk.id }) savePack(pk) }
        newWishes.forEach { w ->
            val old = wishes.firstOrNull { it.key == w.key }
            saveWish(if (old == null) w else old.copy(qty = maxOf(old.qty, w.qty)))
        }
        return newEntries.size to newWishes.size
    }

    /** Moves copies to another printing of the same card (merging if you have that one). */
    fun move(
        e: Entry, to: TCard, counts: Map<String, Int>,
        location: String = e.location, condition: String = e.condition, note: String = e.note, grade: String = e.grade,
    ) {
        store(listOf(to))
        if (to.id == e.id) {
            save(e.copy(counts = counts, location = location, condition = condition, note = note, grade = grade))
            return
        }
        val t = entry(to.game, to.id) ?: Entry(to.game, to.id, emptyMap(), e.addedAt)
        val merged = (t.counts.keys + counts.keys).associateWith { (t.counts[it] ?: 0) + (counts[it] ?: 0) }
        save(t.copy(
            counts = merged, location = location.ifEmpty { t.location }, condition = condition.ifEmpty { t.condition },
            note = note.ifEmpty { t.note }, grade = grade.ifEmpty { t.grade },
        ))
        delete(e)
    }

    /* ----- sets ----- */

    private fun setsFile(g: Game) = File(ctx.filesDir, "sets_${g.key}.json")

    private fun loadSetsFile(g: Game): List<TSet>? = runCatching {
        val a = JSONArray(setsFile(g).readText())
        (0 until a.length()).map { TSet.fromJson(a.getJSONObject(it)) }
    }.getOrNull()

    /** Refreshes the list of sets (weekly). Returns sets that weren't known before. */
    suspend fun refreshSets(g: Game, force: Boolean = false): List<TSet> {
        val f = setsFile(g)
        if (!force && f.exists() && System.currentTimeMillis() - f.lastModified() < WEEK && !sets[g].isNullOrEmpty()) return emptyList()
        val list = provider(g).sets()
        if (list.isEmpty()) return emptyList()
        val a = JSONArray().apply { list.forEach { put(it.toJson()) } }
        withContext(Dispatchers.IO) { f.writeText(a.toString()) }
        sets[g] = list
        return withContext(Dispatchers.IO) { NewSets.check(ctx, g, list) }
    }

    fun setInfo(g: Game, code: String): TSet? = sets[g]?.firstOrNull { it.code.equals(code, ignoreCase = true) }

    /** Loads a set's card list: from the phone if stored (and younger than a week), otherwise from the database. */
    suspend fun loadSet(g: Game, code: String, force: Boolean = false): List<TCard> {
        val k = "${g.key}:$code"
        val stored = withContext(Dispatchers.IO) { db.setList(k) }
        if (stored != null && !force) {
            val keys = stored.first.map { "${g.key}:$it" }
            val missing = keys.filter { it !in cards }
            if (missing.isNotEmpty()) withContext(Dispatchers.IO) { db.cards(missing) }.forEach { cards[it.key] = it }
            setLists[k] = stored.first
            if (System.currentTimeMillis() - stored.second < WEEK) return stored.first.mapNotNull { card(g, it) }
        }
        val list = try {
            provider(g).setCards(code)
        } catch (e: Exception) {
            if (stored != null) return stored.first.mapNotNull { card(g, it) } else throw e
        }
        withContext(Dispatchers.IO) {
            db.saveCards(list.filter { c -> cards[c.key]?.brief != false })
            db.saveSetList(k, list.map { it.id })
        }
        list.forEach { c -> if (cards[c.key]?.brief != false) cards[c.key] = c }
        setLists[k] = list.map { it.id }
        return list
    }

    fun setCards(g: Game, code: String): List<TCard> = setLists["${g.key}:$code"].orEmpty().mapNotNull { card(g, it) }

    fun missingIn(g: Game, code: String): List<TCard> {
        val have = ownedSlots(g)
        return setCards(g, code).filter { it.slot !in have }
    }

    suspend fun refreshOwned(g: Game): Int {
        val list = entries(g).mapNotNull { cards[it.key] }.filter { !it.manual }
        if (list.isEmpty()) return 0
        val fresh = provider(g).refresh(list)
        withContext(Dispatchers.IO) { db.saveCards(fresh) }
        fresh.forEach { cards[it.key] = it }
        return fresh.size
    }

    /**
     * Looks again for pictures of your cards that had none (databases add pictures later, e.g. for brand-new sets).
     * Not for Cyberpunk, Lorcana, One Piece and Weiß Schwarz: their whole list is refreshed weekly anyway.
     */
    suspend fun refreshMissingImages(g: Game): Int {
        val list = entries(g).filter { it.total > 0 }.mapNotNull { cards[it.key] }.filter { it.imageFront.isBlank() && !it.manual }
        if (list.isEmpty()) return 0
        val fresh = provider(g).refresh(list).filter { it.imageFront.isNotBlank() }
        withContext(Dispatchers.IO) { db.saveCards(fresh) }
        fresh.forEach { cards[it.key] = it }
        return fresh.size
    }

    /** Completes a short card (details from the database) and stores it if it's yours. */
    suspend fun complete(card: TCard): TCard {
        if (!card.brief || card.manual) return card
        val full = runCatching { provider(card.game).details(card) }.getOrNull() ?: return card
        if (entry(card.game, card.id) != null) store(listOf(full)) else cards[full.key] = full
        return full
    }

    /* ----- placeholders (cards the database doesn't know yet) ----- */

    private fun photoDir() = File(ctx.filesDir, "placeholders").apply { mkdirs() }

    /**
     * Creates a card by hand. The scan photo (if any) is kept as its picture.
     * The card is flagged as a placeholder, so the background check can look for it in the database later.
     */
    suspend fun createPlaceholder(
        game: Game, name: String, set: String, number: String, lang: String, rarity: String, type: String,
        photo: Uri?, finish: String, qty: Int,
    ): TCard {
        val id = "manual-" + System.currentTimeMillis().toString(36)
        val picture = if (photo == null) "" else withContext(Dispatchers.IO) {
            runCatching {
                val bmp = Photos.load(ctx, photo, 1200) ?: return@runCatching ""
                val f = File(photoDir(), "$id.jpg")
                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                "file://" + f.path
            }.getOrDefault("")
        }
        val card = TCard(
            game = game, id = id, group = "manual:" + name.trim().lowercase(), name = name.trim(), printedName = "",
            lang = lang.ifBlank { "en" }, set = set.trim().uppercase(), setName = "", number = number.trim(), rarity = rarity.trim(),
            typeLine = type.trim(), cost = "", category = if (game == Game.CYBERPUNK) "Retail" else "",
            types = listOfNotNull(type.trim().ifBlank { null }), stats = emptyList(), text = "", printedText = "", artist = "",
            finishes = game.finishes, imageFront = picture, imageBack = "", releasedAt = "",
            slot = id, manual = true,
        )
        add(card, if (finish in game.finishes) finish else game.finishes.first(), qty)
        return card
    }

    /** Looks for your placeholders in the database. Returns pairs of (placeholder, card found). */
    suspend fun checkPlaceholders(g: Game, langs: Set<String>): List<Pair<TCard, TCard>> {
        val list = withContext(Dispatchers.IO) { db.manualCards(g) }.filter { entry(g, it.id) != null || wishes.any { w -> w.id == it.id } }
        if (list.isEmpty()) return emptyList()
        val lines = list.map { ImportLine(1, it.name, it.set, it.number, it.finishes.first(), it.lang) }
        val found = runCatching { provider(g).resolve(lines, langs + list.map { it.lang }) {} }.getOrNull() ?: return emptyList()
        return list.zip(found).mapNotNull { (ph, c) -> if (c != null && !c.manual) ph to c else null }
    }

    fun placeholderCount(g: Game): Int = entries(g).count { it.total > 0 && cards[it.key]?.manual == true }

    /** Moves everything of a placeholder to the real card: copies, wishes, decks, booster diary and history. */
    fun migratePlaceholder(ph: TCard, real: TCard) {
        store(listOf(real))
        val g = ph.game
        entry(g, ph.id)?.let { e ->
            val counts = HashMap<String, Int>()
            e.counts.forEach { (f, n) ->
                val to = if (f in real.finishes) f else real.finishes.first()
                counts[to] = (counts[to] ?: 0) + n
            }
            move(e, real, counts)
        }
        wishes.filter { it.game == g && it.id == ph.id }.forEach { w ->
            deleteWish(w)
            saveWish(w.copy(id = real.id, group = real.group))
        }
        decks(g).filter { d -> d.lines.any { it.id == ph.id } }.forEach { d ->
            saveDeck(d.copy(lines = d.lines.map { if (it.id == ph.id) it.copy(id = real.id, group = real.group) else it }))
        }
        packs(g).filter { pk -> pk.cards.any { it.id == ph.id } }.forEach { pk ->
            savePack(pk.copy(cards = pk.cards.map { if (it.id == ph.id) it.copy(id = real.id) else it }))
        }
        db.renameInHistory(g, ph.id, real.id)
        for (i in history.indices) if (history[i].game == g && history[i].id == ph.id) history[i] = history[i].copy(id = real.id)
        db.deleteCard(ph.key)
        cards.remove(ph.key)
        if (ph.imageFront.startsWith("file://")) File(ph.imageFront.removePrefix("file://")).delete()
    }
}
