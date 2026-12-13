package com.tcgbinder.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * A game whose whole card list is small enough to keep on the phone (Lorcana, One Piece, Weiß Schwarz).
 * The list is downloaded once, refreshed weekly, and searching, sets and scanning then work offline.
 */
abstract class CatalogProvider(private val ctx: Context, final override val game: Game, private val fileName: String) : Provider {
    override val languages = listOf(ALL_LANGUAGES[0])

    private val file get() = File(ctx.filesDir, fileName)
    private val lock = Mutex()
    private var cards: List<TCard> = emptyList()

    /** Downloads the whole card list. */
    protected abstract suspend fun download(): List<TCard>

    /** Cards whose printed code appears in the scanned text (exact printings), or null when no code was read. */
    protected abstract fun byCode(text: String, all: List<TCard>): List<TCard>?

    protected fun str(o: JSONObject?, k: String): String = if (o == null || !o.has(k) || o.isNull(k)) "" else o.optString(k, "")

    protected suspend fun ensure(force: Boolean = false): List<TCard> = lock.withLock {
        val f = file
        val fresh = f.exists() && System.currentTimeMillis() - f.lastModified() < 7L * 24 * 60 * 60 * 1000
        if (cards.isEmpty() && f.exists()) {
            cards = withContext(Dispatchers.IO) {
                runCatching {
                    val a = JSONArray(f.readText())
                    (0 until a.length()).mapNotNull { TCard.fromJson(a.optString(it)) }
                }.getOrDefault(emptyList())
            }
        }
        if (force || !fresh || cards.isEmpty()) {
            val downloaded = runCatching { download() }.getOrNull()
            if (!downloaded.isNullOrEmpty()) {
                cards = downloaded
                withContext(Dispatchers.IO) {
                    val a = JSONArray()
                    downloaded.forEach { a.put(it.toJson()) }
                    f.writeText(a.toString())
                }
            }
        }
        if (cards.isEmpty()) error("${game.title} card data not available")
        cards
    }

    /** The usual printing of a card: earliest regular one. */
    protected open fun default(list: List<TCard>): TCard? =
        list.sortedWith(compareBy({ it.releasedAt.ifBlank { "9999" } }, { it.id.length }, { numberKey(it.number) })).firstOrNull()

    override suspend fun autocomplete(query: String, langs: Set<String>): List<String> {
        val q = norm(query)
        if (q.isEmpty()) return emptyList()
        val names = ensure().map { it.name }.distinct()
        return (names.filter { norm(it).startsWith(q) } + names.filter { norm(it).contains(q) }).distinct().take(10)
    }

    override suspend fun byName(name: String, langs: Set<String>): TCard? {
        val n = norm(name)
        val all = ensure()
        return default(all.filter { norm(it.name) == n }) ?: default(all.filter { norm(it.name).startsWith(n) })
    }

    override suspend fun printings(card: TCard, langs: Set<String>): List<TCard> =
        ensure().filter { it.group == card.group }.sortedWith(compareBy({ it.releasedAt }, { it.set }, { numberKey(it.number) }, { it.id }))

    override suspend fun sets(): List<TSet> =
        ensure().groupBy { it.set }.map { (code, l) -> TSet(code, l.first().setName, l.minOf { it.releasedAt }, l.size) }
            .sortedWith(compareByDescending<TSet> { it.releasedAt }.thenBy { it.name })

    override suspend fun setCards(code: String): List<TCard> =
        ensure().filter { it.set == code }.sortedWith(compareBy({ numberKey(it.number) }, { it.number }, { it.id }))

    override suspend fun scan(lines: List<OcrLine>, langs: Set<String>): ScanResult {
        val all = ensure()
        val raw = lines.joinToString("\n") { it.text }
        val hits = byCode(raw, all)
        if (!hits.isNullOrEmpty()) {
            val main = default(hits) ?: hits.first()
            return ScanResult(main, hits.size == 1, hits.sortedBy { it.id != main.id }, sure = true)
        }
        // No readable code: look for the name in the top lines.
        val text = lines.map { norm(it.text) }.filter { it.length >= 3 }
        if (text.isEmpty()) return ScanResult(null, false)
        val scored = all.groupBy { it.group }.values.mapNotNull { list ->
            val n = norm(list.first().name)
            val score = Fuzzy.lineScore(n, text)
            if (score < 0.75) null else score to list
        }.sortedByDescending { it.first }.take(5)
        if (scored.isEmpty()) return ScanResult(null, false)
        val picks = scored.mapNotNull { default(it.second) }
        val sure = scored.size == 1 || (scored[0].first >= 0.9 && scored[0].first - scored[1].first >= 0.15)
        return ScanResult(picks.first(), false, picks, sure)
    }

    override suspend fun refresh(cards: List<TCard>): List<TCard> {
        val ids = cards.map { it.id }.toSet()
        return ensure(force = true).filter { it.id in ids }
    }

    override suspend fun resolve(lines: List<ImportLine>, langs: Set<String>, onProgress: (Int) -> Unit): List<TCard?> {
        val all = ensure()
        val byId = all.associateBy { it.id.lowercase() }
        val bySetNumber = all.groupBy { it.set.lowercase() + "|" + it.number.lowercase() }
        val byNameMap = all.groupBy { norm(it.name) }
        return lines.mapIndexed { i, r ->
            val c = r.id.takeIf { it.isNotBlank() }?.let { byId[it.lowercase()] }
                ?: (if (r.set.isNotBlank() && r.number.isNotBlank()) bySetNumber[r.set.lowercase() + "|" + r.number.lowercase()]?.let { default(it) } else null)
                ?: byCode(r.name, all)?.let { default(it) }
                ?: byNameMap[norm(r.name)]?.let { default(it) }
            onProgress(i + 1)
            c
        }
    }
}

/** Fuzzy matching of a card name against OCR lines. */
object Fuzzy {
    fun lineScore(target: String, lines: List<String>): Double {
        if (target.isEmpty()) return 0.0
        val tw = target.split(' ').size
        var best = 0.0
        for (line in lines) {
            if (line == target) return 1.0
            if (target.length < 4) continue
            val words = line.split(' ')
            for (size in maxOf(1, tw - 1)..(tw + 1)) {
                if (size > words.size) break
                for (i in 0..(words.size - size)) best = maxOf(best, similarity(target, words.subList(i, i + size).joinToString(" ")))
            }
        }
        return best
    }

    fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            val t = prev
            prev = cur
            cur = t
        }
        return 1.0 - prev[b.length].toDouble() / maxOf(a.length, b.length)
    }
}

/* ---------------- Disney Lorcana (Lorcast) ---------------- */

/**
 * Disney Lorcana, data and images from Lorcast (api.lorcast.com). About 30 sets; the whole list is fetched set by set
 * once a week, keeping the requested 50–100 ms between requests.
 */
class LorcanaProvider(ctx: Context) : CatalogProvider(ctx, Game.LORCANA, "lorcana_catalog.json") {
    private val api = "https://api.lorcast.com/v0"
    private val gap = 110L

    private fun list(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }

    private fun parse(o: JSONObject): TCard? {
        val id = str(o, "id").ifBlank { return null }
        val name = str(o, "name")
        val version = str(o, "version")
        val full = if (version.isBlank()) name else "$name - $version"
        val set = o.optJSONObject("set")
        val code = str(set, "code")
        val number = str(o, "collector_number")
        val rarity = str(o, "rarity").replace('_', ' ').split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        val types = list(o.optJSONArray("type"))
        val classes = list(o.optJSONArray("classifications"))
        val inks = list(o.optJSONArray("inks")).ifEmpty { listOf(str(o, "ink")).filter { it.isNotBlank() } }
        val stats = listOf(
            "cost" to str(o, "cost"), "inkwell" to (if (o.optBoolean("inkwell")) "✓" else ""),
            "strength" to str(o, "strength"), "willpower" to str(o, "willpower"), "lore" to str(o, "lore"), "move" to str(o, "move_cost"),
        ).filter { it.second.isNotBlank() }
        val img = o.optJSONObject("image_uris")?.optJSONObject("digital")
        return TCard(
            game = game, id = id, group = norm(full), name = full, printedName = "", lang = str(o, "lang").ifBlank { "en" },
            set = code.lowercase(), setName = str(set, "name"), number = number, rarity = rarity,
            typeLine = (types + classes).joinToString(" · "), cost = "", category = inks.firstOrNull().orEmpty(),
            types = types, stats = stats, text = str(o, "text"), printedText = "",
            artist = list(o.optJSONArray("illustrators")).joinToString(", "),
            finishes = if (rarity.equals("Enchanted", true) || rarity.equals("Epic", true) || rarity.equals("Iconic", true)) listOf("foil") else listOf("normal", "foil"),
            imageFront = str(img, "normal").ifBlank { str(img, "large") }, imageBack = "",
            releasedAt = str(o, "released_at"), slot = "${code.lowercase()}/$number",
        )
    }

    override suspend fun download(): List<TCard> {
        val sets = Http.json("$api/sets", gap).optJSONArray("results") ?: JSONArray()
        val out = ArrayList<TCard>()
        for (i in 0 until sets.length()) {
            val code = str(sets.optJSONObject(i), "code")
            if (code.isBlank()) continue
            val arr = Http.array("$api/sets/${Http.enc(code)}/cards", gap)
            for (j in 0 until arr.length()) arr.optJSONObject(j)?.let { parse(it) }?.let { out += it }
        }
        return out
    }

    // Bottom line of a card: "125/204 • EN • 11" (number / total • language • set).
    private val codeLine = Regex("""(\d{1,3})\s*/\s*\d{1,3}\s*\S?\s*(EN|DE|FR|IT|JA|ZH)\s*\S?\s*([A-Z]{0,2}\d{1,3})""", RegexOption.IGNORE_CASE)

    override fun byCode(text: String, all: List<TCard>): List<TCard>? {
        val m = codeLine.find(text) ?: return null
        val number = m.groupValues[1].trimStart('0').ifEmpty { "0" }
        val set = m.groupValues[3].lowercase()
        return all.filter { it.set == set && it.number.trimStart('0') == number }.ifEmpty { null }
    }
}

/* ---------------- One Piece Card Game (OPTCG API) ---------------- */

/**
 * One Piece Card Game, data and images from the OPTCG API (optcgapi.com), English cards. The whole list (boosters,
 * starter decks, promos) comes in three requests and is refreshed weekly, as the maintainer asks to keep calls low.
 * Parallel (alternate art) versions are separate printings of the same card number.
 */
class OnePieceProvider(ctx: Context) : CatalogProvider(ctx, Game.ONEPIECE, "onepiece_catalog.json") {
    private val api = "https://optcgapi.com/api"
    private val gap = 400L

    private val cleanName = Regex("""\s*\((\d{3}|Parallel|Alternate Art|Manga|SP|Box Topper|Reprint|Full Art|Wanted Poster|Gold|Silver)[^)]*\)""", RegexOption.IGNORE_CASE)

    private fun parse(o: JSONObject, promo: Boolean, setOf: (JSONObject) -> Pair<String, String>): TCard? {
        val code = str(o, "card_set_id").ifBlank { return null }
        // Promos reuse the card number; their picture file tells them apart.
        val imageId = if (promo) "P:" + str(o, "card_image").substringAfterLast('/').substringBeforeLast('.')
        else str(o, "card_image_id").ifBlank { code }
        val rawName = str(o, "card_name")
        val name = rawName.replace(cleanName, "").trim().ifBlank { rawName }
        val (setCode, setName) = setOf(o)
        val variant = if (promo) "" else imageId.substringAfter(code, "").trimStart('_').uppercase()
        val number = code.substringAfter('-') + if (variant.isNotEmpty()) "-$variant" else ""
        val colors = str(o, "card_color").split(' ', '/').map { it.trim() }.filter { it.isNotEmpty() }
        val type = str(o, "card_type")
        val stats = listOf(
            "cost" to str(o, "card_cost"), "power" to str(o, "card_power"), "counter" to str(o, "counter_amount"),
            "life" to str(o, "life"), "attribute" to str(o, "attribute"),
        ).filter { it.second.isNotBlank() && it.second != "null" && it.second != "-" }
        return TCard(
            game = game, id = imageId, group = code.uppercase(), name = name, printedName = "", lang = "en",
            set = setCode.lowercase(), setName = setName, number = number,
            rarity = str(o, "rarity") + when {
                promo -> " (Promo)"
                rawName.contains("Parallel", true) -> " (Parallel)"
                else -> ""
            },
            typeLine = listOf(type, str(o, "sub_types")).filter { it.isNotBlank() }.joinToString(" · "), cost = "",
            category = if (colors.size > 1) "Multicolor" else colors.firstOrNull().orEmpty(), types = listOf(type).filter { it.isNotBlank() },
            stats = stats, text = str(o, "card_text"), printedText = "", artist = "", finishes = listOf("normal"),
            imageFront = str(o, "card_image"), imageBack = "", releasedAt = "", slot = imageId.uppercase(),
        )
    }

    override suspend fun download(): List<TCard> {
        val out = LinkedHashMap<String, TCard>()
        fun add(arr: JSONArray, promo: Boolean, setOf: (JSONObject) -> Pair<String, String>) {
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { parse(it, promo, setOf) }?.let { out.putIfAbsent(it.id, it) }
        }
        add(Http.array("$api/allSetCards/", gap), false) { str(it, "set_id") to str(it, "set_name") }
        add(Http.array("$api/allSTCards/", gap), false) { str(it, "set_id") to str(it, "set_name") }
        add(runCatching { Http.array("$api/allPromos/", gap) }.getOrDefault(JSONArray()), true) { "P" to "Promos" }
        // Release order follows the set order of the API (no dates there).
        val order = out.values.map { it.set }.distinct()
        return out.values.map { c -> c.copy(releasedAt = "%04d".format(order.indexOf(c.set))) }
    }

    // Card number on the card: OP01-001, ST10-005, EB01-012, PRB01-001, P-001.
    private val code = Regex("""\b(OP|0P|ST|EB|PRB|P)\s?(\d{2})?\s?-\s?(\d{3})\b""", RegexOption.IGNORE_CASE)

    override fun byCode(text: String, all: List<TCard>): List<TCard>? {
        val m = code.find(text) ?: return null
        val id = (m.groupValues[1].replace('0', 'O') + m.groupValues[2] + "-" + m.groupValues[3]).uppercase()
        return all.filter { it.group == id }.ifEmpty { null }
    }

    /** The regular printing first, parallels after. */
    override fun default(list: List<TCard>): TCard? =
        list.sortedWith(compareBy({ it.id.contains('_') || it.id.startsWith("P:") }, { it.releasedAt }, { it.id })).firstOrNull()
}

/* ---------------- Weiß Schwarz (WeissSchwarz-ENG-DB) ---------------- */

/**
 * Weiß Schwarz (English), data from the community WeissSchwarz-ENG-DB on GitHub (one JSON file per set), images from
 * the official English Weiß Schwarz site. Files are only downloaded again when they changed.
 */
class WeissProvider(private val appCtx: Context) : CatalogProvider(appCtx, Game.WEISS, "weiss_catalog.json") {
    private val listing = "https://api.github.com/repos/CCondeluci/WeissSchwarz-ENG-DB/contents/DB"
    private val raw = "https://raw.githubusercontent.com/CCondeluci/WeissSchwarz-ENG-DB/master/DB/"
    private val gap = 60L
    private val shaFile get() = File(appCtx.filesDir, "weiss_sha.json")
    private val setDir get() = File(appCtx.filesDir, "weiss_sets").apply { mkdirs() }

    private fun parse(o: JSONObject): TCard? {
        val code = str(o, "code").ifBlank { return null }
        val name = str(o, "name")
        val setPart = code.substringBefore('-')
        val sid = str(o, "sid").ifBlank { code.substringAfter('-') }
        val color = str(o, "color").lowercase().replaceFirstChar { it.uppercase() }
        val type = str(o, "type")
        val triggers = o.optJSONArray("trigger")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        val attrs = o.optJSONArray("attributes")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty().filter { it.isNotBlank() && it != "-" }
        val ability = o.optJSONArray("ability")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty().filter { it.isNotBlank() && it != "-" }
        val stats = listOf(
            "level" to str(o, "level"), "cost" to str(o, "cost"), "power" to str(o, "power"), "soul" to str(o, "soul"),
            "trigger" to triggers.joinToString(" "), "side" to str(o, "side"),
        ).filter { (k, v) -> v.isNotBlank() && v != "-" && (v != "0" || k == "level" || k == "cost") }
        return TCard(
            game = game, id = code, group = norm(name), name = name, printedName = "", lang = "en",
            set = setPart.lowercase(), setName = str(o, "expansion").ifBlank { setPart }, number = sid,
            rarity = str(o, "rarity"), typeLine = (listOf(type) + attrs).joinToString(" · "), cost = "",
            category = color, types = listOf(type).filter { it.isNotBlank() }, stats = stats,
            text = ability.joinToString("\n"), printedText = "", artist = "", finishes = listOf("normal"),
            imageFront = str(o, "image"), imageBack = "", releasedAt = "", slot = code.uppercase(),
        )
    }

    override suspend fun download(): List<TCard> {
        val files = Http.array(listing, gap)
        val oldSha = runCatching { JSONObject(shaFile.readText()) }.getOrDefault(JSONObject())
        val newSha = JSONObject()
        val out = ArrayList<TCard>()
        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            val name = str(f, "name")
            if (!name.endsWith(".json")) continue
            val sha = str(f, "sha")
            val local = File(setDir, name)
            val text = if (local.exists() && oldSha.optString(name) == sha) {
                withContext(Dispatchers.IO) { local.readText() }
            } else {
                val t = Http.array(raw + Http.enc(name), gap).toString()
                withContext(Dispatchers.IO) { local.writeText(t) }
                t
            }
            newSha.put(name, sha)
            val arr = runCatching { JSONArray(text) }.getOrNull() ?: continue
            for (j in 0 until arr.length()) arr.optJSONObject(j)?.let { parse(it) }?.let { out += it }
        }
        withContext(Dispatchers.IO) { shaFile.writeText(newSha.toString()) }
        // Order of sets: as listed (alphabetical); releases are numbered within each title.
        return out.distinctBy { it.id }
    }

    // Card code on the card: UMA/W119-E001, BD/W63-E041SP, P5/S45-TE12.
    private val code = Regex("""\b([A-Z0-9]{1,5})\s?/\s?([WS][A-Z]?\d{2,3})\s?-\s?([A-Z]{0,2}\d{2,3}[A-Z]{0,4})\b""")

    override fun byCode(text: String, all: List<TCard>): List<TCard>? {
        val m = code.find(text.uppercase()) ?: return null
        val id = "${m.groupValues[1]}/${m.groupValues[2]}-${m.groupValues[3]}"
        val exact = all.filter { it.id.equals(id, true) }
        if (exact.isNotEmpty()) return exact
        // Parallel codes (…SP, …S) often get cut off by OCR: offer all versions of that number.
        return all.filter { it.id.uppercase().startsWith(id) }.ifEmpty { null }
    }

    override fun default(list: List<TCard>): TCard? = list.sortedWith(compareBy({ it.id.length }, { it.id })).firstOrNull()
}
