package com.tcgbinder.app

import org.json.JSONArray
import org.json.JSONObject

/** Magic: The Gathering, data and images from Scryfall (about 8 requests per second at most). */
class MagicProvider : Provider {
    override val game = Game.MAGIC
    override val languages = ALL_LANGUAGES

    private val api = "https://api.scryfall.com"
    private val gap = 120L

    private fun str(o: JSONObject?, k: String): String = if (o == null || !o.has(k) || o.isNull(k)) "" else o.optString(k, "")
    private fun list(o: JSONObject?, k: String): List<String> {
        val a = o?.optJSONArray(k) ?: return emptyList()
        return (0 until a.length()).map { a.optString(it, "") }.filter { it.isNotBlank() }
    }

    fun parse(o: JSONObject): TCard? {
        val id = str(o, "id").ifBlank { return null }
        val faces = o.optJSONArray("card_faces")
        val f0 = faces?.optJSONObject(0)
        val f1 = faces?.optJSONObject(1)
        val img = o.optJSONObject("image_uris")
        fun joined(k: String): String = str(o, k).ifBlank {
            if (faces == null) "" else (0 until faces.length()).map { str(faces.optJSONObject(it), k) }.filter { it.isNotBlank() }.joinToString("\n//\n")
        }
        val colors = list(o, "colors").ifEmpty { list(f0, "colors") }
        val typeLine = str(o, "type_line").ifBlank { str(f0, "type_line") }
        val power = str(o, "power").ifBlank { str(f0, "power") }
        val toughness = str(o, "toughness").ifBlank { str(f0, "toughness") }
        val loyalty = str(o, "loyalty").ifBlank { str(f0, "loyalty") }
        val cmc = o.optDouble("cmc", 0.0).let { if (it.isNaN()) 0.0 else it }
        val set = str(o, "set")
        val number = str(o, "collector_number")
        return TCard(
            game = game,
            id = id,
            group = str(o, "oracle_id").ifBlank { str(f0, "oracle_id") }.ifBlank { str(o, "name") },
            name = str(o, "name"),
            printedName = str(o, "printed_name").ifBlank { str(f0, "printed_name") },
            lang = str(o, "lang").ifBlank { "en" },
            set = set,
            setName = str(o, "set_name"),
            number = number,
            rarity = str(o, "rarity"),
            typeLine = str(o, "printed_type_line").ifBlank { typeLine },
            cost = str(o, "mana_cost").ifBlank { str(f0, "mana_cost") },
            category = when {
                colors.size > 1 -> "M"
                colors.size == 1 -> colors.first()
                else -> "C"
            },
            types = Game.MAGIC.types.filter { typeLine.contains(it, ignoreCase = true) },
            stats = listOfNotNull(
                "mana" to (if (cmc % 1.0 == 0.0) cmc.toInt().toString() else cmc.toString()),
                if (power.isNotBlank() || toughness.isNotBlank()) "pt" to "$power/$toughness" else null,
                if (loyalty.isNotBlank()) "loyalty" to loyalty else null,
            ),
            text = joined("oracle_text"),
            printedText = if (str(o, "lang") != "en") joined("printed_text") else "",
            artist = str(o, "artist").ifBlank { str(f0, "artist") },
            finishes = list(o, "finishes").ifEmpty { listOf("nonfoil") },
            imageFront = str(img, "normal").ifBlank { str(f0?.optJSONObject("image_uris"), "normal") },
            imageBack = if (img == null) str(f1?.optJSONObject("image_uris"), "normal") else "",
            releasedAt = str(o, "released_at"),
            slot = "$set/$number",
        )
    }

    private fun cards(o: JSONObject): List<TCard> {
        val a = o.optJSONArray("data") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { parse(it) } }
    }

    private suspend fun searchAll(query: String, order: String, extras: Boolean): List<TCard> {
        var url: String? = "$api/cards/search?q=${Http.enc(query)}&unique=prints&order=$order" +
            if (extras) "&include_extras=true&include_variations=true" else ""
        val out = ArrayList<TCard>()
        var pages = 0
        while (url != null && pages < 40) {
            val page = try {
                Http.json(url, gap)
            } catch (e: NotFound) {
                break
            }
            out += cards(page)
            url = if (page.optBoolean("has_more")) page.optString("next_page").ifBlank { null } else null
            pages++
        }
        return out
    }

    private suspend fun one(url: String): TCard? = try {
        parse(Http.json(url, gap))
    } catch (e: NotFound) {
        null
    }

    suspend fun byNumber(set: String, number: String, lang: String?): TCard? {
        val base = "$api/cards/${Http.enc(set.lowercase())}/${Http.enc(number)}"
        if (lang != null && lang != "en") one("$base/${Http.enc(lang)}")?.let { return it }
        return one(base)
    }

    override suspend fun autocomplete(query: String, langs: Set<String>): List<String> {
        if (query.trim().length < 2) return emptyList()
        val a = Http.json("$api/cards/autocomplete?q=${Http.enc(query.trim())}", gap).optJSONArray("data") ?: return emptyList()
        return (0 until a.length()).map { a.optString(it) }
    }

    override suspend fun byName(name: String, langs: Set<String>): TCard? {
        val c = one("$api/cards/named?exact=${Http.enc(name)}") ?: return null
        val want = preferredLang(langs)
        if (want == "en") return c
        // The same printing in the preferred language, otherwise its newest printing in that language.
        return runCatching { byNumber(c.set, c.number, want) }.getOrNull()?.takeIf { it.lang == want }
            ?: runCatching { printings(c, setOf(want)).maxByOrNull { it.releasedAt } }.getOrNull()
            ?: c
    }

    override suspend fun printings(card: TCard, langs: Set<String>): List<TCard> {
        val l = langs.ifEmpty { setOf("en") }.joinToString(" or ") { "lang:$it" }
        return searchAll("oracleid:${card.group} ($l)", "released", extras = true)
    }

    override suspend fun sets(): List<TSet> {
        val a = Http.json("$api/sets", gap).optJSONArray("data") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            if (o.optBoolean("digital", false)) return@mapNotNull null
            TSet(o.optString("code"), o.optString("name"), o.optString("released_at", ""), o.optInt("card_count", 0))
        }
    }

    override suspend fun setCards(code: String): List<TCard> = searchAll("set:$code", "set", extras = false)

    private val setLang = Regex("""\b([A-Z0-9]{3,5})\s*[•·*.+\-]\s*(EN|DE|FR|IT|SP|ES|PT|JP|JA|KR|KO|RU|CS|CT)\b""")
    private val numberRx = Regex("""(?<![\d/])(\d{1,4})[a-z]?(?:\s*/\s*\d{1,4})?(?![\d])""")

    override suspend fun scan(lines: List<OcrLine>, langs: Set<String>): ScanResult {
        // 1) Set code + collector number + language at the bottom left: the exact printing.
        for (l in lines) {
            val m = setLang.find(l.text.uppercase()) ?: continue
            val set = m.groupValues[1]
            if (set.all { it.isDigit() }) continue
            val code = m.groupValues[2]
            val lang = ALL_LANGUAGES.firstOrNull { it.printed == code }?.code ?: when (code) {
                "ES" -> "es"
                "JA" -> "ja"
                "KO" -> "ko"
                else -> "en"
            }
            val same = l.text.substring(0, m.range.first)
            val above = lines.filter { it.top < l.top && l.top - it.top < l.height * 3 && kotlin.math.abs(it.left - l.left) < l.height * 6 }
                .maxByOrNull { it.top }?.text ?: ""
            val num = (numberRx.find(same) ?: numberRx.find(above))?.groupValues?.get(1)?.trimStart('0')?.ifEmpty { "0" } ?: continue
            runCatching { byNumber(set, num, lang) }.getOrNull()?.let { return ScanResult(it, true) }
        }
        // 2) The card name at the top, with Scryfall's fuzzy search.
        for (c in Photos.nameCandidates(lines)) {
            val cleaned = c.replace(Regex("[0-9]"), " ").replace(Regex("\\s+"), " ").trim()
            if (cleaned.length < 3) continue
            val card = runCatching { one("$api/cards/named?fuzzy=${Http.enc(cleaned)}") }.getOrNull()
            if (card != null) return ScanResult(card, false)
        }
        return ScanResult(null, false)
    }

    private suspend fun collection(identifiers: List<JSONObject>): List<TCard> {
        val found = ArrayList<TCard>()
        for (chunk in identifiers.chunked(75)) {
            val body = JSONObject().put("identifiers", JSONArray(chunk)).toString()
            found += cards(Http.json("$api/cards/collection", gap, body))
        }
        return found
    }

    override suspend fun refresh(cards: List<TCard>): List<TCard> = collection(cards.map { JSONObject().put("id", it.id) })

    override suspend fun resolve(lines: List<ImportLine>, langs: Set<String>, onProgress: (Int) -> Unit): List<TCard?> {
        val found = collection(lines.map { r ->
            if (r.set.isNotEmpty() && r.number.isNotEmpty()) JSONObject().put("set", r.set).put("collector_number", r.number)
            else JSONObject().put("name", r.name.substringBefore(" // ").trim())
        })
        val bySlot = found.associateBy { it.slot }
        val byName = found.associateBy { norm(it.name.substringBefore(" // ")) }
        return lines.mapIndexed { i, r ->
            var c = if (r.set.isNotEmpty() && r.number.isNotEmpty()) bySlot["${r.set}/${r.number}"] else byName[norm(r.name.substringBefore(" // "))]
            val base = c
            if (base != null && r.lang != "en" && base.lang != r.lang) c = runCatching { byNumber(base.set, base.number, r.lang) }.getOrNull() ?: base
            onProgress(i + 1)
            c
        }
    }
}
