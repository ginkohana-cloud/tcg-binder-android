package com.tcgbinder.app

import org.json.JSONObject

/**
 * Pokémon TCG, data and images from TCGdex (free, open source, no key, many languages).
 * The same card has the same id in every language; the app keeps one entry per card and language.
 */
class PokemonProvider : Provider {
    override val game = Game.POKEMON
    override val languages = ALL_LANGUAGES.filter { it.code in setOf("en", "de", "fr", "it", "es", "pt") }

    private val api = "https://api.tcgdex.net/v2"
    private val gap = 100L
    private var setCache: List<Pair<TSet, Int>> = emptyList() // set, official card count

    private fun str(o: JSONObject?, k: String): String = if (o == null || !o.has(k) || o.isNull(k)) "" else o.optString(k, "")

    private fun baseId(card: TCard) = card.id.substringBefore("|")
    private fun setIdOf(cardId: String) = cardId.substringBeforeLast("-")
    private fun image(base: String) = if (base.isBlank()) "" else "$base/high.jpg"

    private fun brief(o: JSONObject, lang: String): TCard? {
        val id = str(o, "id").ifBlank { return null }
        val set = setIdOf(id)
        val local = str(o, "localId")
        return TCard(
            game = game, id = "$id|$lang", group = norm(str(o, "name")), name = str(o, "name"), printedName = "", lang = lang,
            set = set, setName = setCache.firstOrNull { it.first.code == set }?.first?.name ?: set, number = local,
            rarity = "", typeLine = "", cost = "", category = "", types = emptyList(), stats = emptyList(), text = "", printedText = "",
            artist = "", finishes = listOf("normal"), imageFront = image(str(o, "image")), imageBack = "", releasedAt = "",
            slot = "$set/$local", brief = true,
        )
    }

    /** A full card. [en] is the English version (for the English name) when [o] is in another language. */
    private fun full(o: JSONObject, lang: String, en: JSONObject?): TCard? {
        val id = str(o, "id").ifBlank { return null }
        val set = o.optJSONObject("set")
        val setId = str(set, "id").ifBlank { setIdOf(id) }
        val local = str(o, "localId")
        val category = str(o, "category")
        val typesArr = o.optJSONArray("types")
        val types = if (typesArr == null) emptyList() else (0 until typesArr.length()).map { typesArr.optString(it) }
        val v = o.optJSONObject("variants")
        val finishes = listOfNotNull(
            if (v?.optBoolean("normal") == true) "normal" else null,
            if (v?.optBoolean("reverse") == true) "reverse" else null,
            if (v?.optBoolean("holo") == true) "holo" else null,
            if (v?.optBoolean("firstEdition") == true) "1st" else null,
        ).ifEmpty { listOf("normal") }
        val text = buildString {
            o.optJSONArray("abilities")?.let { a ->
                for (i in 0 until a.length()) a.optJSONObject(i)?.let { ab ->
                    append("[${str(ab, "type").ifBlank { "Ability" }}] ${str(ab, "name")}: ${cleanCardText(str(ab, "effect"))}\n")
                }
            }
            o.optJSONArray("attacks")?.let { a ->
                for (i in 0 until a.length()) a.optJSONObject(i)?.let { at ->
                    val cost = at.optJSONArray("cost")?.let { c -> (0 until c.length()).joinToString("") { "{" + energyCode(c.optString(it)) + "}" } }.orEmpty()
                    val dmg = str(at, "damage")
                    append("$cost ${str(at, "name")}${if (dmg.isNotBlank()) " – $dmg" else ""}")
                    val eff = cleanCardText(str(at, "effect"))
                    if (eff.isNotBlank()) append(": $eff")
                    append("\n")
                }
            }
            val eff = cleanCardText(str(o, "effect"))
            if (eff.isNotBlank()) append(eff)
        }.trim()
        val enName = en?.let { str(it, "name") } ?: str(o, "name")
        val typeLine = listOf(category, str(o, "stage"), str(o, "trainerType"), str(o, "energyType")).filter { it.isNotBlank() }.joinToString(" · ")
        return TCard(
            game = game,
            id = "$id|$lang",
            group = norm(enName),
            name = enName,
            printedName = if (lang != "en") str(o, "name") else "",
            lang = lang,
            set = setId,
            setName = str(set, "name").ifBlank { setId },
            number = local,
            rarity = str(o, "rarity"),
            typeLine = typeLine,
            cost = "",
            category = when (category) {
                "Pokemon" -> types.firstOrNull() ?: "Colorless"
                else -> category
            },
            types = listOf(category).filter { it.isNotBlank() },
            stats = listOfNotNull(
                o.optJSONArray("dexId")?.optInt(0, 0)?.takeIf { it > 0 }?.let { "dex" to it.toString() },
                if (str(o, "hp").isNotBlank()) "hp" to str(o, "hp") else null,
                if (str(o, "retreat").isNotBlank()) "retreat" to str(o, "retreat") else null,
                if (str(o, "regulationMark").isNotBlank()) "regulation" to str(o, "regulationMark") else null,
            ),
            text = if (lang == "en") text else (en?.let { full(it, "en", null)?.text } ?: text),
            printedText = if (lang != "en") text else "",
            artist = str(o, "illustrator"),
            finishes = finishes,
            imageFront = image(str(o, "image")),
            imageBack = "",
            releasedAt = "",
            slot = "$setId/$local",
        )
    }

    private suspend fun cardJson(id: String, lang: String): JSONObject? = try {
        Http.json("$api/$lang/cards/${Http.enc(id)}", gap)
    } catch (e: NotFound) {
        null
    }

    private suspend fun fullCard(id: String, lang: String): TCard? {
        val o = cardJson(id, lang) ?: return null
        val en = if (lang == "en") null else cardJson(id, "en")
        return full(o, lang, en)
    }

    private suspend fun search(query: String, lang: String): List<JSONObject> = try {
        val a = Http.array("$api/$lang/cards?$query", gap)
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    } catch (e: NotFound) {
        emptyList()
    }

    private suspend fun ensureSets() {
        if (setCache.isEmpty()) runCatching { sets() }
    }

    override suspend fun autocomplete(query: String, langs: Set<String>): List<String> {
        if (query.trim().length < 2) return emptyList()
        val out = LinkedHashSet<String>()
        for (lang in langOrder(langs).filter { l -> languages.any { it.code == l } }.take(2)) {
            search("name=${Http.enc(query.trim())}&pagination:itemsPerPage=60", lang).forEach { out += str(it, "name") }
        }
        return out.take(15)
    }

    override suspend fun byName(name: String, langs: Set<String>): TCard? {
        ensureSets()
        val want = preferredLang(langs)
        for (lang in langOrder(langs).filter { l -> languages.any { it.code == l } }) {
            val hit = search("name=eq:${Http.enc(name)}", lang).lastOrNull() ?: continue
            // Found by name in one language: show it in the preferred language if that version exists.
            val id = str(hit, "id")
            return (if (want != lang) runCatching { fullCard(id, want) }.getOrNull() else null) ?: fullCard(id, lang)
        }
        return null
    }

    override suspend fun printings(card: TCard, langs: Set<String>): List<TCard> {
        ensureSets()
        val out = ArrayList<TCard>()
        for (lang in langs.ifEmpty { setOf("en") }) {
            // The card's name in that language (cards keep their id across languages).
            val name = when (lang) {
                card.lang -> card.shownName
                "en" -> card.name
                else -> cardJson(baseId(card), lang)?.let { str(it, "name") } ?: continue
            }
            search("name=eq:${Http.enc(name)}", lang).forEach { o -> brief(o, lang)?.let { out += it } }
        }
        if (out.none { it.id == card.id }) out.add(0, card)
        val order = setCache.mapIndexed { i, s -> s.first.code to i }.toMap()
        val langRank = langOrder(langs)
        return out.distinctBy { it.id }.sortedWith(compareByDescending<TCard> { order[it.set] ?: -1 }.thenBy { langRank.indexOf(it.lang) })
    }

    override suspend fun sets(): List<TSet> {
        val a = Http.array("$api/en/sets", gap)
        val list = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapIndexed { i, o ->
            val count = o.optJSONObject("cardCount")
            TSet(str(o, "id"), str(o, "name"), "%05d".format(i), count?.optInt("total") ?: 0) to (count?.optInt("official") ?: 0)
        }
        setCache = list
        return list.map { it.first }
    }

    override suspend fun setCards(code: String): List<TCard> {
        ensureSets()
        val o = Http.json("$api/en/sets/${Http.enc(code)}", gap)
        val a = o.optJSONArray("cards") ?: return emptyList()
        val name = str(o, "name")
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { brief(it, "en")?.copy(setName = name) }
    }

    override suspend fun details(card: TCard): TCard = fullCard(baseId(card), card.lang) ?: card

    private val numberRx = Regex("""(?<!\d)(\d{1,3})\s*/\s*(\d{1,3})(?!\d)""")
    private val langRx = Regex("""\b([A-Z]{2,4})\s+(EN|DE|FR|IT|ES|PT)\b""")
    private val noise = Regex("""(?i)\b(basic|basis|base|stage|stufe|niveau|phase|hp|kp|pv|ps|evolves|entwickelt|évolution)\b|\d+""")

    /** Black Star promos print a code instead of "number/total", e.g. "MEP 117", "SVP 045", "SWSH 123", "SM 60". */
    private val promoRx = Regex("""\b(MEP|SVP|SWSH|SM|XY|BW|DP|HGSS)\s*[-‐]?\s*(?:(?:EN|DE|FR|IT|ES|PT)\s*)?(\d{1,3})\b""")

    private fun promoId(prefix: String, n: Int): Pair<String, String>? = when (prefix) {
        "MEP" -> "mep" to "%03d".format(n)
        "SVP" -> "svp" to "%03d".format(n)
        "SWSH" -> "swshp" to "SWSH%03d".format(n)
        "SM" -> "smp" to "SM%02d".format(n)
        "XY" -> "xyp" to "XY%02d".format(n)
        "BW" -> "bwp" to "BW%02d".format(n)
        "DP" -> "dpp" to "DP%02d".format(n)
        "HGSS" -> "hgssp" to "HGSS%02d".format(n)
        else -> null
    }

    private suspend fun bySetNumber(set: String, local: String, lang: String): TCard? = try {
        val o = Http.json("$api/$lang/sets/${Http.enc(set)}/${Http.enc(local)}", gap)
        val en = if (lang == "en") null else cardJson(str(o, "id"), "en")
        full(o, lang, en)
    } catch (e: NotFound) {
        null
    }

    override suspend fun scan(lines: List<OcrLine>, langs: Set<String>): ScanResult {
        ensureSets()
        val all = lines.joinToString("\n") { it.text }
        // Promo code first: it names the exact card.
        promoRx.find(all.uppercase())?.let { m ->
            val n = m.groupValues[2].toIntOrNull()
            val id = if (n != null) promoId(m.groupValues[1], n) else null
            if (id != null) {
                for (lang in langOrder(langs).filter { l -> languages.any { it.code == l } }) {
                    val c = runCatching { bySetNumber(id.first, id.second, lang) }.getOrNull()
                    if (c != null) return ScanResult(c, true)
                }
            }
        }
        val num = numberRx.find(all)
        val local = num?.groupValues?.get(1)?.toIntOrNull()
        val official = num?.groupValues?.get(2)?.toIntOrNull()
        val printedLang = langRx.find(all.uppercase())?.groupValues?.get(2)?.lowercase()?.let { if (it == "sp") "es" else it }
        val want = printedLang ?: preferredLang(langs)
        val tryLangs = langOrder(langs, printedLang).filter { l -> languages.any { it.code == l } }
        val names = Photos.nameCandidates(lines, 4).map { it.replace(noise, " ").replace(Regex("\\s+"), " ").trim() }.filter { it.length >= 3 }
        var fallback: TCard? = null
        for (cand in names) {
            for (lang in tryLangs) {
                val hits = runCatching { search("name=eq:${Http.enc(cand)}", lang) }.getOrDefault(emptyList())
                    .ifEmpty { runCatching { search("name=${Http.enc(cand)}", lang) }.getOrDefault(emptyList()) }
                if (hits.isEmpty()) continue
                if (local != null) {
                    val exact = hits.filter { h ->
                        str(h, "localId").toIntOrNull() == local &&
                            (official == null || setCache.firstOrNull { it.first.code == setIdOf(str(h, "id")) }?.second == official)
                    }
                    val pick = exact.firstOrNull() ?: hits.firstOrNull { str(it, "localId").toIntOrNull() == local }
                    if (pick != null) {
                        val id = str(pick, "id")
                        val c = (if (want != lang) runCatching { fullCard(id, want) }.getOrNull() else null)
                            ?: runCatching { fullCard(id, lang) }.getOrNull()
                        if (c != null) return ScanResult(c, exact.size == 1)
                    }
                }
                if (fallback == null) {
                    val id = str(hits.last(), "id")
                    fallback = (if (want != lang) runCatching { fullCard(id, want) }.getOrNull() else null)
                        ?: runCatching { fullCard(id, lang) }.getOrNull()
                }
            }
            if (fallback != null) break
        }
        return ScanResult(fallback, false)
    }

    override suspend fun refresh(cards: List<TCard>): List<TCard> = cards.mapNotNull { runCatching { fullCard(baseId(it), it.lang) }.getOrNull() }

    override suspend fun resolve(lines: List<ImportLine>, langs: Set<String>, onProgress: (Int) -> Unit): List<TCard?> {
        ensureSets()
        return lines.mapIndexed { i, r ->
            onProgress(i + 1)
            val lang = if (languages.any { it.code == r.lang }) r.lang else "en"
            if (r.set.isNotEmpty() && r.number.isNotEmpty()) {
                val c = runCatching {
                    val o = Http.json("$api/$lang/sets/${Http.enc(r.set)}/${Http.enc(r.number)}", gap)
                    val en = if (lang == "en") null else cardJson(str(o, "id"), "en")
                    full(o, lang, en)
                }.getOrNull()
                if (c != null) return@mapIndexed c
            }
            runCatching { byName(r.name, setOf(lang)) }.getOrNull()
        }
    }
}

/** Energy type (in any of the database's languages) as the usual one-letter code: Fire R, Fighting F, Dragon N, Fairy Y … */
fun energyCode(name: String): String = when (norm(name)) {
    "grass", "pflanze", "plante", "erba", "planta" -> "G"
    "fire", "feuer", "feu", "fuoco", "fuego", "fogo" -> "R"
    "water", "wasser", "eau", "acqua", "agua", "agua " -> "W"
    "lightning", "elektro", "electrique", "lampo", "rayo", "raios", "eletrico" -> "L"
    "psychic", "psycho", "psy", "psico", "psiquico" -> "P"
    "fighting", "kampf", "combat", "lotta", "lucha", "luta" -> "F"
    "darkness", "finsternis", "obscurite", "oscurita", "oscura", "escuridao" -> "D"
    "metal", "metall", "acciaio" -> "M"
    "dragon", "drache", "drago", "dragao" -> "N"
    "fairy", "fee", "folletto", "hada", "fada" -> "Y"
    "colorless", "farblos", "incolore", "incoloro" -> "C"
    else -> name.take(1).uppercase()
}
