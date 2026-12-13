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
 * Cyberpunk TCG, data from the official card database (Netdeck.gg). The whole catalogue (all printings) is small,
 * so it is downloaded once, kept on the phone and refreshed weekly; everything else works offline.
 */
class CyberpunkProvider(private val ctx: Context) : Provider {
    override val game = Game.CYBERPUNK
    override val languages = listOf(ALL_LANGUAGES[0], ALL_LANGUAGES[2]) // English, French

    private val api = "https://api.netdeck.gg/api/cards/cyberpunk"
    private val gap = 150L
    private val file get() = File(ctx.filesDir, "cyberpunk_catalog.json")
    private val lock = Mutex()

    /** All printings, and the cards they belong to (by slug). */
    private var printings: List<TCard> = emptyList()

    private fun str(o: JSONObject?, k: String): String = if (o == null || !o.has(k) || o.isNull(k)) "" else o.optString(k, "")

    private fun edition(setCode: String) = when {
        setCode.contains("beta", ignoreCase = true) -> "Beta"
        setCode.contains("retail", ignoreCase = true) -> "Retail"
        else -> "Promo"
    }

    /** Set code without the language suffix: French printings belong to the same set as the English ones. */
    private fun baseSet(code: String) = code.replace(Regex("-(fr|FR)$"), "")

    private fun baseSetName(name: String) = name.replace(Regex("\\s+—\\s+(FR|French)$", RegexOption.IGNORE_CASE), "")

    private fun parse(items: JSONArray): List<TCard> = (0 until items.length()).flatMap { i ->
        val o = items.optJSONObject(i) ?: return@flatMap emptyList()
        val slug = str(o, "slug")
        val title = str(o, "name")
        val sub = str(o, "subname")
        val label = if (sub.isBlank()) title else "$title — $sub"
        val type = str(o, "card_type").ifBlank { "Other" }
        val tags = o.optJSONArray("classifications")?.let { a -> (0 until a.length()).map { a.optString(it).uppercase() } }.orEmpty()
        val text = str(o, "official_rules_text_en").ifBlank { str(o, "rules_text") }
        val stats = listOf("cost" to str(o, "cost"), "power" to str(o, "power"), "ram" to str(o, "ram"))
        val pa = o.optJSONArray("printings") ?: return@flatMap emptyList()
        (0 until pa.length()).mapNotNull { j ->
            val p = pa.optJSONObject(j) ?: return@mapNotNull null
            val pid = str(p, "id").ifBlank { return@mapNotNull null }
            val set = p.optJSONObject("set")
            val code = str(set, "code")
            val lang = str(p, "language").ifBlank { "en" }
            val number = str(p, "collector_number")
            TCard(
                game = game, id = pid, group = slug, name = label,
                printedName = if (lang != "en") str(p, "localized_name") else "",
                lang = lang, set = baseSet(code), setName = baseSetName(str(set, "name")), number = number,
                rarity = str(p, "rarity").ifBlank { str(o, "rarity") },
                typeLine = (listOf(type) + tags).joinToString(" · "), cost = "",
                category = edition(code), types = listOf(type), stats = stats,
                text = text, printedText = if (lang != "en") str(p, "printed_rules_text") else "",
                artist = str(p, "artist"), finishes = listOf("nonfoil"),
                imageFront = "$api/${Http.enc(slug)}/image?printing=${Http.enc(pid)}", imageBack = "",
                releasedAt = "", slot = "${baseSet(code)}/$number",
            )
        }
    }

    /** Loads the catalogue from the phone, downloading it if it's missing or older than a week (or when forced). */
    private suspend fun ensure(force: Boolean = false): List<TCard> = lock.withLock {
        val f = file
        val fresh = f.exists() && System.currentTimeMillis() - f.lastModified() < 7L * 24 * 60 * 60 * 1000
        if (printings.isEmpty() && f.exists()) {
            printings = withContext(Dispatchers.IO) { runCatching { parse(JSONArray(f.readText())) }.getOrDefault(emptyList()) }
        }
        if (force || !fresh || printings.isEmpty()) {
            val downloaded = runCatching {
                val items = JSONArray()
                var offset = 0
                var total = Int.MAX_VALUE
                while (offset < total) {
                    val page = Http.json("$api?offset=$offset&limit=100", gap)
                    total = page.optInt("total", 0)
                    val arr = page.getJSONArray("items")
                    if (arr.length() == 0) break
                    for (i in 0 until arr.length()) items.put(arr.get(i))
                    offset += arr.length()
                }
                items
            }.getOrNull()
            if (downloaded != null && downloaded.length() > 0) {
                val parsed = parse(downloaded)
                if (parsed.isNotEmpty()) {
                    withContext(Dispatchers.IO) { f.writeText(downloaded.toString()) }
                    printings = parsed
                }
            }
        }
        if (printings.isEmpty()) error("Cyberpunk card data not available")
        printings
    }

    private fun groups(all: List<TCard>) = all.groupBy { it.group }

    /** The regular printing: English booster first. */
    private fun default(list: List<TCard>, edition: String? = null, lang: String = "en"): TCard? {
        val inEd = if (edition == null) list else list.filter { it.category == edition }.ifEmpty { list }
        return inEd.firstOrNull { it.lang == lang && it.set.startsWith("welcometonightcity") && !it.number.endsWith("b") }
            ?: inEd.firstOrNull { it.lang == lang && it.category == "Retail" }
            ?: inEd.firstOrNull { it.lang == lang }
            ?: inEd.firstOrNull()
    }

    override suspend fun autocomplete(query: String, langs: Set<String>): List<String> {
        val q = norm(query)
        if (q.isEmpty()) return emptyList()
        return ensure().map { it.name }.distinct().filter { norm(it).contains(q) }.take(10)
    }

    override suspend fun byName(name: String, langs: Set<String>): TCard? {
        val n = norm(name)
        return default(ensure().filter { norm(it.name) == n })
    }

    override suspend fun printings(card: TCard, langs: Set<String>): List<TCard> =
        ensure().filter { it.group == card.group && (it.lang in langs || it.id == card.id) }
            .sortedWith(compareBy({ listOf("Retail", "Beta", "Promo").indexOf(it.category) }, { it.lang != "en" }, { it.set }, { numberKey(it.number) }))

    override suspend fun sets(): List<TSet> =
        ensure().filter { it.lang == "en" }.groupBy { it.set }.map { (code, l) -> TSet(code, l.first().setName, "", l.size) }
            .sortedWith(compareBy({ listOf("Retail", "Beta", "Promo").indexOf(edition(it.code)) }, { it.name }))

    override suspend fun setCards(code: String): List<TCard> =
        ensure().filter { it.set == code && it.lang == "en" }.sortedBy { numberKey(it.number) }

    override suspend fun scan(lines: List<OcrLine>, langs: Set<String>): ScanResult {
        val all = ensure()
        val text = lines.map { norm(it.text) }.filter { it.isNotEmpty() }
        if (text.isEmpty()) return ScanResult(null, false)
        val allText = " " + text.joinToString(" ") + " "
        val scored = groups(all).values.mapNotNull { list ->
            val c = list.first()
            val title = norm(c.name.substringBefore(" — "))
            val sub = norm(c.name.substringAfter(" — ", ""))
            val n = lineScore(title, text)
            var score = if (sub.isEmpty()) n * 0.92 else n * 0.55 + lineScore(sub, text) * 0.45
            if (allText.contains(" " + c.types.firstOrNull().orEmpty().lowercase() + " ")) score += 0.05
            if (score < 0.6) null else score to list
        }.sortedByDescending { it.first }.take(5)
        if (scored.isEmpty()) return ScanResult(null, false)
        val lang = if ("fr" in langs && Regex("\\bFR\\b").containsMatchIn(lines.joinToString(" ") { it.text })) "fr" else "en"
        val picks = scored.mapNotNull { default(it.second, lang = lang) }
        val sure = scored.size == 1 || (scored[0].first >= 0.85 && scored[0].first - scored[1].first >= 0.15)
        return ScanResult(picks.first(), false, picks, sure)
    }

    private fun lineScore(target: String, lines: List<String>): Double {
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

    private fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            val t = prev; prev = cur; cur = t
        }
        return 1.0 - prev[b.length].toDouble() / maxOf(a.length, b.length)
    }

    override suspend fun refresh(cards: List<TCard>): List<TCard> {
        val ids = cards.map { it.id }.toSet()
        return ensure(force = true).filter { it.id in ids }
    }

    /* ----- Night City Binder text format ----- */

    // 3x Goro Takemura — Hands Unclean (Legend) [Beta | Box Toppers — Beta | #β003 | EN]
    private val oldLine = Regex(
        """^\s*(\d+)\s*[x×]\s+(.+?)\s*(?:\((Legend|Unit|Gear|Program|Other)\))?\s*(?:\[([^\]]*)\])?\s*$""",
        RegexOption.IGNORE_CASE
    )

    override fun exportLine(card: TCard, finish: String, qty: Int): String {
        val product = card.setName
        return "${qty}x ${card.name} (${card.types.firstOrNull() ?: "Other"}) [${card.category} | $product | #${card.number} | ${langLabel(card.lang)}]"
    }

    override fun parse(text: String): Pair<List<ImportLine>, Int> {
        val rows = ArrayList<ImportLine>()
        var skipped = 0
        for (raw in text.lines()) {
            val l = raw.trim()
            if (l.isEmpty()) continue
            val m = oldLine.matchEntire(l)
            val qty = m?.groupValues?.get(1)?.toIntOrNull() ?: 0
            if (m == null || qty <= 0) {
                skipped++; continue
            }
            var edition = ""
            var product = ""
            var number = ""
            var lang = "en"
            for (t in m.groupValues[4].split("|").map { it.trim() }.filter { it.isNotEmpty() }) {
                when {
                    t.equals("Retail", true) || t.equals("Beta", true) || t.equals("Promo", true) -> edition = t.replaceFirstChar { it.uppercase() }
                    t.startsWith("#") -> number = t.removePrefix("#").removePrefix("β").trim()
                    t.equals("EN", true) || t.equals("FR", true) -> lang = t.lowercase()
                    else -> product = t
                }
            }
            val name = m.groupValues[2].trim().replace(" – ", " — ").replace(" - ", " — ")
            rows += ImportLine(qty.coerceAtMost(999), name, edition, number, "nonfoil", lang, product)
        }
        return rows to skipped
    }

    override suspend fun resolve(lines: List<ImportLine>, langs: Set<String>, onProgress: (Int) -> Unit): List<TCard?> {
        val byGroup = groups(ensure())
        val byName = byGroup.values.associateBy { norm(it.first().name) }
        return lines.mapIndexed { i, r ->
            onProgress(i + 1)
            val list = byName[norm(r.name)] ?: return@mapIndexed null
            val edition = r.set.ifBlank { null }
            val prod = norm(r.extra)
            fun ok(c: TCard) = c.lang == r.lang && (edition == null || c.category == edition)
            list.firstOrNull { r.id.isNotEmpty() && it.id == r.id }
                ?: list.firstOrNull { ok(it) && prod.isNotEmpty() && norm(it.setName) == prod && (r.number.isEmpty() || it.number.removePrefix("β") == r.number) }
                ?: list.firstOrNull { ok(it) && r.number.isNotEmpty() && it.number.removePrefix("β") == r.number }
                ?: list.firstOrNull { ok(it) && prod.isNotEmpty() && norm(it.setName) == prod }
                ?: default(list, edition, r.lang)
        }
    }
}
