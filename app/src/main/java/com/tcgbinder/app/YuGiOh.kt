package com.tcgbinder.app

import org.json.JSONObject

/**
 * Yu-Gi-Oh!, data from YGOPRODeck (at most 20 requests per second; this stays well below).
 * A printing is a card in a set with a rarity, e.g. LOB-EN005 Ultra Rare. Card images must be downloaded once and kept,
 * which the image cache does.
 */
class YuGiOhProvider : Provider {
    override val game = Game.YUGIOH

    /** Languages YGOPRODeck has card texts for. */
    override val languages = ALL_LANGUAGES.filter { it.code in setOf("en", "de", "fr", "it", "pt") }

    private val api = "https://db.ygoprodeck.com/api/v7"
    private val gap = 70L

    /** Region letters printed in set codes, by language. */
    private val region = mapOf("en" to "EN", "de" to "DE", "fr" to "FR", "it" to "IT", "pt" to "PT", "es" to "SP")
    private val apiLang = mapOf("de" to "de", "fr" to "fr", "it" to "it", "pt" to "pt")

    private var setCache: List<TSet> = emptyList()

    private fun str(o: JSONObject?, k: String): String = if (o == null || !o.has(k) || o.isNull(k)) "" else o.optString(k, "")

    private fun langParam(lang: String) = apiLang[lang]?.let { "&language=$it" } ?: ""

    /** "LOB-EN005" → ("LOB", "005"); "SDY-006" → ("SDY", "006"). */
    private fun splitCode(code: String): Pair<String, String> {
        val prefix = code.substringBefore("-")
        val rest = code.substringAfter("-", "")
        return prefix to rest.trimStart { it.isLetter() }
    }

    private fun regionCode(code: String, lang: String): String {
        val (prefix, digits) = splitCode(code)
        val rest = code.substringAfter("-", "")
        if (rest.isEmpty()) return code
        val hasRegion = rest.first().isLetter()
        return if (hasRegion) "$prefix-${region[lang] ?: "EN"}$digits" else code
    }

    /** Builds the printings of one card from a cardinfo entry. [en] is the English entry (for names in other languages). */
    private fun printingsOf(o: JSONObject, lang: String, en: JSONObject? = null, onlySet: String? = null, altImage: String? = null): List<TCard> {
        val id = str(o, "id")
        val frame = str(o, "frameType")
        val category = when {
            frame.startsWith("spell") -> "Spell"
            frame.startsWith("trap") -> "Trap"
            else -> "Monster"
        }
        val types = frame.split("_").filter { it.isNotBlank() }.map { if (it == "xyz") "Xyz" else it.replaceFirstChar { c -> c.uppercase() } }
        val stats = if (category == "Monster") listOfNotNull(
            "atk" to str(o, "atk"),
            if (frame.contains("link")) null else "def" to str(o, "def"),
            if (frame.contains("link")) "link" to str(o, "linkval") else if (frame.contains("xyz")) "rank" to str(o, "level") else "level" to str(o, "level"),
            "attribute" to str(o, "attribute"),
        ) else emptyList()
        val images = o.optJSONArray("card_images")
        val mainImage = images?.optJSONObject(0)?.let { str(it, "image_url") }.orEmpty()
        val altUrl = altImage?.let { alt ->
            images?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.firstOrNull { str(it, "id") == alt } }?.let { str(it, "image_url") }
        }
        val englishName = en?.let { str(it, "name") } ?: str(o, "name")
        val typeLine = listOf(str(o, "race"), str(o, "type")).filter { it.isNotBlank() }.joinToString(" / ")
        val sets = o.optJSONArray("card_sets") ?: (en?.optJSONArray("card_sets"))
        val list = if (sets == null) emptyList() else (0 until sets.length()).mapNotNull { sets.optJSONObject(it) }
        val chosen = list.filter { onlySet == null || str(it, "set_name") == onlySet }
        fun card(code: String, setName: String, rarity: String): TCard {
            val (prefix, digits) = splitCode(code)
            val shown = regionCode(code, lang)
            return TCard(
                game = game,
                id = "$id|$code|$rarity|$lang",
                group = id,
                name = englishName,
                printedName = if (lang != "en") str(o, "name") else "",
                lang = lang,
                set = prefix,
                setName = setName,
                number = shown.substringAfter("-", digits),
                rarity = rarity,
                typeLine = typeLine,
                cost = "",
                category = category,
                types = types,
                stats = stats,
                text = en?.let { str(it, "desc") } ?: str(o, "desc"),
                printedText = if (lang != "en") str(o, "desc") else "",
                artist = "",
                finishes = game.finishes,
                imageFront = altUrl ?: mainImage,
                imageBack = "",
                releasedAt = setCache.firstOrNull { it.name == setName }?.releasedAt ?: "",
                slot = "$prefix/$digits",
            )
        }
        if (chosen.isEmpty()) return listOf(card("${str(o, "id")}-000", "No TCG set", "—")).map { it.copy(set = "", number = "", slot = "/$id") }
        return chosen.map { s -> card(str(s, "set_code"), str(s, "set_name"), str(s, "set_rarity")) }
    }

    private suspend fun info(query: String, lang: String): List<JSONObject> = try {
        val a = Http.json("$api/cardinfo.php?$query${langParam(lang)}", gap).optJSONArray("data")
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    } catch (e: NotFound) {
        emptyList()
    }

    override suspend fun autocomplete(query: String, langs: Set<String>): List<String> {
        if (query.trim().length < 2) return emptyList()
        val out = LinkedHashSet<String>()
        for (lang in listOf("en") + langs.filter { it != "en" }.take(1)) {
            info("fname=${Http.enc(query.trim())}&num=12&offset=0", lang).forEach { out += str(it, "name") }
        }
        return out.take(15)
    }

    override suspend fun byName(name: String, langs: Set<String>): TCard? {
        val want = preferredLang(langs)
        for (lang in langOrder(langs).filter { l -> languages.any { it.code == l } }) {
            val found = info("name=${Http.enc(name)}", lang).firstOrNull() ?: continue
            val id = str(found, "id")
            val en = if (lang == "en") found else info("id=$id", "en").firstOrNull()
            // Show the card in the preferred language if it was printed in it.
            if (want != "en") {
                val local = if (lang == want) found else runCatching { info("id=$id", want).firstOrNull() }.getOrNull()
                local?.let { printingsOf(it, want, en).firstOrNull() }?.let { return it }
            }
            return printingsOf(en ?: found, "en").firstOrNull() ?: printingsOf(found, lang, en).firstOrNull()
        }
        return null
    }

    /** Cards by passcode (the numbers in .ydk deck files), up to 40 per request. Cards without any printing are left out. */
    suspend fun byPasscodes(codes: List<String>): Map<String, TCard> {
        val out = HashMap<String, TCard>()
        val wanted = codes.mapNotNull { it.trim().toLongOrNull()?.toString() }.distinct()
        for (chunk in wanted.chunked(40)) {
            info("id=" + chunk.joinToString(","), "en").forEach { o ->
                printingsOf(o, "en").firstOrNull()?.let { out[str(o, "id").toLongOrNull()?.toString() ?: str(o, "id")] = it }
            }
        }
        return out
    }

    override suspend fun printings(card: TCard, langs: Set<String>): List<TCard> {
        ensureSets()
        val en = info("id=${card.group}", "en").firstOrNull() ?: return listOf(card)
        val out = ArrayList<TCard>()
        for (lang in langs.ifEmpty { setOf("en") }.sortedBy { if (it == "en") 0 else 1 }) {
            val o = if (lang == "en") en else info("id=${card.group}", lang).firstOrNull() ?: continue
            out += printingsOf(o, lang, if (lang == "en") null else en)
        }
        return out.sortedWith(compareByDescending<TCard> { it.releasedAt }.thenBy { it.lang != "en" })
    }

    private suspend fun ensureSets() {
        if (setCache.isEmpty()) runCatching { sets() }
    }

    override suspend fun sets(): List<TSet> {
        val a = Http.array("$api/cardsets.php", gap)
        val list = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            TSet(str(it, "set_code"), str(it, "set_name"), str(it, "tcg_date"), it.optInt("num_of_cards"))
        }.filter { it.code.isNotBlank() }
        setCache = list
        return list
    }

    override suspend fun setCards(code: String): List<TCard> {
        ensureSets()
        val names = setCache.filter { it.code.equals(code, ignoreCase = true) }.map { it.name }.distinct()
        val out = ArrayList<TCard>()
        for (n in names) {
            info("cardset=${Http.enc(n)}", "en").forEach { o -> out += printingsOf(o, "en", onlySet = n) }
        }
        return out.distinctBy { it.id }.sortedBy { numberKey(it.number) }
    }

    // LOB-DE005, RA01-EN054, SDY-006, LOB-G005 (old German), MRD-E001
    private val codeRx = Regex("""\b([A-Z0-9]{2,5})-(EN|DE|FR|IT|SP|PT|E|G|F|I|S|P)?(\d{3})\b""")

    /** Looks up the printing behind a printed set code. */
    private suspend fun byCode(prefix: String, digits: String, lang: String): TCard? {
        for (c in listOf("$prefix-EN$digits", "$prefix-E$digits", "$prefix-$digits")) {
            val hit = try {
                Http.json("$api/cardsetsinfo.php?setcode=${Http.enc(c)}", gap)
            } catch (e: NotFound) {
                continue
            }
            val id = str(hit, "id")
            if (id.isBlank()) continue
            val en = info("id=$id", "en").firstOrNull() ?: continue
            val o = if (lang == "en") en else info("id=$id", lang).firstOrNull() ?: en
            val all = printingsOf(o, lang, if (lang == "en") null else en, altImage = id)
            return all.firstOrNull { it.id.split("|").getOrNull(1) == c && it.rarity == str(hit, "set_rarity") }
                ?: all.firstOrNull { it.id.split("|").getOrNull(1) == c }
                ?: all.firstOrNull()
        }
        return null
    }

    override suspend fun scan(lines: List<OcrLine>, langs: Set<String>): ScanResult {
        ensureSets()
        for (l in lines) {
            val m = codeRx.find(l.text.uppercase()) ?: continue
            val lang = when (m.groupValues[2]) {
                "DE", "G" -> "de"
                "FR", "F" -> "fr"
                "IT", "I" -> "it"
                "PT", "P" -> "pt"
                "SP", "S" -> "es"
                else -> "en"
            }
            val card = runCatching { byCode(m.groupValues[1], m.groupValues[3], if (apiLang.containsKey(lang) || lang == "en") lang else "en") }.getOrNull()
            if (card != null) return ScanResult(card, true)
        }
        for (cand in Photos.nameCandidates(lines)) {
            for (lang in listOf("en") + langs.filter { it != "en" }) {
                val o = runCatching { info("fname=${Http.enc(cand)}&num=1&offset=0", lang).firstOrNull() }.getOrNull() ?: continue
                val en = if (lang == "en") null else info("id=${str(o, "id")}", "en").firstOrNull()
                printingsOf(o, lang, en).firstOrNull()?.let { return ScanResult(it, false) }
            }
        }
        return ScanResult(null, false)
    }

    override suspend fun refresh(cards: List<TCard>): List<TCard> {
        ensureSets()
        val out = ArrayList<TCard>()
        for ((group, list) in cards.groupBy { it.group }) {
            val en = info("id=$group", "en").firstOrNull() ?: continue
            for ((lang, ofLang) in list.groupBy { it.lang }) {
                val o = if (lang == "en") en else info("id=$group", lang).firstOrNull() ?: continue
                val fresh = printingsOf(o, lang, if (lang == "en") null else en).associateBy { it.id }
                ofLang.forEach { c -> fresh[c.id]?.let { out += it.copy(imageFront = c.imageFront.ifBlank { it.imageFront }) } }
            }
        }
        return out
    }

    override suspend fun resolve(lines: List<ImportLine>, langs: Set<String>, onProgress: (Int) -> Unit): List<TCard?> {
        ensureSets()
        return lines.mapIndexed { i, r ->
            onProgress(i + 1)
            val lang = if (r.lang in apiLang || r.lang == "en") r.lang else "en"
            val digits = r.number.trimStart { it.isLetter() }
            if (r.set.isNotEmpty() && digits.isNotEmpty()) {
                runCatching { byCode(r.set.uppercase(), digits.padStart(3, '0'), lang) }.getOrNull()?.let { return@mapIndexed it }
            }
            runCatching { byName(r.name, setOf(lang)) }.getOrNull()?.let { c ->
                if (c.lang == lang) c else runCatching { printings(c, setOf(lang)).firstOrNull() }.getOrNull() ?: c
            }
        }
    }
}
