package com.tcgbinder.app

import androidx.compose.runtime.staticCompositionLocalOf

/** Game terms in the app languages. Anything not listed is shown as it comes from the card database. */
object Terms {
    private fun pick(lang: AppLanguage, en: String, de: String, fr: String) = when (lang) {
        AppLanguage.EN -> en
        AppLanguage.DE -> de
        AppLanguage.FR -> fr
    }

    fun finish(lang: AppLanguage, f: String): String = when (f) {
        "nonfoil" -> pick(lang, "Normal", "Normal", "Normale")
        "foil" -> "Foil"
        "etched" -> "Etched"
        "unlimited" -> pick(lang, "Unlimited", "Unlimitiert", "Illimitée")
        "1st" -> pick(lang, "1st Edition", "1. Auflage", "1re édition")
        "normal" -> pick(lang, "Normal", "Normal", "Normale")
        "reverse" -> "Reverse Holo"
        "holo" -> "Holo"
        else -> f
    }

    fun magicRarity(lang: AppLanguage, r: String): String = when (r) {
        "common" -> pick(lang, "Common", "Häufig", "Commune")
        "uncommon" -> pick(lang, "Uncommon", "Nicht so häufig", "Inhabituelle")
        "rare" -> pick(lang, "Rare", "Selten", "Rare")
        "mythic" -> pick(lang, "Mythic", "Sagenhaft selten", "Mythique")
        "special" -> pick(lang, "Special", "Speziell", "Spéciale")
        "bonus" -> "Bonus"
        else -> r.replaceFirstChar { it.uppercase() }
    }

    fun category(lang: AppLanguage, game: Game, k: String): String = when (game) {
        Game.MAGIC -> when (k) {
            "W" -> pick(lang, "White", "Weiß", "Blanc")
            "U" -> pick(lang, "Blue", "Blau", "Bleu")
            "B" -> pick(lang, "Black", "Schwarz", "Noir")
            "R" -> pick(lang, "Red", "Rot", "Rouge")
            "G" -> pick(lang, "Green", "Grün", "Vert")
            "M" -> pick(lang, "Multicolour", "Mehrfarbig", "Multicolore")
            else -> pick(lang, "Colourless", "Farblos", "Incolore")
        }
        Game.POKEMON -> when (k) {
            "Grass" -> pick(lang, "Grass", "Pflanze", "Plante")
            "Fire" -> pick(lang, "Fire", "Feuer", "Feu")
            "Water" -> pick(lang, "Water", "Wasser", "Eau")
            "Lightning" -> pick(lang, "Lightning", "Elektro", "Électrique")
            "Psychic" -> pick(lang, "Psychic", "Psycho", "Psy")
            "Fighting" -> pick(lang, "Fighting", "Kampf", "Combat")
            "Darkness" -> pick(lang, "Darkness", "Finsternis", "Obscurité")
            "Metal" -> pick(lang, "Metal", "Metall", "Métal")
            "Dragon" -> pick(lang, "Dragon", "Drache", "Dragon")
            "Fairy" -> pick(lang, "Fairy", "Fee", "Fée")
            "Colorless" -> pick(lang, "Colorless", "Farblos", "Incolore")
            "Trainer" -> pick(lang, "Trainer", "Trainer", "Dresseur")
            "Energy" -> pick(lang, "Energy", "Energie", "Énergie")
            else -> k
        }
        Game.YUGIOH -> when (k) {
            "Monster" -> pick(lang, "Monster", "Monster", "Monstre")
            "Spell" -> pick(lang, "Spell", "Zauber", "Magie")
            "Trap" -> pick(lang, "Trap", "Falle", "Piège")
            else -> k
        }
        Game.LORCANA -> when (k) {
            "Amber" -> pick(lang, "Amber", "Bernstein", "Ambre")
            "Amethyst" -> pick(lang, "Amethyst", "Amethyst", "Améthyste")
            "Emerald" -> pick(lang, "Emerald", "Smaragd", "Émeraude")
            "Ruby" -> pick(lang, "Ruby", "Rubin", "Rubis")
            "Sapphire" -> pick(lang, "Sapphire", "Saphir", "Saphir")
            "Steel" -> pick(lang, "Steel", "Stahl", "Acier")
            else -> k
        }
        Game.ONEPIECE, Game.WEISS -> when (k) {
            "Red" -> pick(lang, "Red", "Rot", "Rouge")
            "Green" -> pick(lang, "Green", "Grün", "Vert")
            "Blue" -> pick(lang, "Blue", "Blau", "Bleu")
            "Purple" -> pick(lang, "Purple", "Lila", "Violet")
            "Black" -> pick(lang, "Black", "Schwarz", "Noir")
            "Yellow" -> pick(lang, "Yellow", "Gelb", "Jaune")
            "Multicolor" -> pick(lang, "Multicolour", "Mehrfarbig", "Multicolore")
            else -> k
        }
        Game.CYBERPUNK -> k
    }

    fun type(lang: AppLanguage, game: Game, k: String): String = when (game) {
        Game.MAGIC -> when (k) {
            "Creature" -> pick(lang, "Creature", "Kreatur", "Créature")
            "Instant" -> pick(lang, "Instant", "Spontanzauber", "Éphémère")
            "Sorcery" -> pick(lang, "Sorcery", "Hexerei", "Rituel")
            "Artifact" -> pick(lang, "Artifact", "Artefakt", "Artefact")
            "Enchantment" -> pick(lang, "Enchantment", "Verzauberung", "Enchantement")
            "Land" -> pick(lang, "Land", "Land", "Terrain")
            "Battle" -> pick(lang, "Battle", "Schlacht", "Bataille")
            else -> k
        }
        Game.POKEMON -> when (k) {
            "Pokemon" -> "Pokémon"
            "Trainer" -> pick(lang, "Trainer", "Trainer", "Dresseur")
            "Energy" -> pick(lang, "Energy", "Energie", "Énergie")
            else -> k
        }
        Game.YUGIOH -> when (k) {
            "Spell" -> pick(lang, "Spell", "Zauber", "Magie")
            "Trap" -> pick(lang, "Trap", "Falle", "Piège")
            "Effect" -> pick(lang, "Effect", "Effekt", "Effet")
            "Ritual" -> pick(lang, "Ritual", "Ritual", "Rituel")
            "Fusion" -> pick(lang, "Fusion", "Fusion", "Fusion")
            else -> k
        }
        Game.LORCANA -> when (k) {
            "Character" -> pick(lang, "Character", "Charakter", "Personnage")
            "Action" -> pick(lang, "Action", "Aktion", "Action")
            "Song" -> pick(lang, "Song", "Lied", "Chanson")
            "Item" -> pick(lang, "Item", "Gegenstand", "Objet")
            "Location" -> pick(lang, "Location", "Ort", "Lieu")
            else -> k
        }
        Game.ONEPIECE, Game.WEISS -> when (k) {
            "Character" -> pick(lang, "Character", "Charakter", "Personnage")
            "Event" -> pick(lang, "Event", "Ereignis", "Événement")
            else -> k
        }
        Game.CYBERPUNK -> k
    }

    fun stat(lang: AppLanguage, k: String): String = when (k) {
        "cost" -> pick(lang, "Cost", "Kosten", "Coût")
        "power" -> pick(lang, "Power", "Angriff", "Puissance")
        "ram" -> "RAM"
        "mana" -> pick(lang, "Mana value", "Manabetrag", "Valeur de mana")
        "pt" -> pick(lang, "Power/Toughness", "Stärke/Widerstand", "Force/Endurance")
        "loyalty" -> pick(lang, "Loyalty", "Loyalität", "Loyauté")
        "atk" -> "ATK"
        "def" -> "DEF"
        "level" -> pick(lang, "Level", "Stufe", "Niveau")
        "rank" -> pick(lang, "Rank", "Rang", "Rang")
        "link" -> "Link"
        "attribute" -> pick(lang, "Attribute", "Attribut", "Attribut")
        "hp" -> pick(lang, "HP", "KP", "PV")
        "retreat" -> pick(lang, "Retreat", "Rückzug", "Retraite")
        "regulation" -> pick(lang, "Regulation", "Regulierung", "Règlement")
        "dex" -> pick(lang, "Pokédex no.", "Pokédex-Nr.", "N° Pokédex")
        "strength" -> pick(lang, "Strength", "Stärke", "Force")
        "willpower" -> pick(lang, "Willpower", "Willenskraft", "Volonté")
        "lore" -> pick(lang, "Lore", "Legende", "Éclat")
        "inkwell" -> pick(lang, "Inkable", "Tintenfass", "Encrier")
        "move" -> pick(lang, "Move cost", "Bewegungskosten", "Coût de déplacement")
        "counter" -> "Counter"
        "life" -> pick(lang, "Life", "Leben", "Vie")
        "soul" -> pick(lang, "Soul", "Seele", "Âme")
        "trigger" -> "Trigger"
        "side" -> pick(lang, "Side", "Seite", "Côté")
        else -> k
    }
}

/** All texts of the app. English is the base; other languages override what they translate. */
open class Strings {
    open val lang: AppLanguage = AppLanguage.EN
    open val welcome: String = "One app for your card collections. Scan cards, count every printing and see what you're still missing."
    open val chooseBinders: String = "Which binders do you want?"
    open val chooseBindersNote: String = "Binders you don't choose stay hidden."
    open val start: String = "Start"
    open val changeLater: String = "You can switch binders on or off later in Settings."
    open val manageBinders: String = "Manage binders…"
    open val bindersTitle: String = "Binders"
    open val bindersNote: String = "Switched-off binders are hidden; their cards stay stored."
    open val topCounts: (printings: Int, copies: Int) -> String = { p, c -> "$p ${plural(p, "printing", "printings")} · $c ${plural(c, "card", "cards")}" }
    open val updating: String = "updating…"
    open val menuScanCamera: String = "Scan with camera"
    open val menuScanPhotos: String = "Scan from photos"
    open val menuSearchAdd: String = "Search & add a card"
    open val menuStats: String = "Statistics"
    open val menuImport: String = "Import…"
    open val menuExport: String = "Export…"
    open val menuRefresh: String = "Refresh card data"
    open val menuSettings: String = "Settings"
    open val menuAbout: String = "About"
    open val exportChooser: String = "Export card list"
    open val search: String = "Search your cards"
    open val filters: String = "Filters"
    open val showMine: String = "Mine"
    open val showMissing: String = "Missing"
    open val showSet: String = "Whole set"
    open val chooseSet: String = "Choose a set"
    open val pickSetFirst: String = "Choose a set to see its cards."
    open val all: String = "All"
    open val allRarities: String = "All rarities"
    open val categoryTitle: (Game) -> String = { g ->
        when (g) {
            Game.MAGIC -> "Colour"
            Game.POKEMON -> "Type"
            Game.YUGIOH -> "Card kind"
            Game.CYBERPUNK -> "Edition"
            Game.LORCANA -> "Ink"
            Game.ONEPIECE, Game.WEISS -> "Colour"
        }
    }
    open val cardType: String = "Card type"
    open val specialOnly: (Game) -> String = { g -> if (g == Game.MAGIC) "Only foils" else "Only special finishes" }
    open val sortBy: String = "Sort by"
    open val sortName: String = "A–Z"
    open val sortQty: String = "Most copies"
    open val sortRecent: String = "Newest"
    open val sortSet: String = "Set & number"
    open val sortNumber: String = "Card number"
    open val sortDex: String = "Pokédex number"
    open val sortRarity: String = "Rarity"
    open val emptyTitle: String = "This binder is empty"
    open val emptyBody: (Game) -> String = { g ->
        "Tap + at the bottom right and choose Scan with camera. Photograph a card, front side up, in good light. " +
            when (g) {
                Game.MAGIC -> "The app reads the set code and number at the bottom left (or the name) and finds the exact printing."
                Game.YUGIOH -> "The app reads the set code (e.g. LOB-EN005) and finds the exact printing."
                Game.POKEMON -> "The app reads the name and the number at the bottom (e.g. 136/189)."
                Game.CYBERPUNK -> "The app reads the card name, then you pick the printing."
                Game.LORCANA -> "The app reads the number line at the bottom (e.g. 125/204 • EN • 11)."
                Game.ONEPIECE -> "The app reads the card number at the bottom right (e.g. OP01-001)."
                Game.WEISS -> "The app reads the card code at the bottom left (e.g. UMA/W119-E001)."
            }
    }
    open val scanFirst: String = "Scan your first card"
    open val noMatch: String = "No cards match these filters."
    open val nothingMissing: String = "Nothing missing in this set. Impressive!"
    open val noCamera: String = "No camera app found on this phone"
    open val added: (qty: Int, what: String) -> String = { q, w -> "Added $q × $w" }
    open val saved: String = "Saved"
    open val deleted: (String) -> String = { n -> "Deleted $n" }
    open val undo: String = "Undo"
    open val imported: (added: Int, notFound: Int) -> String = { a, nf -> "Imported $a ${plural(a, "card", "cards")}" + if (nf > 0) ", $nf not found" else "" }
    open val csvSaved: String = "CSV file saved"
    open val csvFailed: String = "Couldn't save the CSV file"
    open val csvHeader: List<String> = listOf("Quantity", "Finish", "Name", "Printed name", "Set", "Set name", "Number", "Language", "Rarity", "Type", "Artist", "ID", "Location", "Condition")
    open val setLoadFailed: String = "Couldn't load this set. Check your internet connection."
    open val refreshed: (Int) -> String = { n -> "Card data refreshed ($n ${plural(n, "card", "cards")})" }
    open val refreshFailed: String = "Couldn't refresh the card data. Check your internet connection."
    open val readingTitle: String = "Reading card…"
    open val readingBody: String = "Looking for set code, number and name"
    open val scanFoundTitle: String = "Is this your card?"
    open val scanNotFoundTitle: String = "Card not recognized"
    open val scanNoMatch: String = "Couldn't read the card. Type its name below, or retake the photo closer with less glare."
    open val exactFound: String = "Exact printing found from the code on the card."
    open val checkPrinting: String = "Found by name – please check the printing."
    open val whichCard: String = "Which card is it?"
    open val addTitle: String = "Add a card"
    open val cardName: (Game) -> String = { g -> if (g == Game.MAGIC) "Card name (English)" else "Card name" }
    open val lookupFailed: String = "Couldn't load that card. Check your internet connection."
    open val noSuggestions: String = "No card with that name."
    open val otherCard: String = "A different card"
    open val printingsTitle: (Int) -> String = { n -> "Printing ($n)" }
    open val printingsFailed: String = "Couldn't load the other printings."
    open val finishTitle: String = "Finish"
    open val copiesToAdd: String = "Copies to add"
    open val ownWillBe: (owned: Int, after: Int, finish: String) -> String = { o, a, f -> "You have $o ($f), will be $a" }
    open val add: String = "Add"
    open val addAndNext: String = "Add & scan next"
    open val cancel: String = "Cancel"
    open val flip: String = "Show other side"
    open val legendNoCost: String = "Legend without Go Solo: it isn't played for a cost and has no power."
    open val rulesTextTitle: String = "Card text"
    open val printedTextTitle: (String) -> String = { l -> "Printed text ($l)" }
    open val youOwnTitle: String = "You own"
    open val otherPrintings: (Int) -> String = { n -> "Printings ($n)" }
    open val showAllPrintings: (Int) -> String = { n -> "Show all $n" }
    open val close: String = "Close"
    open val edit: String = "Edit"
    open val addOne: String = "Add 1"
    open val editTitle: (String) -> String = { n -> "Edit $n" }
    open val finishNotAvailable: String = "Red: this printing doesn't exist in that finish; those copies move to its first finish."
    open val printing: String = "Printing"
    open val mergeNote: String = "You already have this printing; the amounts will be added together."
    open val delete: String = "Delete"
    open val save: String = "Save"
    open val searchSets: String = "Search sets"
    open val loadingSets: String = "Loading sets…"
    open val setsFailed: String = "Couldn't load the list of sets."
    open val yourSets: String = "Your sets"
    open val allSetsOption: (wholeGame: Boolean) -> String = { w -> if (w) "Whole game (all sets)" else "All your sets" }
    open val allSetsNote: (wholeGame: Boolean) -> String = { w ->
        if (w) "Every card of the game. The first time, all set lists are loaded; that can take a minute."
        else "Every set you own cards from. The whole game has too many cards to keep on the phone."
    }
    open val loadingSetsProgress: (done: Int, total: Int) -> String = { d, t -> "Loading sets… $d / $t" }
    open val wholeGameTitle: String = "Whole game"
    open val allSets: String = "All sets"
    open val cardsInSet: (Int) -> String = { n -> "$n cards" }
    open val statCards: String = "Cards"
    open val statPrintings: String = "Printings"
    open val statCopies: String = "Copies"
    open val statSpecial: (Game) -> String = { g -> if (g == Game.MAGIC) "Foils" else "Special" }
    open val statsEmpty: String = "Add some cards to see statistics."
    open val setProgressTitle: String = "Set completion"
    open val setProgressNote: String = "Any language or finish counts. Tap a set to see what's missing."
    open val byRarity: String = "Copies by rarity"
    open val byCategory: (Game) -> String = { g ->
        when (g) {
            Game.MAGIC -> "Copies by colour"
            Game.POKEMON -> "Copies by type"
            Game.YUGIOH -> "Copies by card kind"
            Game.CYBERPUNK -> "Copies by edition"
            Game.LORCANA -> "Copies by ink"
            Game.ONEPIECE, Game.WEISS -> "Copies by colour"
        }
    }
    open val appLanguage: String = "App language"
    open val cardLanguagesTitle: (String) -> String = { t -> "Card languages · $t" }
    open val cardLanguagesNote: String = "Printings in these languages are offered when you add or edit cards. English by default."
    open val importTitle: String = "Import card list"
    open val importIntro: String = "Paste a list, one line per printing:"
    open val importExample: (Game) -> String = { g -> EXAMPLES.getValue(g) }
    open val importOptional: (Game) -> String = { g ->
        if (g == Game.CYBERPUNK) "The Night City Binder export format. Everything in brackets is optional."
        else "(SET) and number are optional; without them the card is looked up by name. *F* foil, *E* etched, *R* reverse holo, *H* holo, *1st* 1st edition, [DE] language."
    }
    open val openTextFile: String = "Open text file…"
    open val cardList: String = "Card list"
    open val recognised: (lines: Int, skipped: Int) -> String = { l, sk -> "$l ${plural(l, "line", "lines")} recognised" + if (sk > 0) ", $sk not understood" else "" }
    open val importing: (done: Int, total: Int) -> String = { d, t -> "Looking up cards… $d / $t" }
    open val importAdd: String = "Add to this binder"
    open val importReplace: String = "Replace this binder with the list"
    open val importReplaceWarning: String = "The cards in this binder will be removed once the list has been looked up."
    open val importButton: String = "Import"
    open val importFailed: String = "Import failed. Check your internet connection and try again."
    open val importResult: (Int) -> String = { n -> "Imported $n ${plural(n, "card", "cards")}." }
    open val notFoundTitle: (Int) -> String = { n -> "$n ${plural(n, "line", "lines")} not found:" }
    open val fileReadError: String = "Couldn't read that file."
    open val formatText: String = "Text"
    open val formatCsv: String = "CSV file"
    open val importCsvIntro: String = "Open a CSV file, e.g. a TCG Binder CSV export or a list from another collection app. The app needs a name column and uses quantity, set, number, finish and language when they're there."
    open val openCsvFile: String = "Open CSV file…"
    open val csvNoColumns: String = "No name column found in this file. The first line must contain the column names."
    open val exportTitle: String = "Export this binder"
    open val exportTextBody: String = "A card list to share or paste anywhere, one line per printing. Can be imported again."
    open val exportCsvBody: String = "A table file for Excel, Numbers or Google Sheets. Can be imported again."
    open val menuSerial: String = "Serial scan"
    open val menuBackup: String = "Backup & restore"
    open val showWish: String = "Wishlist"
    open val showTrade: String = "Trade"
    open val serialTitle: String = "Serial scan"
    open val serialNote: (Game) -> String = { g ->
        "Scan one card after another. Choose once what you're scanning; every recognised card is added with these settings and the camera opens again by itself. " +
            if (g == Game.CYBERPUNK) "If a card isn't clear, you pick the printing as usual." else "Cards without a readable code are asked for as usual."
    }
    open val serialProduct: String = "Product"
    open val serialLanguage: String = "Language"
    open val anyOption: String = "Any"
    open val serialStart: String = "Start scanning"
    open val serialCount: (Int) -> String = { n -> "Serial scan · $n ${plural(n, "card", "cards")}" }
    open val serialDone: String = "Finish"
    open val serialPaused: String = "Paused"
    open val serialNextSoon: String = "Camera opens again in a moment…"
    open val serialPause: String = "Pause"
    open val serialContinue: String = "Next card"
    open val serialUndone: String = "Last card removed"
    open val serialSummary: (Int) -> String = { n -> "Serial scan finished: $n ${plural(n, "card", "cards")} added" }
    open val wishFulfilled: String = "★ wishlist: found!"
    open val wishLeft: (Int) -> String = { n -> "★ wishlist: $n still wanted" }
    open val wishTitle: String = "Wishlist"
    open val wishThisPrinting: String = "Exactly this printing"
    open val wishAnyPrinting: String = "Any printing of this card"
    open val wishQty: String = "Copies wanted"
    open val wishAdded: (String) -> String = { n -> "$n is on your wishlist" }
    open val wishRemoved: (String) -> String = { n -> "$n removed from your wishlist" }
    open val wishBadge: (qty: Int, any: Boolean, finish: String) -> String = { q, any, f -> "★ $q" + (if (f.isNotEmpty()) " $f" else "") + if (any) " · any" else "" }
    open val wishButton: String = "Add to wishlist"
    open val wishEmpty: String = "Your wishlist is empty. Tap ☆ on a card in Missing or Whole set, or use the button in a card's details."
    open val tradeEmpty: String = "Nothing to trade: no printing has more copies than you keep."
    open val wishHeader: (String) -> String = { t -> "Looking for ($t):" }
    open val tradeHeader: (String) -> String = { t -> "Offering ($t):" }
    open val backupTitle: String = "Backup & restore"
    open val backupBody: String = "A backup holds all binders, amounts, finishes and languages, your wishlist and your settings. Card pictures aren't included; they're loaded again when needed."
    open val backupCreate: String = "Create backup"
    open val backupCreateBody: String = "Saves one file, e.g. in Downloads or Google Drive."
    open val backupRestore: String = "Restore backup"
    open val backupRestoreBody: String = "Reads a TCG Binder backup file."
    open val restoreAdd: String = "Add to what's on this phone"
    open val restoreReplace: String = "Replace everything on this phone"
    open val restoreReplaceWarning: String = "All binders, the wishlist and the settings on this phone will be replaced by the backup."
    open val backupSaved: String = "Backup saved"
    open val backupFailed: String = "Couldn't save the backup"
    open val restored: (entries: Int, wishes: Int) -> String = { e, w -> "Restored: $e ${plural(e, "printing", "printings")}, $w on the wishlist" }
    open val restoreFailed: String = "That file isn't a TCG Binder backup or couldn't be read."
    open val exportWish: String = "Share wishlist"
    open val exportWishTrade: String = "Share wishlist & trade list"
    open val exportWishBody: String = "Text for Discord, WhatsApp or a trading thread. Can be imported as a wishlist."
    open val importTarget: String = "Import into"
    open val importToCollection: String = "Collection"
    open val importToWishlist: String = "Wishlist"
    open val tradeSettingsTitle: String = "Trade list"
    open val tradeSettingsNote: String = "Copies above the number you keep (per printing and finish) are offered in the Trade view."
    open val tradeKeep: String = "Keep per printing"
    open val extrasTitle: String = "Extras per binder"
    open val extrasNote: String = "Switch on only what you need; switched-off extras stay out of sight."
    open val extraLoc: String = "Storage locations"
    open val extraCond: String = "Condition (NM, EX …)"
    open val extraBinder: String = "Binder view (9 pockets per page)"
    open val extraBinderDefault: String = "Binder view as start view (whole set, wishlist, trade)"
    open val extraDecks: String = "Decks"
    open val extraReserve: String = "Cards in decks are taken (not offered for trade)"
    open val conditionTitle: String = "Condition"
    open val locationTitle: String = "Storage location"
    open val locationHint: String = "e.g. Folder 2, page 14"
    open val viewGrid: String = "Grid"
    open val viewBinder: String = "Binder"
    open val page: (Int) -> String = { n -> "Page $n" }
    open val menuDecks: String = "Decks"
    open val decksTitle: String = "Decks"
    open val decksEmpty: String = "No decks yet. Create one from a deck list or add cards by hand."
    open val deckNew: String = "New deck"
    open val deckName: String = "Deck name"
    open val deckListIntro: (Game) -> String = { g ->
        "Paste a deck list or open a file (optional). " + when (g) {
            Game.MAGIC -> "Arena / Moxfield text, with \"Deck\" and \"Sideboard\"."
            Game.YUGIOH -> ".ydk files or lines like \"3 Dark Magician\"."
            Game.POKEMON -> "PTCG Live export (\"4 Pikachu ex SVI 57\") or lines like \"4 Pikachu\"."
            Game.CYBERPUNK -> "Lines like \"3x Goro Takemura — Hands Unclean\"."
            Game.LORCANA -> "Lines like \"4 Elsa - Snow Queen\" (Dreamborn / Inkable export)."
            Game.ONEPIECE -> "Lines like \"4xOP01-001\" or \"4 Monkey.D.Luffy\"."
            Game.WEISS -> "Lines like \"4 UMA/W119-E001\" or \"4 Name\"."
        }
    }
    open val deckCreate: String = "Create deck"
    open val deckOpen: String = "Open deck"
    open val deckSummary: (have: Int, total: Int) -> String = { h, t -> "$h / $t cards in your collection" }
    open val deckMissingToWish: String = "Missing → wishlist"
    open val deckWished: (Int) -> String = { n -> "$n ${plural(n, "card", "cards")} added to your wishlist" }
    open val deckShare: String = "Share list"
    open val deckAddCard: String = "Add a card"
    open val deckSection: (String) -> String = { sec ->
        when (sec) {
            "main" -> "Main deck"
            "side" -> "Sideboard"
            "extra" -> "Extra deck"
            "commander" -> "Commander"
            else -> sec
        }
    }
    open val deckOwned: (Int) -> String = { n -> "you have $n" }
    open val deckPinNote: String = "○ any printing of the card counts · 📌 only this printing counts (tap to switch)."
    open val deckDelete: String = "Delete deck"
    open val deckDeleteConfirm: (String) -> String = { n -> "Delete \"$n\"? Your cards stay in the binder." }
    open val deckUsage: (owned: Int, used: Int) -> String = { o, u -> "In decks: $u · you have $o (any printing)" }
    open val extraNotes: String = "Notes per card"
    open val extraGrade: String = "Grading (PSA, BGS, CGC …)"
    open val extraCardmarket: String = "Cardmarket button in card details"
    open val extraAlmost: String = "\"Almost complete\" in statistics"
    open val noteTitle: String = "Note"
    open val noteHint: String = "e.g. signed, from tournament XY"
    open val gradeTitle: String = "Grading"
    open val gradeHint: String = "Grade, e.g. 10 or 9.5"
    open val cardmarketButton: String = "Cardmarket"
    open val almostTitle: String = "Almost complete"
    open val almostLeft: (Int) -> String = { n -> "$n missing" }
    open val menuHistory: String = "History"
    open val historyTitle: String = "History"
    open val historyEmpty: String = "No changes yet."
    open val historyUndone: String = "Change taken back"
    open val menuPacks: String = "Booster diary"
    open val packsTitle: String = "Booster diary"
    open val packsSummary: (packs: Int, cards: Int) -> String = { p, c -> "$p ${plural(p, "booster", "boosters")} · $c ${plural(c, "card", "cards")}" }
    open val packsAverage: (Float) -> String = { a -> String.format(java.util.Locale.ROOT, "%.1f cards per booster", a) }
    open val packsTopPulls: String = "Best pulls"
    open val packsByRarity: String = "Pulls by rarity"
    open val packsList: String = "Boosters"
    open val packsEmpty: String = "No boosters yet. Start a serial scan with \"Open boosters\"."
    open val packCards: (Int) -> String = { n -> "$n ${plural(n, "card", "cards")}" }
    open val packDelete: String = "Delete booster"
    open val packDeleteNote: String = "Only the diary entry is deleted; the cards stay in your binder."
    open val packModeTitle: String = "Open boosters"
    open val packModeNote: String = "Remembers which cards came from which booster (booster diary). Tap \"Next booster\" between boosters."
    open val packNext: String = "Next booster"
    open val packStatus: (no: Int, cards: Int) -> String = { n, c -> "Booster $n · $c ${plural(c, "card", "cards")}" }
    open val packClosed: (Int) -> String = { n -> "Booster $n saved" }
    open val autoBackupTitle: String = "Automatic backup"
    open val autoBackupNote: String = "Saves a backup to a folder of your choice (e.g. Google Drive) when you open the app and one is due."
    open val autoBackupFolder: (String) -> String = { f -> "Folder: $f (tap to change)" }
    open val autoDaily: String = "Daily"
    open val autoWeekly: String = "Weekly"
    open val autoMonthly: String = "Monthly"
    open val autoBackupKeep: String = "Backups to keep"
    open val autoBackupLast: (String) -> String = { d -> "Last backup: $d" }
    open val autoBackupNever: String = "No backup yet"
    open val autoBackupNow: String = "Back up now"
    open val autoBackupDone: String = "Backup saved"
    open val autoBackupFailed: String = "Automatic backup failed. Check the folder in Settings."
    open val themeTitle: String = "Design"
    open val themeDark: String = "Dark"
    open val themeLight: String = "Light"
    open val themeSystem: String = "Like the phone"
    open val experimentalTitle: String = "Experimental"
    open val experimentalLive: String = "Live scan for serial scans"
    open val experimentalLiveNote: String = "The camera runs inside the app and adds each card as soon as it's recognised. No photo needed. The normal serial scan stays when this is off."
    open val menuTrade: String = "Trade with a friend"
    open val menuAchievements: String = "Achievements"
    open val newSetsFound: (String) -> String = { n -> "New in the database: $n" }
    open val setAlertsTitle: String = "New sets"
    open val setAlertsNote: String = "Daily check in the background; you get a notification when a new set appears in one of your binders."
    open val newSetsNotifTitle: String = "New sets available"
    open val achTitle: String = "Achievements"
    open val achGeneral: String = "All binders"
    open val achText: (key: String, n: Int, game: String) -> Pair<String, String> = { k, n, g ->
        when (k) {
            "copies" -> "$n cards" to "Own $n cards in total (all binders)."
            "printings" -> "$n printings" to "Own $n different printings."
            "binders" -> "All-rounder" to "Have cards in $n binders."
            "packs" -> (if (n == 1) "First booster" else "$n boosters") to "Open $n ${plural(n, "booster", "boosters")} in the booster diary."
            "deck" -> "Deck builder" to "Create your first deck."
            "deckdone" -> "Ready to play" to "Own every card of a deck."
            "graded" -> "Slabbed" to "Own a graded card."
            "wishes" -> "Wish list" to "Have $n cards on your wishlists."
            "first" -> "First card" to "Add your first $g card."
            "gamecopies" -> "$n in the binder" to "Own $n $g cards."
            "set" -> (if (n == 1) "Set complete" else "$n sets complete") to "Complete $n ${plural(n, "set", "sets")} in $g."
            "rare" -> "Ultra rare" to "Own a card of one of the three highest rarities in $g."
            "special" -> "Shiny" to "Own a foil / special finish card in $g."
            else -> k to ""
        }
    }
    open val tradeTitle: String = "Trade with a friend"
    open val tradeIntro: String = "Compare your wishlist and trade list with a friend's: show your code, scan theirs, or paste their list."
    open val tradeShowCode: String = "Show my code"
    open val tradeShowCodeBody: String = "Your friend scans it in their TCG Binder."
    open val tradeScan: String = "Scan a friend's code"
    open val tradeScanBody: String = "With the camera; works offline."
    open val tradePaste: String = "Paste a list"
    open val tradePasteBody: String = "A shared wishlist/trade list text or a code sent as text."
    open val tradeShowNote: String = "Contains your wishlist and trade list of this binder."
    open val tradeKeepNote: (Int) -> String = { k -> "Your trade list is off; copies above $k per printing are offered." }
    open val tradeCodePart: (Int, Int) -> String = { i, n -> "Code $i of $n – swipe on after scanning" }
    open val tradeShareCode: String = "Send code as text"
    open val tradePasteHint: String = "Paste your friend's list (\"Looking for … / Offering …\") or their code."
    open val tradeYouGive: String = "You can give your friend:"
    open val tradeYouGet: String = "Your friend can give you:"
    open val tradeNothing: String = "Nothing matches."
    open val tradeShareResult: String = "Share result"
    open val tradeCompare: String = "Compare"
    open val tradeBack: String = "Back"
    open val tradeBadCode: String = "That isn't a readable TCG Binder code."
    open val tradeWrongGame: (String) -> String = { g -> "This code is for the $g binder. Switch to that binder first." }
    open val tradeScanParts: (Int, Int) -> String = { h, n -> "$h of $n codes read – show the next one" }
    open val tradeScanHint: String = "Point at your friend's code"
    open val menuProfiles: String = "Profiles"
    open val profilesTitle: String = "Profiles"
    open val profilesNote: String = "Each profile has its own binders, card languages, extras and collection, e.g. for you and your child. Tap a profile to switch."
    open val profileDefault: String = "Me"
    open val profileRename: String = "Edit"
    open val profileNew: String = "New profile"
    open val profileName: String = "Name"
    open val profileNewNote: String = "The new profile starts empty with its own first-start choice of binders."
    open val profileCreate: String = "Create & switch"
    open val profileDelete: (String) -> String = { n -> "Delete profile \"$n\"?" }
    open val profileDeleteNote: String = "Its whole collection, wishlist, decks and settings will be deleted. Make a backup first if you want to keep them."
    open val widgetCards: (Int) -> String = { n -> "$n ${plural(n, "card", "cards")}" }
    open val widgetSub: (Int, Int) -> String = { p, w -> "$p ${plural(p, "printing", "printings")} · $w wanted" }
    open val widgetChooseProfile: String = "Which profile should the widget show?"
    open val experimentalPage: String = "Scan binder pages"
    open val experimentalPageNote: String = "Photograph a whole 9-pocket page; the app reads all cards at once and shows them for checking. + → Scan binder page."
    open val menuPageScan: String = "Scan binder page"
    open val pageScanTitle: String = "Scan binder page"
    open val pageScanNote: String = "Photograph a whole 9-pocket page from straight above, without flash (sleeves reflect). Choose what's on the page; unclear cards can be fixed afterwards."
    open val pageScanTake: String = "Take photo"
    open val pageScanGallery: String = "From photos"
    open val pageReading: String = "Reading the page…"
    open val pageNoText: String = "No cards found on this photo. Try again from straight above, with less glare."
    open val pageReviewTitle: (Int) -> String = { n -> "$n ${plural(n, "card", "cards")} found" }
    open val pageReviewNote: String = "Tap a pocket to change the card or mark it empty."
    open val pageLegend: String = "Green: sure · Yellow: please check · Grey: empty"
    open val pageCellEmpty: String = "empty"
    open val pageCellUnknown: String = "not recognised"
    open val pageAdd: (Int) -> String = { n -> "Add $n" }
    open val pageAddNext: String = "Add & next page"
    open val pageRetake: String = "Retake"
    open val pageEditTitle: (Int) -> String = { n -> "Pocket $n" }
    open val pageMarkEmpty: String = "Empty pocket"
    open val pageAdded: (Int) -> String = { n -> "$n ${plural(n, "card", "cards")} added from the page" }
    open val menuGroupCollection: String = "Collection"
    open val menuGroupData: String = "Trade & data"
    open val menuGroupApp: String = "App"
    open val noPicture: String = "No picture in the database yet"
    open val noDataFrom: (String) -> String = { src -> "$src has no data for this card (yet)." }
    open val manualEntry: String = "Enter by hand"
    open val notInList: String = "Not listed? Enter it by hand"
    open val manualTitle: String = "Enter card by hand"
    open val manualNote: (String) -> String = { src -> "Saved as an unverified placeholder, with your photo as its picture. TCG Binder checks daily whether $src knows the card and then offers to switch to the real data." }
    open val manualName: String = "Card name"
    open val manualSet: String = "Set code (optional)"
    open val manualNumber: String = "Card number (optional)"
    open val manualRarity: String = "Rarity (optional)"
    open val manualType: String = "Card type (optional)"
    open val manualLang: String = "Card language"
    open val unverifiedBadge: String = "UNVERIFIED"
    open val placeholderInfo: (String) -> String = { src -> "Entered by hand – not verified. $src doesn't know this card yet; TCG Binder checks daily and lets you know when data is available." }
    open val checkNow: String = "Check now"
    open val checkNothing: String = "Not in the database yet."
    open val foundTitle: String = "Cards now available"
    open val foundBody: String = "There's now data for cards you entered by hand. Switch them over? Copies, location, condition, notes, wishes and decks are kept."
    open val switchOver: String = "Switch over"
    open val later: String = "Later"
    open val switched: (Int) -> String = { n -> if (n == 1) "1 card switched to the real data" else "$n cards switched to the real data" }
    open val legendOwn: String = "Own limit for Legends"
    open val legendKeep: String = "Keep per Legend"
    open val updateTitle: String = "New version available"
    open val updateBody: (String, String) -> String = { new, old -> "TCG Binder $new is available on GitHub (you have $old). Download the APK from the release page and install it over the current app; your collection stays." }
    open val updateDownload: String = "Open release page"
    open val updateSkip: String = "Skip version"
    open val updateCheckTitle: String = "Check for updates"
    open val updateCheckNote: String = "Once a day, looks on GitHub for a newer version of the app."
    open val updateCheckNow: String = "Check for updates"
    open val updateNone: String = "You have the latest version."
    open val updateFailed: String = "Couldn't reach GitHub."
    open val liveSoundTitle: String = "Ping sound"
    open val liveSoundNote: String = "Short sound when a card was added (follows the notification volume)."
    open val liveHold: String = "Hold a card in the frame…"
    open val liveSeen: (String) -> String = { n -> "Recognised: $n" }
    open val liveNotYet: String = "Not recognised yet – hold still, less glare"
    open val liveTorchOn: String = "Light on"
    open val liveTorchOff: String = "Light off"
    open val liveExperimental: String = "Experimental live scan · take a card away before scanning the same card again"
    open val version: (String) -> String = { v -> "Version $v" }
    open val aboutIntro: String = "A collection binder for trading card games. Your collection is stored only on this phone."
    open val aboutCyberpunk: String = "Card data and images from the official card database by Netdeck.gg. The Cyberpunk Trading Card Game is produced by Weird Co. " +
        "under licence from CD PROJEKT RED. Cyberpunk and Cyberpunk 2077 are trademarks of CD PROJEKT RED S.A. The Cyberpunk universe was originally created by Mike Pondsmith."
    open val aboutMagic: String = "Card data and images provided by Scryfall. Magic: The Gathering is a trademark of Wizards of the Coast."
    open val aboutYuGiOh: String = "Card data and images provided by YGOPRODeck. Yu-Gi-Oh! and its card names, texts and artwork belong to Konami and their respective owners."
    open val aboutPokemon: String = "Card data and images provided by TCGdex. Pokémon and its card names, texts and artwork belong to Nintendo, Creatures, GAME FREAK and The Pokémon Company."
    open val aboutLorcana: String = "Card data and images provided by Lorcast. TCG Binder uses trademarks and/or copyrights associated with Disney Lorcana TCG, used under Ravensburger's Community Code Policy. We are expressly prohibited from charging you to use or access this content. TCG Binder is not published, endorsed, or specifically approved by Disney or Ravensburger."
    open val aboutOnePiece: String = "Card data and images provided by the OPTCG API (optcgapi.com). One Piece and the One Piece Card Game belong to Eiichiro Oda, Shueisha, Toei Animation and Bandai."
    open val aboutWeiss: String = "Card data from the community WeissSchwarz-ENG-DB, card images from the official English Weiß Schwarz website. Weiß Schwarz belongs to Bushiroad; the cards' series belong to their respective owners."
    open val aboutUnofficialTitle: String = "Unofficial app"
    open val aboutUnofficialBody: String = "TCG Binder is a free fan-made app. It isn't affiliated with or endorsed by any of the companies or databases named here."
    open val kofi: String = "Support me on Ko-fi ☕"

    fun finishLabel(game: Game, f: String) = Terms.finish(lang, f)
    fun rarityLabel(game: Game, r: String) = if (game == Game.MAGIC) Terms.magicRarity(lang, r) else r
    fun categoryLabel(game: Game, k: String) = Terms.category(lang, game, k)
    fun typeLabel(game: Game, k: String) = Terms.type(lang, game, k)
    fun statLabel(game: Game, k: String) = Terms.stat(lang, k)
}

private fun plural(n: Int, one: String, many: String) = if (n == 1) one else many

private val EXAMPLES = mapOf(
    Game.CYBERPUNK to "3x Goro Takemura — Hands Unclean (Legend) [Beta | Box Toppers — Beta | #β003 | EN]",
    Game.MAGIC to "2 Lightning Bolt (M10) 146\n1 Lightning Bolt (M10) 146 *F*\n1 Delver of Secrets (ISD) 51 [DE]",
    Game.YUGIOH to "3 Dark Magician (LOB) EN005\n1 Dark Magician (LOB) EN005 *1st* [DE]",
    Game.POKEMON to "2 Furret (SWSH3) 136\n1 Furret (SWSH3) 136 *R* [DE]",
    Game.LORCANA to "2 Elsa - Snow Queen (1) 41\n1 Elsa - Snow Queen (1) 41 *F*",
    Game.ONEPIECE to "4 Roronoa Zoro (OP-01) 001\n1 Roronoa Zoro (OP-01) 001-P1",
    Game.WEISS to "4 Let's Have Some Fun, Fuji Kiseki (UMA/W119) E001",
)

val EnglishStrings = Strings()

val GermanStrings: Strings = object : Strings() {
    override val lang: AppLanguage = AppLanguage.DE
    override val welcome: String = "Eine App für deine Kartensammlungen. Scanne Karten, zähle jedes Printing und sieh, was dir noch fehlt."
    override val chooseBinders: String = "Welche Binder möchtest du?"
    override val chooseBindersNote: String = "Binder, die du nicht auswählst, bleiben ausgeblendet."
    override val start: String = "Los geht's"
    override val changeLater: String = "Binder kannst du später in den Einstellungen an- und abschalten."
    override val manageBinders: String = "Binder verwalten…"
    override val bindersTitle: String = "Binder"
    override val bindersNote: String = "Abgeschaltete Binder sind ausgeblendet; ihre Karten bleiben gespeichert."
    override val topCounts: (printings: Int, copies: Int) -> String = { p, c -> "$p ${plural(p, "Printing", "Printings")} · $c ${plural(c, "Karte", "Karten")}" }
    override val updating: String = "wird aktualisiert…"
    override val menuScanCamera: String = "Mit Kamera scannen"
    override val menuScanPhotos: String = "Aus Fotos scannen"
    override val menuSearchAdd: String = "Karte suchen & hinzufügen"
    override val menuStats: String = "Statistik"
    override val menuImport: String = "Importieren…"
    override val menuExport: String = "Exportieren…"
    override val menuRefresh: String = "Kartendaten aktualisieren"
    override val menuSettings: String = "Einstellungen"
    override val menuAbout: String = "Über die App"
    override val exportChooser: String = "Kartenliste exportieren"
    override val search: String = "Karten durchsuchen"
    override val filters: String = "Filter"
    override val showMine: String = "Meine"
    override val showMissing: String = "Fehlend"
    override val showSet: String = "Ganzes Set"
    override val chooseSet: String = "Set wählen"
    override val pickSetFirst: String = "Wähle ein Set, um seine Karten zu sehen."
    override val all: String = "Alle"
    override val allRarities: String = "Alle Seltenheiten"
    override val categoryTitle: (Game) -> String = { g ->
        when (g) {
            Game.MAGIC -> "Farbe"
            Game.POKEMON -> "Typ"
            Game.YUGIOH -> "Kartenart"
            Game.CYBERPUNK -> "Edition"
            Game.LORCANA -> "Tinte"
            Game.ONEPIECE, Game.WEISS -> "Farbe"
        }
    }
    override val cardType: String = "Kartentyp"
    override val specialOnly: (Game) -> String = { g -> if (g == Game.MAGIC) "Nur Foils" else "Nur besondere Varianten" }
    override val sortBy: String = "Sortieren nach"
    override val sortName: String = "A–Z"
    override val sortQty: String = "Meiste Exemplare"
    override val sortRecent: String = "Neueste"
    override val sortSet: String = "Set & Nummer"
    override val sortNumber: String = "Kartennummer"
    override val sortDex: String = "Pokédex-Nummer"
    override val sortRarity: String = "Seltenheit"
    override val emptyTitle: String = "Dieser Binder ist leer"
    override val emptyBody: (Game) -> String = { g ->
        "Tippe unten rechts auf + und wähle „Mit Kamera scannen“. Fotografiere eine Karte mit der Vorderseite nach oben, bei gutem Licht. " +
            when (g) {
                Game.MAGIC -> "Die App liest Set-Kürzel und Nummer unten links (oder den Namen) und findet das genaue Printing."
                Game.YUGIOH -> "Die App liest den Set-Code (z. B. LOB-DE005) und findet das genaue Printing."
                Game.POKEMON -> "Die App liest den Namen und die Nummer unten (z. B. 136/189)."
                Game.CYBERPUNK -> "Die App liest den Kartennamen, danach wählst du das Printing."
                Game.LORCANA -> "Die App liest die Nummernzeile unten (z. B. 125/204 • EN • 11)."
                Game.ONEPIECE -> "Die App liest die Kartennummer unten rechts (z. B. OP01-001)."
                Game.WEISS -> "Die App liest den Kartencode unten links (z. B. UMA/W119-E001)."
            }
    }
    override val scanFirst: String = "Erste Karte scannen"
    override val noMatch: String = "Keine Karten passen zu diesen Filtern."
    override val nothingMissing: String = "In diesem Set fehlt nichts. Respekt!"
    override val noCamera: String = "Keine Kamera-App auf diesem Handy gefunden"
    override val added: (qty: Int, what: String) -> String = { q, w -> "$q × $w hinzugefügt" }
    override val saved: String = "Gespeichert"
    override val deleted: (String) -> String = { n -> "$n gelöscht" }
    override val undo: String = "Rückgängig"
    override val imported: (added: Int, notFound: Int) -> String = { a, nf -> "$a ${plural(a, "Karte", "Karten")} importiert" + if (nf > 0) ", $nf nicht gefunden" else "" }
    override val csvSaved: String = "CSV-Datei gespeichert"
    override val csvFailed: String = "Die CSV-Datei konnte nicht gespeichert werden"
    override val csvHeader: List<String> = listOf("Anzahl", "Variante", "Name", "Gedruckter Name", "Set", "Set-Name", "Nummer", "Sprache", "Seltenheit", "Typ", "Künstler", "ID", "Lagerort", "Zustand")
    override val setLoadFailed: String = "Das Set konnte nicht geladen werden. Prüfe deine Internetverbindung."
    override val refreshed: (Int) -> String = { n -> "Kartendaten aktualisiert ($n ${plural(n, "Karte", "Karten")})" }
    override val refreshFailed: String = "Die Kartendaten konnten nicht aktualisiert werden. Prüfe deine Internetverbindung."
    override val readingTitle: String = "Karte wird gelesen…"
    override val readingBody: String = "Suche Set-Code, Nummer und Namen"
    override val scanFoundTitle: String = "Ist das deine Karte?"
    override val scanNotFoundTitle: String = "Karte nicht erkannt"
    override val scanNoMatch: String = "Die Karte konnte nicht gelesen werden. Gib den Namen unten ein oder fotografiere näher und mit weniger Spiegelung."
    override val exactFound: String = "Genaues Printing über den Code auf der Karte gefunden."
    override val checkPrinting: String = "Über den Namen gefunden – bitte prüfe das Printing."
    override val whichCard: String = "Welche Karte ist es?"
    override val addTitle: String = "Karte hinzufügen"
    override val cardName: (Game) -> String = { g -> if (g == Game.MAGIC) "Kartenname (englisch)" else "Kartenname" }
    override val lookupFailed: String = "Die Karte konnte nicht geladen werden. Prüfe deine Internetverbindung."
    override val noSuggestions: String = "Keine Karte mit diesem Namen."
    override val otherCard: String = "Andere Karte"
    override val printingsTitle: (Int) -> String = { n -> "Printing ($n)" }
    override val printingsFailed: String = "Die anderen Printings konnten nicht geladen werden."
    override val finishTitle: String = "Variante"
    override val copiesToAdd: String = "Anzahl hinzufügen"
    override val ownWillBe: (owned: Int, after: Int, finish: String) -> String = { o, a, f -> "Du hast $o ($f), danach $a" }
    override val add: String = "Hinzufügen"
    override val addAndNext: String = "Hinzufügen & weiter scannen"
    override val cancel: String = "Abbrechen"
    override val flip: String = "Andere Seite zeigen"
    override val legendNoCost: String = "Legende ohne Go Solo: Sie wird nicht für Kosten ausgespielt und hat keinen Angriff."
    override val rulesTextTitle: String = "Kartentext"
    override val printedTextTitle: (String) -> String = { l -> "Gedruckter Text ($l)" }
    override val youOwnTitle: String = "Deine Exemplare"
    override val otherPrintings: (Int) -> String = { n -> "Printings ($n)" }
    override val showAllPrintings: (Int) -> String = { n -> "Alle $n anzeigen" }
    override val close: String = "Schließen"
    override val edit: String = "Bearbeiten"
    override val addOne: String = "1 hinzufügen"
    override val editTitle: (String) -> String = { n -> "$n bearbeiten" }
    override val finishNotAvailable: String = "Rot: Dieses Printing gibt es in dieser Variante nicht; diese Exemplare wandern zur ersten Variante."
    override val printing: String = "Printing"
    override val mergeNote: String = "Dieses Printing hast du schon; die Anzahlen werden zusammengezählt."
    override val delete: String = "Löschen"
    override val save: String = "Speichern"
    override val searchSets: String = "Sets durchsuchen"
    override val loadingSets: String = "Sets werden geladen…"
    override val setsFailed: String = "Die Set-Liste konnte nicht geladen werden."
    override val yourSets: String = "Deine Sets"
    override val allSetsOption: (wholeGame: Boolean) -> String = { w -> if (w) "Gesamtes Spiel (alle Sets)" else "Alle deine Sets" }
    override val allSetsNote: (wholeGame: Boolean) -> String = { w ->
        if (w) "Jede Karte des Spiels. Beim ersten Mal werden alle Set-Listen geladen; das kann eine Minute dauern."
        else "Alle Sets, aus denen du Karten hast. Das ganze Spiel hat zu viele Karten, um sie auf dem Handy zu halten."
    }
    override val loadingSetsProgress: (done: Int, total: Int) -> String = { d, t -> "Sets werden geladen… $d / $t" }
    override val wholeGameTitle: String = "Gesamtes Spiel"
    override val allSets: String = "Alle Sets"
    override val cardsInSet: (Int) -> String = { n -> "$n Karten" }
    override val statCards: String = "Karten"
    override val statPrintings: String = "Printings"
    override val statCopies: String = "Exemplare"
    override val statSpecial: (Game) -> String = { g -> if (g == Game.MAGIC) "Foils" else "Besondere" }
    override val statsEmpty: String = "Füge Karten hinzu, um Statistiken zu sehen."
    override val setProgressTitle: String = "Set-Fortschritt"
    override val setProgressNote: String = "Jede Sprache und Variante zählt. Tippe auf ein Set, um zu sehen, was fehlt."
    override val byRarity: String = "Exemplare nach Seltenheit"
    override val byCategory: (Game) -> String = { g ->
        when (g) {
            Game.MAGIC -> "Exemplare nach Farbe"
            Game.POKEMON -> "Exemplare nach Typ"
            Game.YUGIOH -> "Exemplare nach Kartenart"
            Game.CYBERPUNK -> "Exemplare nach Edition"
            Game.LORCANA -> "Exemplare nach Tinte"
            Game.ONEPIECE, Game.WEISS -> "Exemplare nach Farbe"
        }
    }
    override val appLanguage: String = "App-Sprache"
    override val cardLanguagesTitle: (String) -> String = { t -> "Kartensprachen · $t" }
    override val cardLanguagesNote: String = "Printings in diesen Sprachen werden beim Hinzufügen und Bearbeiten angeboten. Standard ist Englisch."
    override val importTitle: String = "Kartenliste importieren"
    override val importIntro: String = "Füge eine Liste ein, eine Zeile pro Printing:"
    override val importOptional: (Game) -> String = { g ->
        if (g == Game.CYBERPUNK) "Das Export-Format des Night City Binder. Alles in Klammern ist optional."
        else "(SET) und Nummer sind optional; ohne sie wird die Karte über den Namen gesucht. *F* Foil, *E* Etched, *R* Reverse Holo, *H* Holo, *1st* 1. Auflage, [DE] Sprache."
    }
    override val openTextFile: String = "Textdatei öffnen…"
    override val cardList: String = "Kartenliste"
    override val recognised: (lines: Int, skipped: Int) -> String = { l, sk -> "$l ${plural(l, "Zeile", "Zeilen")} erkannt" + if (sk > 0) ", $sk nicht verstanden" else "" }
    override val importing: (done: Int, total: Int) -> String = { d, t -> "Karten werden gesucht… $d / $t" }
    override val importAdd: String = "Zu diesem Binder hinzufügen"
    override val importReplace: String = "Diesen Binder durch die Liste ersetzen"
    override val importReplaceWarning: String = "Die Karten in diesem Binder werden entfernt, sobald die Liste nachgeschlagen ist."
    override val importButton: String = "Importieren"
    override val importFailed: String = "Import fehlgeschlagen. Prüfe deine Internetverbindung und versuche es erneut."
    override val importResult: (Int) -> String = { n -> "$n ${plural(n, "Karte", "Karten")} importiert." }
    override val notFoundTitle: (Int) -> String = { n -> "$n ${plural(n, "Zeile", "Zeilen")} nicht gefunden:" }
    override val fileReadError: String = "Die Datei konnte nicht gelesen werden."
    override val formatText: String = "Text"
    override val formatCsv: String = "CSV-Datei"
    override val importCsvIntro: String = "Öffne eine CSV-Datei, z. B. einen CSV-Export aus TCG Binder oder eine Liste aus einer anderen Sammler-App. Nötig ist eine Namensspalte; Anzahl, Set, Nummer, Variante und Sprache werden genutzt, wenn vorhanden."
    override val openCsvFile: String = "CSV-Datei öffnen…"
    override val csvNoColumns: String = "In dieser Datei wurde keine Namensspalte gefunden. Die erste Zeile muss die Spaltennamen enthalten."
    override val exportTitle: String = "Diesen Binder exportieren"
    override val exportTextBody: String = "Eine Kartenliste zum Teilen oder Einfügen, eine Zeile pro Printing. Lässt sich wieder importieren."
    override val exportCsvBody: String = "Eine Tabellendatei für Excel, Numbers oder Google Sheets. Lässt sich wieder importieren."
    override val menuSerial: String = "Serien-Scan"
    override val menuBackup: String = "Backup & Wiederherstellen"
    override val showWish: String = "Wunschliste"
    override val showTrade: String = "Tausch"
    override val serialTitle: String = "Serien-Scan"
    override val serialNote: (Game) -> String = { g ->
        "Scanne eine Karte nach der anderen. Wähle einmal, was du scannst; jede erkannte Karte wird mit diesen Einstellungen hinzugefügt und die Kamera öffnet sich von selbst wieder. " +
            if (g == Game.CYBERPUNK) "Ist eine Karte nicht eindeutig, wählst du das Printing wie gewohnt." else "Karten ohne lesbaren Code werden wie gewohnt nachgefragt."
    }
    override val serialProduct: String = "Produkt"
    override val serialLanguage: String = "Sprache"
    override val anyOption: String = "Egal"
    override val serialStart: String = "Scannen starten"
    override val serialCount: (Int) -> String = { n -> "Serien-Scan · $n ${plural(n, "Karte", "Karten")}" }
    override val serialDone: String = "Fertig"
    override val serialPaused: String = "Pausiert"
    override val serialNextSoon: String = "Kamera öffnet sich gleich wieder…"
    override val serialPause: String = "Pause"
    override val serialContinue: String = "Nächste Karte"
    override val serialUndone: String = "Letzte Karte entfernt"
    override val serialSummary: (Int) -> String = { n -> "Serien-Scan beendet: $n ${plural(n, "Karte", "Karten")} hinzugefügt" }
    override val wishFulfilled: String = "★ Wunschliste: gefunden!"
    override val wishLeft: (Int) -> String = { n -> "★ Wunschliste: noch $n gesucht" }
    override val wishTitle: String = "Wunschliste"
    override val wishThisPrinting: String = "Genau dieses Printing"
    override val wishAnyPrinting: String = "Beliebiges Printing dieser Karte"
    override val wishQty: String = "Gesuchte Anzahl"
    override val wishAdded: (String) -> String = { n -> "$n steht auf deiner Wunschliste" }
    override val wishRemoved: (String) -> String = { n -> "$n von der Wunschliste entfernt" }
    override val wishBadge: (qty: Int, any: Boolean, finish: String) -> String = { q, any, f -> "★ $q" + (if (f.isNotEmpty()) " $f" else "") + if (any) " · beliebig" else "" }
    override val wishButton: String = "Auf die Wunschliste"
    override val wishEmpty: String = "Deine Wunschliste ist leer. Tippe in „Fehlend“ oder „Ganzes Set“ auf ☆ oder nutze den Knopf in den Kartendetails."
    override val tradeEmpty: String = "Nichts zum Tauschen: Kein Printing hat mehr Exemplare, als du behältst."
    override val wishHeader: (String) -> String = { t -> "Suche ($t):" }
    override val tradeHeader: (String) -> String = { t -> "Biete ($t):" }
    override val backupTitle: String = "Backup & Wiederherstellen"
    override val backupBody: String = "Ein Backup enthält alle Binder, Anzahlen, Varianten und Sprachen, deine Wunschliste und deine Einstellungen. Kartenbilder sind nicht dabei; die werden bei Bedarf neu geladen."
    override val backupCreate: String = "Backup erstellen"
    override val backupCreateBody: String = "Speichert eine Datei, z. B. in Downloads oder Google Drive."
    override val backupRestore: String = "Backup wiederherstellen"
    override val backupRestoreBody: String = "Liest eine TCG-Binder-Backup-Datei ein."
    override val restoreAdd: String = "Zum Bestand auf diesem Handy hinzufügen"
    override val restoreReplace: String = "Alles auf diesem Handy ersetzen"
    override val restoreReplaceWarning: String = "Alle Binder, die Wunschliste und die Einstellungen auf diesem Handy werden durch das Backup ersetzt."
    override val backupSaved: String = "Backup gespeichert"
    override val backupFailed: String = "Das Backup konnte nicht gespeichert werden"
    override val restored: (entries: Int, wishes: Int) -> String = { e, w -> "Wiederhergestellt: $e ${plural(e, "Printing", "Printings")}, $w auf der Wunschliste" }
    override val restoreFailed: String = "Diese Datei ist kein TCG-Binder-Backup oder konnte nicht gelesen werden."
    override val exportWish: String = "Wunschliste teilen"
    override val exportWishTrade: String = "Wunsch- & Tauschliste teilen"
    override val exportWishBody: String = "Text für Discord, WhatsApp oder einen Tausch-Thread. Lässt sich als Wunschliste importieren."
    override val importTarget: String = "Importieren in"
    override val importToCollection: String = "Sammlung"
    override val importToWishlist: String = "Wunschliste"
    override val tradeSettingsTitle: String = "Tauschliste"
    override val tradeSettingsNote: String = "Exemplare über der Anzahl, die du behältst (pro Printing und Variante), erscheinen im Reiter „Tausch“."
    override val tradeKeep: String = "Behalten pro Printing"
    override val extrasTitle: String = "Extras pro Binder"
    override val extrasNote: String = "Schalte nur ein, was du brauchst; ausgeschaltete Extras bleiben unsichtbar."
    override val extraLoc: String = "Lagerorte"
    override val extraCond: String = "Zustand (NM, EX …)"
    override val extraBinder: String = "Binder-Ansicht (9 Fächer pro Seite)"
    override val extraBinderDefault: String = "Ordner als Standardansicht (Ganzes Set, Wunschliste, Tausch)"
    override val extraDecks: String = "Decks"
    override val extraReserve: String = "Karten in Decks sind verbaut (nicht zum Tausch)"
    override val conditionTitle: String = "Zustand"
    override val locationTitle: String = "Lagerort"
    override val locationHint: String = "z. B. Ordner 2, Seite 14"
    override val viewGrid: String = "Raster"
    override val viewBinder: String = "Ordner"
    override val page: (Int) -> String = { n -> "Seite $n" }
    override val menuDecks: String = "Decks"
    override val decksTitle: String = "Decks"
    override val decksEmpty: String = "Noch keine Decks. Lege eins aus einer Deckliste an oder füge Karten von Hand hinzu."
    override val deckNew: String = "Neues Deck"
    override val deckName: String = "Deckname"
    override val deckListIntro: (Game) -> String = { g ->
        "Füge eine Deckliste ein oder öffne eine Datei (optional). " + when (g) {
            Game.MAGIC -> "Arena-/Moxfield-Text, mit „Deck“ und „Sideboard“."
            Game.YUGIOH -> ".ydk-Dateien oder Zeilen wie „3 Dark Magician“."
            Game.POKEMON -> "PTCG-Live-Export („4 Pikachu ex SVI 57“) oder Zeilen wie „4 Pikachu“."
            Game.CYBERPUNK -> "Zeilen wie „3x Goro Takemura — Hands Unclean“."
            Game.LORCANA -> "Zeilen wie „4 Elsa - Snow Queen“ (Dreamborn-/Inkable-Export)."
            Game.ONEPIECE -> "Zeilen wie „4xOP01-001“ oder „4 Monkey.D.Luffy“."
            Game.WEISS -> "Zeilen wie „4 UMA/W119-E001“ oder „4 Name“."
        }
    }
    override val deckCreate: String = "Deck anlegen"
    override val deckOpen: String = "Deck öffnen"
    override val deckSummary: (have: Int, total: Int) -> String = { h, t -> "$h / $t Karten in deiner Sammlung" }
    override val deckMissingToWish: String = "Fehlende → Wunschliste"
    override val deckWished: (Int) -> String = { n -> "$n ${plural(n, "Karte", "Karten")} auf die Wunschliste gesetzt" }
    override val deckShare: String = "Liste teilen"
    override val deckAddCard: String = "Karte hinzufügen"
    override val deckSection: (String) -> String = { sec ->
        when (sec) {
            "main" -> "Main Deck"
            "side" -> "Sideboard"
            "extra" -> "Extra Deck"
            "commander" -> "Commander"
            else -> sec
        }
    }
    override val deckOwned: (Int) -> String = { n -> "du hast $n" }
    override val deckPinNote: String = "○ jedes Printing der Karte zählt · 📌 nur dieses Printing zählt (antippen zum Umschalten)."
    override val deckDelete: String = "Deck löschen"
    override val deckDeleteConfirm: (String) -> String = { n -> "„$n“ löschen? Deine Karten bleiben im Binder." }
    override val deckUsage: (owned: Int, used: Int) -> String = { o, u -> "In Decks: $u · du hast $o (alle Printings)" }
    override val extraNotes: String = "Notizen pro Karte"
    override val extraGrade: String = "Grading (PSA, BGS, CGC …)"
    override val extraCardmarket: String = "Cardmarket-Knopf in den Kartendetails"
    override val extraAlmost: String = "„Fast fertig“ in der Statistik"
    override val noteTitle: String = "Notiz"
    override val noteHint: String = "z. B. signiert, vom Turnier XY"
    override val gradeTitle: String = "Grading"
    override val gradeHint: String = "Note, z. B. 10 oder 9.5"
    override val cardmarketButton: String = "Cardmarket"
    override val almostTitle: String = "Fast fertig"
    override val almostLeft: (Int) -> String = { n -> "noch $n" }
    override val menuHistory: String = "Verlauf"
    override val historyTitle: String = "Verlauf"
    override val historyEmpty: String = "Noch keine Änderungen."
    override val historyUndone: String = "Änderung zurückgenommen"
    override val menuPacks: String = "Booster-Tagebuch"
    override val packsTitle: String = "Booster-Tagebuch"
    override val packsSummary: (packs: Int, cards: Int) -> String = { p, c -> "$p Booster · $c ${plural(c, "Karte", "Karten")}" }
    override val packsAverage: (Float) -> String = { a -> String.format(java.util.Locale.GERMAN, "%.1f Karten pro Booster", a) }
    override val packsTopPulls: String = "Beste Pulls"
    override val packsByRarity: String = "Pulls nach Seltenheit"
    override val packsList: String = "Booster"
    override val packsEmpty: String = "Noch keine Booster. Starte einen Serien-Scan mit „Booster öffnen“."
    override val packCards: (Int) -> String = { n -> "$n ${plural(n, "Karte", "Karten")}" }
    override val packDelete: String = "Booster löschen"
    override val packDeleteNote: String = "Nur der Tagebuch-Eintrag wird gelöscht; die Karten bleiben im Binder."
    override val packModeTitle: String = "Booster öffnen"
    override val packModeNote: String = "Merkt sich, welche Karten aus welchem Booster kamen (Booster-Tagebuch). Zwischen zwei Boostern auf „Nächster Booster“ tippen."
    override val packNext: String = "Nächster Booster"
    override val packStatus: (no: Int, cards: Int) -> String = { n, c -> "Booster $n · $c ${plural(c, "Karte", "Karten")}" }
    override val packClosed: (Int) -> String = { n -> "Booster $n gespeichert" }
    override val autoBackupTitle: String = "Automatisches Backup"
    override val autoBackupNote: String = "Speichert ein Backup in einen Ordner deiner Wahl (z. B. Google Drive), wenn du die App öffnest und eins fällig ist."
    override val autoBackupFolder: (String) -> String = { f -> "Ordner: $f (antippen zum Ändern)" }
    override val autoDaily: String = "Täglich"
    override val autoWeekly: String = "Wöchentlich"
    override val autoMonthly: String = "Monatlich"
    override val autoBackupKeep: String = "Anzahl Backups behalten"
    override val autoBackupLast: (String) -> String = { d -> "Letztes Backup: $d" }
    override val autoBackupNever: String = "Noch kein Backup"
    override val autoBackupNow: String = "Jetzt sichern"
    override val autoBackupDone: String = "Backup gespeichert"
    override val autoBackupFailed: String = "Automatisches Backup fehlgeschlagen. Prüfe den Ordner in den Einstellungen."
    override val themeTitle: String = "Design"
    override val themeDark: String = "Dunkel"
    override val themeLight: String = "Hell"
    override val themeSystem: String = "Wie das Handy"
    override val experimentalTitle: String = "Experimentell"
    override val experimentalLive: String = "Live-Scan beim Serien-Scan"
    override val experimentalLiveNote: String = "Die Kamera läuft in der App und fügt jede Karte hinzu, sobald sie erkannt ist. Kein Foto nötig. Ist das aus, bleibt der bisherige Serien-Scan."
    override val menuTrade: String = "Tauschen mit Freund"
    override val menuAchievements: String = "Erfolge"
    override val newSetsFound: (String) -> String = { n -> "Neu in der Datenbank: $n" }
    override val setAlertsTitle: String = "Neue Sets"
    override val setAlertsNote: String = "Tägliche Prüfung im Hintergrund; du bekommst eine Benachrichtigung, wenn in einem deiner Binder ein neues Set erscheint."
    override val newSetsNotifTitle: String = "Neue Sets verfügbar"
    override val achTitle: String = "Erfolge"
    override val achGeneral: String = "Alle Binder"
    override val achText: (key: String, n: Int, game: String) -> Pair<String, String> = { k, n, g ->
        when (k) {
            "copies" -> "$n Karten" to "Besitze insgesamt $n Karten (alle Binder)."
            "printings" -> "$n Printings" to "Besitze $n verschiedene Printings."
            "binders" -> "Allrounder" to "Habe Karten in $n Bindern."
            "packs" -> (if (n == 1) "Erster Booster" else "$n Booster") to "Öffne $n Booster im Booster-Tagebuch."
            "deck" -> "Deckbauer" to "Lege dein erstes Deck an."
            "deckdone" -> "Spielbereit" to "Besitze alle Karten eines Decks."
            "graded" -> "Eingeschweißt" to "Besitze eine gegradete Karte."
            "wishes" -> "Wunschzettel" to "Habe $n Karten auf deinen Wunschlisten."
            "first" -> "Erste Karte" to "Füge deine erste $g-Karte hinzu."
            "gamecopies" -> "$n im Binder" to "Besitze $n $g-Karten."
            "set" -> (if (n == 1) "Set komplett" else "$n Sets komplett") to "Vervollständige $n ${plural(n, "Set", "Sets")} bei $g."
            "rare" -> "Ultra selten" to "Besitze eine Karte der drei höchsten Seltenheiten bei $g."
            "special" -> "Glänzend" to "Besitze eine Foil-/Sonder-Variante bei $g."
            else -> k to ""
        }
    }
    override val tradeTitle: String = "Tauschen mit Freund"
    override val tradeIntro: String = "Vergleiche deine Wunsch- und Tauschliste mit der eines Freundes: Zeig deinen Code, scanne seinen oder füge seine Liste ein."
    override val tradeShowCode: String = "Meinen Code zeigen"
    override val tradeShowCodeBody: String = "Dein Freund scannt ihn in seinem TCG Binder."
    override val tradeScan: String = "Code eines Freundes scannen"
    override val tradeScanBody: String = "Mit der Kamera; funktioniert offline."
    override val tradePaste: String = "Liste einfügen"
    override val tradePasteBody: String = "Eine geteilte Wunsch-/Tauschliste oder ein als Text geschickter Code."
    override val tradeShowNote: String = "Enthält deine Wunsch- und Tauschliste dieses Binders."
    override val tradeKeepNote: (Int) -> String = { k -> "Deine Tauschliste ist aus; angeboten wird alles über $k Exemplar pro Printing." }
    override val tradeCodePart: (Int, Int) -> String = { i, n -> "Code $i von $n – nach dem Scannen weiterblättern" }
    override val tradeShareCode: String = "Code als Text senden"
    override val tradePasteHint: String = "Füge die Liste deines Freundes ein („Suche … / Biete …“) oder seinen Code."
    override val tradeYouGive: String = "Du kannst deinem Freund geben:"
    override val tradeYouGet: String = "Dein Freund kann dir geben:"
    override val tradeNothing: String = "Keine Übereinstimmung."
    override val tradeShareResult: String = "Ergebnis teilen"
    override val tradeCompare: String = "Vergleichen"
    override val tradeBack: String = "Zurück"
    override val tradeBadCode: String = "Das ist kein lesbarer TCG-Binder-Code."
    override val tradeWrongGame: (String) -> String = { g -> "Dieser Code gehört zum $g-Binder. Wechsle zuerst in diesen Binder." }
    override val tradeScanParts: (Int, Int) -> String = { h, n -> "$h von $n Codes gelesen – zeig den nächsten" }
    override val tradeScanHint: String = "Auf den Code deines Freundes richten"
    override val menuProfiles: String = "Profile"
    override val profilesTitle: String = "Profile"
    override val profilesNote: String = "Jedes Profil hat eigene Binder, Kartensprachen, Extras und eine eigene Sammlung, z. B. für dich und dein Kind. Tippe auf ein Profil, um zu wechseln."
    override val profileDefault: String = "Ich"
    override val profileRename: String = "Bearbeiten"
    override val profileNew: String = "Neues Profil"
    override val profileName: String = "Name"
    override val profileNewNote: String = "Das neue Profil startet leer, mit eigener Binder-Auswahl wie beim ersten Start."
    override val profileCreate: String = "Anlegen & wechseln"
    override val profileDelete: (String) -> String = { n -> "Profil „$n“ löschen?" }
    override val profileDeleteNote: String = "Die ganze Sammlung, Wunschliste, Decks und Einstellungen dieses Profils werden gelöscht. Mach vorher ein Backup, wenn du sie behalten willst."
    override val widgetCards: (Int) -> String = { n -> "$n ${plural(n, "Karte", "Karten")}" }
    override val widgetSub: (Int, Int) -> String = { p, w -> "$p ${plural(p, "Printing", "Printings")} · $w gesucht" }
    override val widgetChooseProfile: String = "Welches Profil soll das Widget zeigen?"
    override val experimentalPage: String = "Binder-Seiten scannen"
    override val experimentalPageNote: String = "Eine ganze 9er-Seite fotografieren; die App liest alle Karten auf einmal und zeigt sie zur Kontrolle. + → Binder-Seite scannen."
    override val menuPageScan: String = "Binder-Seite scannen"
    override val pageScanTitle: String = "Binder-Seite scannen"
    override val pageScanNote: String = "Fotografiere eine ganze 9er-Seite gerade von oben, ohne Blitz (die Hüllen spiegeln). Wähle, was auf der Seite ist; unklare Karten kannst du danach korrigieren."
    override val pageScanTake: String = "Foto aufnehmen"
    override val pageScanGallery: String = "Aus Fotos"
    override val pageReading: String = "Seite wird gelesen…"
    override val pageNoText: String = "Auf diesem Foto wurden keine Karten gefunden. Versuche es gerade von oben und mit weniger Spiegelung."
    override val pageReviewTitle: (Int) -> String = { n -> "$n ${plural(n, "Karte", "Karten")} gefunden" }
    override val pageReviewNote: String = "Tippe auf ein Fach, um die Karte zu ändern oder es als leer zu markieren."
    override val pageLegend: String = "Grün: sicher · Gelb: bitte prüfen · Grau: leer"
    override val pageCellEmpty: String = "leer"
    override val pageCellUnknown: String = "nicht erkannt"
    override val pageAdd: (Int) -> String = { n -> "$n hinzufügen" }
    override val pageAddNext: String = "Hinzufügen & nächste Seite"
    override val pageRetake: String = "Neues Foto"
    override val pageEditTitle: (Int) -> String = { n -> "Fach $n" }
    override val pageMarkEmpty: String = "Fach ist leer"
    override val pageAdded: (Int) -> String = { n -> "$n ${plural(n, "Karte", "Karten")} von der Seite hinzugefügt" }
    override val menuGroupCollection: String = "Sammlung"
    override val menuGroupData: String = "Tauschen & Daten"
    override val menuGroupApp: String = "App"
    override val noPicture: String = "Noch kein Bild in der Datenbank"
    override val noDataFrom: (String) -> String = { src -> "$src liefert zu dieser Karte (noch) keine Daten." }
    override val manualEntry: String = "Manuell erfassen"
    override val notInList: String = "Nicht dabei? Manuell erfassen"
    override val manualTitle: String = "Karte manuell erfassen"
    override val manualNote: (String) -> String = { src -> "Wird als nicht verifizierter Platzhalter gespeichert, mit deinem Foto als Bild. TCG Binder prüft täglich, ob $src die Karte kennt, und bietet dann den Wechsel auf die echten Daten an." }
    override val manualName: String = "Kartenname"
    override val manualSet: String = "Set-Code (optional)"
    override val manualNumber: String = "Kartennummer (optional)"
    override val manualRarity: String = "Seltenheit (optional)"
    override val manualType: String = "Kartentyp (optional)"
    override val manualLang: String = "Kartensprache"
    override val unverifiedBadge: String = "UNBESTÄTIGT"
    override val placeholderInfo: (String) -> String = { src -> "Manuell erfasst – nicht verifiziert. $src kennt diese Karte noch nicht; TCG Binder prüft täglich und meldet sich, sobald Daten da sind." }
    override val checkNow: String = "Jetzt prüfen"
    override val checkNothing: String = "Noch nicht in der Datenbank."
    override val foundTitle: String = "Karten jetzt verfügbar"
    override val foundBody: String = "Für manuell erfasste Karten gibt es jetzt Daten. Auf die echten Karten umstellen? Anzahl, Lagerort, Zustand, Notizen, Wunschliste und Decks bleiben erhalten."
    override val switchOver: String = "Umstellen"
    override val later: String = "Später"
    override val switched: (Int) -> String = { n -> if (n == 1) "1 Karte auf die echten Daten umgestellt" else "$n Karten auf die echten Daten umgestellt" }
    override val legendOwn: String = "Eigene Grenze für Legenden"
    override val legendKeep: String = "Behalten pro Legende"
    override val updateTitle: String = "Neue Version verfügbar"
    override val updateBody: (String, String) -> String = { new, old -> "TCG Binder $new ist auf GitHub verfügbar (installiert: $old). Lade die APK auf der Release-Seite herunter und installiere sie über die aktuelle App; deine Sammlung bleibt erhalten." }
    override val updateDownload: String = "Release-Seite öffnen"
    override val updateSkip: String = "Version überspringen"
    override val updateCheckTitle: String = "Nach Updates suchen"
    override val updateCheckNote: String = "Schaut einmal am Tag auf GitHub, ob es eine neuere Version der App gibt."
    override val updateCheckNow: String = "Nach Updates suchen"
    override val updateNone: String = "Du hast die neueste Version."
    override val updateFailed: String = "GitHub ist nicht erreichbar."
    override val liveSoundTitle: String = "Ping-Ton"
    override val liveSoundNote: String = "Kurzer Ton, wenn eine Karte hinzugefügt wurde (richtet sich nach der Benachrichtigungslautstärke)."
    override val liveHold: String = "Karte in den Rahmen halten…"
    override val liveSeen: (String) -> String = { n -> "Erkannt: $n" }
    override val liveNotYet: String = "Noch nicht erkannt – ruhig halten, weniger Spiegelung"
    override val liveTorchOn: String = "Licht an"
    override val liveTorchOff: String = "Licht aus"
    override val liveExperimental: String = "Experimenteller Live-Scan · gleiche Karte erneut: vorher kurz aus dem Bild nehmen"
    override val version: (String) -> String = { v -> "Version $v" }
    override val aboutIntro: String = "Ein Sammlungs-Binder für Sammelkartenspiele. Deine Sammlung wird nur auf diesem Handy gespeichert."
    override val aboutCyberpunk: String = "Kartendaten und Bilder aus der offiziellen Kartendatenbank von Netdeck.gg. Das Cyberpunk Trading Card Game wird von Weird Co. " +
        "unter Lizenz von CD PROJEKT RED produziert. Cyberpunk und Cyberpunk 2077 sind Marken der CD PROJEKT RED S.A. Das Cyberpunk-Universum wurde ursprünglich von Mike Pondsmith erschaffen."
    override val aboutMagic: String = "Kartendaten und Bilder werden von Scryfall bereitgestellt. Magic: The Gathering ist eine Marke von Wizards of the Coast."
    override val aboutYuGiOh: String = "Kartendaten und Bilder werden von YGOPRODeck bereitgestellt. Yu-Gi-Oh! sowie Kartennamen, -texte und Illustrationen gehören Konami und den jeweiligen Inhabern."
    override val aboutPokemon: String = "Kartendaten und Bilder werden von TCGdex bereitgestellt. Pokémon sowie Kartennamen, -texte und Illustrationen gehören Nintendo, Creatures, GAME FREAK und The Pokémon Company."
    override val aboutLorcana: String = "Kartendaten und Bilder werden von Lorcast bereitgestellt. TCG Binder uses trademarks and/or copyrights associated with Disney Lorcana TCG, used under Ravensburger's Community Code Policy. We are expressly prohibited from charging you to use or access this content. TCG Binder is not published, endorsed, or specifically approved by Disney or Ravensburger."
    override val aboutOnePiece: String = "Kartendaten und Bilder werden von der OPTCG API (optcgapi.com) bereitgestellt. One Piece und das One Piece Card Game gehören Eiichiro Oda, Shueisha, Toei Animation und Bandai."
    override val aboutWeiss: String = "Kartendaten aus der Community-Datenbank WeissSchwarz-ENG-DB, Kartenbilder von der offiziellen englischen Weiß-Schwarz-Website. Weiß Schwarz gehört Bushiroad; die Serien auf den Karten gehören ihren jeweiligen Inhabern."
    override val aboutUnofficialTitle: String = "Inoffizielle App"
    override val aboutUnofficialBody: String = "TCG Binder ist eine kostenlose Fan-App. Sie steht in keiner Verbindung zu den hier genannten Firmen und Datenbanken und wird von ihnen nicht unterstützt."
    override val kofi: String = "Unterstütze mich auf Ko-fi ☕"
}

val FrenchStrings: Strings = object : Strings() {
    override val lang: AppLanguage = AppLanguage.FR
    override val welcome: String = "Une seule application pour vos collections de cartes. Scannez vos cartes, comptez chaque impression et voyez ce qui vous manque."
    override val chooseBinders: String = "Quels classeurs voulez-vous ?"
    override val chooseBindersNote: String = "Les classeurs non choisis restent masqués."
    override val start: String = "C’est parti"
    override val changeLater: String = "Vous pourrez activer ou désactiver les classeurs plus tard dans les paramètres."
    override val manageBinders: String = "Gérer les classeurs…"
    override val bindersTitle: String = "Classeurs"
    override val bindersNote: String = "Les classeurs désactivés sont masqués ; leurs cartes restent enregistrées."
    override val topCounts: (printings: Int, copies: Int) -> String = { p, c -> "$p ${plural(p, "impression", "impressions")} · $c ${plural(c, "carte", "cartes")}" }
    override val updating: String = "mise à jour…"
    override val menuScanCamera: String = "Scanner avec l’appareil photo"
    override val menuScanPhotos: String = "Scanner depuis les photos"
    override val menuSearchAdd: String = "Rechercher et ajouter une carte"
    override val menuStats: String = "Statistiques"
    override val menuImport: String = "Importer…"
    override val menuExport: String = "Exporter…"
    override val menuRefresh: String = "Mettre à jour les données"
    override val menuSettings: String = "Paramètres"
    override val menuAbout: String = "À propos"
    override val exportChooser: String = "Exporter la liste de cartes"
    override val search: String = "Rechercher dans vos cartes"
    override val filters: String = "Filtres"
    override val showMine: String = "Les miennes"
    override val showMissing: String = "Manquantes"
    override val showSet: String = "Extension entière"
    override val chooseSet: String = "Choisir une extension"
    override val pickSetFirst: String = "Choisissez une extension pour voir ses cartes."
    override val all: String = "Toutes"
    override val allRarities: String = "Toutes les raretés"
    override val categoryTitle: (Game) -> String = { g ->
        when (g) {
            Game.MAGIC -> "Couleur"
            Game.POKEMON -> "Type"
            Game.YUGIOH -> "Genre de carte"
            Game.CYBERPUNK -> "Édition"
            Game.LORCANA -> "Encre"
            Game.ONEPIECE, Game.WEISS -> "Couleur"
        }
    }
    override val cardType: String = "Type de carte"
    override val specialOnly: (Game) -> String = { g -> if (g == Game.MAGIC) "Foils uniquement" else "Finitions spéciales uniquement" }
    override val sortBy: String = "Trier par"
    override val sortName: String = "A–Z"
    override val sortQty: String = "Plus d’exemplaires"
    override val sortRecent: String = "Plus récentes"
    override val sortSet: String = "Extension et numéro"
    override val sortNumber: String = "Numéro de carte"
    override val sortDex: String = "Numéro du Pokédex"
    override val sortRarity: String = "Rareté"
    override val emptyTitle: String = "Ce classeur est vide"
    override val emptyBody: (Game) -> String = { g ->
        "Touchez + en bas à droite et choisissez « Scanner avec l’appareil photo ». Photographiez une carte, face visible, avec une bonne lumière. " +
            when (g) {
                Game.MAGIC -> "L’application lit le code d’extension et le numéro en bas à gauche (ou le nom) et trouve l’impression exacte."
                Game.YUGIOH -> "L’application lit le code d’extension (p. ex. LOB-FR005) et trouve l’impression exacte."
                Game.POKEMON -> "L’application lit le nom et le numéro en bas (p. ex. 136/189)."
                Game.CYBERPUNK -> "L’application lit le nom de la carte, puis vous choisissez l’impression."
                Game.LORCANA -> "L’application lit la ligne de numéro en bas (p. ex. 125/204 • EN • 11)."
                Game.ONEPIECE -> "L’application lit le numéro en bas à droite (p. ex. OP01-001)."
                Game.WEISS -> "L’application lit le code en bas à gauche (p. ex. UMA/W119-E001)."
            }
    }
    override val scanFirst: String = "Scanner votre première carte"
    override val noMatch: String = "Aucune carte ne correspond à ces filtres."
    override val nothingMissing: String = "Il ne manque rien dans cette extension. Impressionnant !"
    override val noCamera: String = "Aucune application appareil photo trouvée sur ce téléphone"
    override val added: (qty: Int, what: String) -> String = { q, w -> "$q × $w ajouté" }
    override val saved: String = "Enregistré"
    override val deleted: (String) -> String = { n -> "$n supprimé" }
    override val undo: String = "Annuler"
    override val imported: (added: Int, notFound: Int) -> String = { a, nf -> "$a ${plural(a, "carte importée", "cartes importées")}" + if (nf > 0) ", $nf introuvable${if (nf == 1) "" else "s"}" else "" }
    override val csvSaved: String = "Fichier CSV enregistré"
    override val csvFailed: String = "Impossible d’enregistrer le fichier CSV"
    override val csvHeader: List<String> = listOf("Quantité", "Finition", "Nom", "Nom imprimé", "Extension", "Nom de l’extension", "Numéro", "Langue", "Rareté", "Type", "Artiste", "ID", "Emplacement", "État")
    override val setLoadFailed: String = "Impossible de charger cette extension. Vérifiez votre connexion internet."
    override val refreshed: (Int) -> String = { n -> "Données mises à jour ($n ${plural(n, "carte", "cartes")})" }
    override val refreshFailed: String = "Impossible de mettre à jour les données. Vérifiez votre connexion internet."
    override val readingTitle: String = "Lecture de la carte…"
    override val readingBody: String = "Recherche du code, du numéro et du nom"
    override val scanFoundTitle: String = "Est-ce votre carte ?"
    override val scanNotFoundTitle: String = "Carte non reconnue"
    override val scanNoMatch: String = "Impossible de lire la carte. Saisissez son nom ci-dessous ou reprenez la photo de plus près avec moins de reflets."
    override val exactFound: String = "Impression exacte trouvée grâce au code sur la carte."
    override val checkPrinting: String = "Trouvée par le nom – vérifiez l’impression."
    override val whichCard: String = "De quelle carte s’agit-il ?"
    override val addTitle: String = "Ajouter une carte"
    override val cardName: (Game) -> String = { g -> if (g == Game.MAGIC) "Nom de la carte (anglais)" else "Nom de la carte" }
    override val lookupFailed: String = "Impossible de charger cette carte. Vérifiez votre connexion internet."
    override val noSuggestions: String = "Aucune carte avec ce nom."
    override val otherCard: String = "Une autre carte"
    override val printingsTitle: (Int) -> String = { n -> "Impression ($n)" }
    override val printingsFailed: String = "Impossible de charger les autres impressions."
    override val finishTitle: String = "Finition"
    override val copiesToAdd: String = "Exemplaires à ajouter"
    override val ownWillBe: (owned: Int, after: Int, finish: String) -> String = { o, a, f -> "Vous en avez $o ($f), ce sera $a" }
    override val add: String = "Ajouter"
    override val addAndNext: String = "Ajouter et scanner la suivante"
    override val cancel: String = "Annuler"
    override val flip: String = "Voir l’autre face"
    override val legendNoCost: String = "Légende sans Go Solo : elle ne se joue pas pour un coût et n’a pas de puissance."
    override val rulesTextTitle: String = "Texte de la carte"
    override val printedTextTitle: (String) -> String = { l -> "Texte imprimé ($l)" }
    override val youOwnTitle: String = "Vos exemplaires"
    override val otherPrintings: (Int) -> String = { n -> "Impressions ($n)" }
    override val showAllPrintings: (Int) -> String = { n -> "Afficher les $n" }
    override val close: String = "Fermer"
    override val edit: String = "Modifier"
    override val addOne: String = "Ajouter 1"
    override val editTitle: (String) -> String = { n -> "Modifier $n" }
    override val finishNotAvailable: String = "En rouge : cette impression n’existe pas dans cette finition ; ces exemplaires passent à sa première finition."
    override val printing: String = "Impression"
    override val mergeNote: String = "Vous avez déjà cette impression ; les quantités seront additionnées."
    override val delete: String = "Supprimer"
    override val save: String = "Enregistrer"
    override val searchSets: String = "Rechercher une extension"
    override val loadingSets: String = "Chargement des extensions…"
    override val setsFailed: String = "Impossible de charger la liste des extensions."
    override val yourSets: String = "Vos extensions"
    override val allSetsOption: (wholeGame: Boolean) -> String = { w -> if (w) "Jeu complet (toutes les extensions)" else "Toutes vos extensions" }
    override val allSetsNote: (wholeGame: Boolean) -> String = { w ->
        if (w) "Toutes les cartes du jeu. La première fois, toutes les listes sont chargées ; cela peut prendre une minute."
        else "Toutes les extensions dont vous avez des cartes. Le jeu complet compte trop de cartes pour le téléphone."
    }
    override val loadingSetsProgress: (done: Int, total: Int) -> String = { d, t -> "Chargement des extensions… $d / $t" }
    override val wholeGameTitle: String = "Jeu complet"
    override val allSets: String = "Toutes les extensions"
    override val cardsInSet: (Int) -> String = { n -> "$n cartes" }
    override val statCards: String = "Cartes"
    override val statPrintings: String = "Impressions"
    override val statCopies: String = "Exemplaires"
    override val statSpecial: (Game) -> String = { g -> if (g == Game.MAGIC) "Foils" else "Spéciales" }
    override val statsEmpty: String = "Ajoutez des cartes pour voir les statistiques."
    override val setProgressTitle: String = "Progression par extension"
    override val setProgressNote: String = "Toutes les langues et finitions comptent. Touchez une extension pour voir ce qui manque."
    override val byRarity: String = "Exemplaires par rareté"
    override val byCategory: (Game) -> String = { g ->
        when (g) {
            Game.MAGIC -> "Exemplaires par couleur"
            Game.POKEMON -> "Exemplaires par type"
            Game.YUGIOH -> "Exemplaires par genre"
            Game.CYBERPUNK -> "Exemplaires par édition"
            Game.LORCANA -> "Exemplaires par encre"
            Game.ONEPIECE, Game.WEISS -> "Exemplaires par couleur"
        }
    }
    override val appLanguage: String = "Langue de l’application"
    override val cardLanguagesTitle: (String) -> String = { t -> "Langues des cartes · $t" }
    override val cardLanguagesNote: String = "Les impressions dans ces langues sont proposées lors de l’ajout et de la modification. Anglais par défaut."
    override val importTitle: String = "Importer une liste de cartes"
    override val importIntro: String = "Collez une liste, une ligne par impression :"
    override val importOptional: (Game) -> String = { g ->
        if (g == Game.CYBERPUNK) "Le format d’export du Night City Binder. Tout ce qui est entre crochets est facultatif."
        else "(SET) et le numéro sont facultatifs ; sans eux, la carte est cherchée par son nom. *F* foil, *E* etched, *R* reverse holo, *H* holo, *1st* 1re édition, [FR] langue."
    }
    override val openTextFile: String = "Ouvrir un fichier texte…"
    override val cardList: String = "Liste de cartes"
    override val recognised: (lines: Int, skipped: Int) -> String = { l, sk -> "$l ${plural(l, "ligne reconnue", "lignes reconnues")}" + if (sk > 0) ", $sk non comprises" else "" }
    override val importing: (done: Int, total: Int) -> String = { d, t -> "Recherche des cartes… $d / $t" }
    override val importAdd: String = "Ajouter à ce classeur"
    override val importReplace: String = "Remplacer ce classeur par la liste"
    override val importReplaceWarning: String = "Les cartes de ce classeur seront supprimées une fois la liste trouvée."
    override val importButton: String = "Importer"
    override val importFailed: String = "L’import a échoué. Vérifiez votre connexion internet et réessayez."
    override val importResult: (Int) -> String = { n -> "$n ${plural(n, "carte importée", "cartes importées")}." }
    override val notFoundTitle: (Int) -> String = { n -> "$n ${plural(n, "ligne introuvable", "lignes introuvables")} :" }
    override val fileReadError: String = "Impossible de lire ce fichier."
    override val formatText: String = "Texte"
    override val formatCsv: String = "Fichier CSV"
    override val importCsvIntro: String = "Ouvrez un fichier CSV, p. ex. un export CSV de TCG Binder ou une liste d’une autre application de collection. Une colonne de nom est nécessaire ; quantité, extension, numéro, finition et langue sont utilisés s’ils sont présents."
    override val openCsvFile: String = "Ouvrir un fichier CSV…"
    override val csvNoColumns: String = "Aucune colonne de nom trouvée dans ce fichier. La première ligne doit contenir les noms des colonnes."
    override val exportTitle: String = "Exporter ce classeur"
    override val exportTextBody: String = "Une liste de cartes à partager ou coller, une ligne par impression. Peut être réimportée."
    override val exportCsvBody: String = "Un tableau pour Excel, Numbers ou Google Sheets. Peut être réimporté."
    override val menuSerial: String = "Scan en série"
    override val menuBackup: String = "Sauvegarde et restauration"
    override val showWish: String = "Liste de souhaits"
    override val showTrade: String = "Échange"
    override val serialTitle: String = "Scan en série"
    override val serialNote: (Game) -> String = { g ->
        "Scannez les cartes l’une après l’autre. Choisissez une fois ce que vous scannez ; chaque carte reconnue est ajoutée avec ces réglages et l’appareil photo se rouvre tout seul. " +
            if (g == Game.CYBERPUNK) "Si une carte n’est pas claire, vous choisissez l’impression comme d’habitude." else "Les cartes sans code lisible sont demandées comme d’habitude."
    }
    override val serialProduct: String = "Produit"
    override val serialLanguage: String = "Langue"
    override val anyOption: String = "Peu importe"
    override val serialStart: String = "Commencer"
    override val serialCount: (Int) -> String = { n -> "Scan en série · $n ${plural(n, "carte", "cartes")}" }
    override val serialDone: String = "Terminer"
    override val serialPaused: String = "En pause"
    override val serialNextSoon: String = "L’appareil photo se rouvre dans un instant…"
    override val serialPause: String = "Pause"
    override val serialContinue: String = "Carte suivante"
    override val serialUndone: String = "Dernière carte retirée"
    override val serialSummary: (Int) -> String = { n -> "Scan en série terminé : $n ${plural(n, "carte ajoutée", "cartes ajoutées")}" }
    override val wishFulfilled: String = "★ liste de souhaits : trouvée !"
    override val wishLeft: (Int) -> String = { n -> "★ liste de souhaits : encore $n" }
    override val wishTitle: String = "Liste de souhaits"
    override val wishThisPrinting: String = "Exactement cette impression"
    override val wishAnyPrinting: String = "N’importe quelle impression de cette carte"
    override val wishQty: String = "Exemplaires recherchés"
    override val wishAdded: (String) -> String = { n -> "$n est sur votre liste de souhaits" }
    override val wishRemoved: (String) -> String = { n -> "$n retiré de la liste de souhaits" }
    override val wishBadge: (qty: Int, any: Boolean, finish: String) -> String = { q, any, f -> "★ $q" + (if (f.isNotEmpty()) " $f" else "") + if (any) " · toutes" else "" }
    override val wishButton: String = "Ajouter à la liste de souhaits"
    override val wishEmpty: String = "Votre liste de souhaits est vide. Touchez ☆ sur une carte dans « Manquantes » ou « Extension entière », ou utilisez le bouton dans les détails."
    override val tradeEmpty: String = "Rien à échanger : aucune impression n’a plus d’exemplaires que ce que vous gardez."
    override val wishHeader: (String) -> String = { t -> "Recherche ($t) :" }
    override val tradeHeader: (String) -> String = { t -> "Propose ($t) :" }
    override val backupTitle: String = "Sauvegarde et restauration"
    override val backupBody: String = "Une sauvegarde contient tous les classeurs, quantités, finitions et langues, votre liste de souhaits et vos paramètres. Les images ne sont pas incluses ; elles sont rechargées au besoin."
    override val backupCreate: String = "Créer une sauvegarde"
    override val backupCreateBody: String = "Enregistre un fichier, p. ex. dans Téléchargements ou Google Drive."
    override val backupRestore: String = "Restaurer une sauvegarde"
    override val backupRestoreBody: String = "Lit un fichier de sauvegarde TCG Binder."
    override val restoreAdd: String = "Ajouter à ce qui est sur ce téléphone"
    override val restoreReplace: String = "Tout remplacer sur ce téléphone"
    override val restoreReplaceWarning: String = "Tous les classeurs, la liste de souhaits et les paramètres de ce téléphone seront remplacés par la sauvegarde."
    override val backupSaved: String = "Sauvegarde enregistrée"
    override val backupFailed: String = "Impossible d’enregistrer la sauvegarde"
    override val restored: (entries: Int, wishes: Int) -> String = { e, w -> "Restauré : $e ${plural(e, "impression", "impressions")}, $w sur la liste de souhaits" }
    override val restoreFailed: String = "Ce fichier n’est pas une sauvegarde TCG Binder ou n’a pas pu être lu."
    override val exportWish: String = "Partager la liste de souhaits"
    override val exportWishTrade: String = "Partager souhaits et échanges"
    override val exportWishBody: String = "Texte pour Discord, WhatsApp ou un fil d’échange. Peut être importé comme liste de souhaits."
    override val importTarget: String = "Importer dans"
    override val importToCollection: String = "Collection"
    override val importToWishlist: String = "Liste de souhaits"
    override val tradeSettingsTitle: String = "Liste d’échange"
    override val tradeSettingsNote: String = "Les exemplaires au-delà du nombre gardé (par impression et finition) apparaissent dans « Échange »."
    override val tradeKeep: String = "Garder par impression"
    override val extrasTitle: String = "Options par classeur"
    override val extrasNote: String = "N’activez que ce dont vous avez besoin ; les options désactivées restent invisibles."
    override val extraLoc: String = "Emplacements"
    override val extraCond: String = "État (NM, EX …)"
    override val extraBinder: String = "Vue classeur (9 pochettes par page)"
    override val extraBinderDefault: String = "Classeur comme vue de départ (extension, souhaits, échange)"
    override val extraDecks: String = "Decks"
    override val extraReserve: String = "Les cartes des decks sont réservées (pas d’échange)"
    override val conditionTitle: String = "État"
    override val locationTitle: String = "Emplacement"
    override val locationHint: String = "p. ex. Classeur 2, page 14"
    override val viewGrid: String = "Grille"
    override val viewBinder: String = "Classeur"
    override val page: (Int) -> String = { n -> "Page $n" }
    override val menuDecks: String = "Decks"
    override val decksTitle: String = "Decks"
    override val decksEmpty: String = "Pas encore de deck. Créez-en un à partir d’une liste ou ajoutez des cartes à la main."
    override val deckNew: String = "Nouveau deck"
    override val deckName: String = "Nom du deck"
    override val deckListIntro: (Game) -> String = { g ->
        "Collez une liste de deck ou ouvrez un fichier (facultatif). " + when (g) {
            Game.MAGIC -> "Texte Arena / Moxfield, avec « Deck » et « Sideboard »."
            Game.YUGIOH -> "Fichiers .ydk ou lignes comme « 3 Dark Magician »."
            Game.POKEMON -> "Export PTCG Live (« 4 Pikachu ex SVI 57 ») ou lignes comme « 4 Pikachu »."
            Game.CYBERPUNK -> "Lignes comme « 3x Goro Takemura — Hands Unclean »."
            Game.LORCANA -> "Lignes comme « 4 Elsa - Snow Queen » (export Dreamborn / Inkable)."
            Game.ONEPIECE -> "Lignes comme « 4xOP01-001 » ou « 4 Monkey.D.Luffy »."
            Game.WEISS -> "Lignes comme « 4 UMA/W119-E001 » ou « 4 Name »."
        }
    }
    override val deckCreate: String = "Créer le deck"
    override val deckOpen: String = "Ouvrir le deck"
    override val deckSummary: (have: Int, total: Int) -> String = { h, t -> "$h / $t cartes dans votre collection" }
    override val deckMissingToWish: String = "Manquantes → souhaits"
    override val deckWished: (Int) -> String = { n -> "$n ${plural(n, "carte ajoutée", "cartes ajoutées")} à la liste de souhaits" }
    override val deckShare: String = "Partager la liste"
    override val deckAddCard: String = "Ajouter une carte"
    override val deckSection: (String) -> String = { sec ->
        when (sec) {
            "main" -> "Deck principal"
            "side" -> "Réserve"
            "extra" -> "Extra deck"
            "commander" -> "Commandant"
            else -> sec
        }
    }
    override val deckOwned: (Int) -> String = { n -> "vous en avez $n" }
    override val deckPinNote: String = "○ toute impression de la carte compte · 📌 seule cette impression compte (toucher pour changer)."
    override val deckDelete: String = "Supprimer le deck"
    override val deckDeleteConfirm: (String) -> String = { n -> "Supprimer « $n » ? Vos cartes restent dans le classeur." }
    override val deckUsage: (owned: Int, used: Int) -> String = { o, u -> "Dans les decks : $u · vous en avez $o (toutes impressions)" }
    override val extraNotes: String = "Notes par carte"
    override val extraGrade: String = "Gradation (PSA, BGS, CGC …)"
    override val extraCardmarket: String = "Bouton Cardmarket dans les détails"
    override val extraAlmost: String = "« Presque complètes » dans les statistiques"
    override val noteTitle: String = "Note"
    override val noteHint: String = "p. ex. signée, du tournoi XY"
    override val gradeTitle: String = "Gradation"
    override val gradeHint: String = "Note, p. ex. 10 ou 9.5"
    override val cardmarketButton: String = "Cardmarket"
    override val almostTitle: String = "Presque complètes"
    override val almostLeft: (Int) -> String = { n -> "encore $n" }
    override val menuHistory: String = "Historique"
    override val historyTitle: String = "Historique"
    override val historyEmpty: String = "Aucun changement pour l’instant."
    override val historyUndone: String = "Changement annulé"
    override val menuPacks: String = "Journal des boosters"
    override val packsTitle: String = "Journal des boosters"
    override val packsSummary: (packs: Int, cards: Int) -> String = { p, c -> "$p ${plural(p, "booster", "boosters")} · $c ${plural(c, "carte", "cartes")}" }
    override val packsAverage: (Float) -> String = { a -> String.format(java.util.Locale.FRENCH, "%.1f cartes par booster", a) }
    override val packsTopPulls: String = "Meilleures cartes"
    override val packsByRarity: String = "Cartes par rareté"
    override val packsList: String = "Boosters"
    override val packsEmpty: String = "Pas encore de booster. Lancez un scan en série avec « Ouvrir des boosters »."
    override val packCards: (Int) -> String = { n -> "$n ${plural(n, "carte", "cartes")}" }
    override val packDelete: String = "Supprimer le booster"
    override val packDeleteNote: String = "Seule l’entrée du journal est supprimée ; les cartes restent dans le classeur."
    override val packModeTitle: String = "Ouvrir des boosters"
    override val packModeNote: String = "Retient quelles cartes viennent de quel booster (journal). Touchez « Booster suivant » entre deux boosters."
    override val packNext: String = "Booster suivant"
    override val packStatus: (no: Int, cards: Int) -> String = { n, c -> "Booster $n · $c ${plural(c, "carte", "cartes")}" }
    override val packClosed: (Int) -> String = { n -> "Booster $n enregistré" }
    override val autoBackupTitle: String = "Sauvegarde automatique"
    override val autoBackupNote: String = "Enregistre une sauvegarde dans un dossier de votre choix (p. ex. Google Drive) à l’ouverture de l’app, quand elle est due."
    override val autoBackupFolder: (String) -> String = { f -> "Dossier : $f (toucher pour changer)" }
    override val autoDaily: String = "Quotidienne"
    override val autoWeekly: String = "Hebdomadaire"
    override val autoMonthly: String = "Mensuelle"
    override val autoBackupKeep: String = "Sauvegardes à garder"
    override val autoBackupLast: (String) -> String = { d -> "Dernière sauvegarde : $d" }
    override val autoBackupNever: String = "Pas encore de sauvegarde"
    override val autoBackupNow: String = "Sauvegarder maintenant"
    override val autoBackupDone: String = "Sauvegarde enregistrée"
    override val autoBackupFailed: String = "La sauvegarde automatique a échoué. Vérifiez le dossier dans les paramètres."
    override val themeTitle: String = "Apparence"
    override val themeDark: String = "Sombre"
    override val themeLight: String = "Clair"
    override val themeSystem: String = "Comme le téléphone"
    override val experimentalTitle: String = "Expérimental"
    override val experimentalLive: String = "Scan en direct pour le scan en série"
    override val experimentalLiveNote: String = "L’appareil photo fonctionne dans l’app et ajoute chaque carte dès qu’elle est reconnue. Pas besoin de photo. Désactivé, le scan en série habituel reste."
    override val menuTrade: String = "Échanger avec un ami"
    override val menuAchievements: String = "Succès"
    override val newSetsFound: (String) -> String = { n -> "Nouveau dans la base : $n" }
    override val setAlertsTitle: String = "Nouvelles extensions"
    override val setAlertsNote: String = "Vérification quotidienne en arrière-plan ; une notification quand une nouvelle extension apparaît dans un de vos classeurs."
    override val newSetsNotifTitle: String = "Nouvelles extensions disponibles"
    override val achTitle: String = "Succès"
    override val achGeneral: String = "Tous les classeurs"
    override val achText: (key: String, n: Int, game: String) -> Pair<String, String> = { k, n, g ->
        when (k) {
            "copies" -> "$n cartes" to "Possédez $n cartes au total (tous les classeurs)."
            "printings" -> "$n impressions" to "Possédez $n impressions différentes."
            "binders" -> "Polyvalent" to "Ayez des cartes dans $n classeurs."
            "packs" -> (if (n == 1) "Premier booster" else "$n boosters") to "Ouvrez $n ${plural(n, "booster", "boosters")} dans le journal."
            "deck" -> "Constructeur" to "Créez votre premier deck."
            "deckdone" -> "Prêt à jouer" to "Possédez toutes les cartes d’un deck."
            "graded" -> "Sous coque" to "Possédez une carte gradée."
            "wishes" -> "Liste au père Noël" to "Ayez $n cartes sur vos listes de souhaits."
            "first" -> "Première carte" to "Ajoutez votre première carte $g."
            "gamecopies" -> "$n dans le classeur" to "Possédez $n cartes $g."
            "set" -> (if (n == 1) "Extension complète" else "$n extensions complètes") to "Complétez $n ${plural(n, "extension", "extensions")} de $g."
            "rare" -> "Ultra rare" to "Possédez une carte des trois plus hautes raretés de $g."
            "special" -> "Brillante" to "Possédez une carte foil / finition spéciale de $g."
            else -> k to ""
        }
    }
    override val tradeTitle: String = "Échanger avec un ami"
    override val tradeIntro: String = "Comparez votre liste de souhaits et d’échange avec celle d’un ami : montrez votre code, scannez le sien ou collez sa liste."
    override val tradeShowCode: String = "Montrer mon code"
    override val tradeShowCodeBody: String = "Votre ami le scanne dans son TCG Binder."
    override val tradeScan: String = "Scanner le code d’un ami"
    override val tradeScanBody: String = "Avec l’appareil photo ; fonctionne hors ligne."
    override val tradePaste: String = "Coller une liste"
    override val tradePasteBody: String = "Une liste de souhaits/d’échange partagée ou un code envoyé en texte."
    override val tradeShowNote: String = "Contient votre liste de souhaits et d’échange de ce classeur."
    override val tradeKeepNote: (Int) -> String = { k -> "Votre liste d’échange est désactivée ; tout au-delà de $k exemplaire par impression est proposé." }
    override val tradeCodePart: (Int, Int) -> String = { i, n -> "Code $i sur $n – passez au suivant après le scan" }
    override val tradeShareCode: String = "Envoyer le code en texte"
    override val tradePasteHint: String = "Collez la liste de votre ami (« Recherche … / Propose … ») ou son code."
    override val tradeYouGive: String = "Vous pouvez donner à votre ami :"
    override val tradeYouGet: String = "Votre ami peut vous donner :"
    override val tradeNothing: String = "Aucune correspondance."
    override val tradeShareResult: String = "Partager le résultat"
    override val tradeCompare: String = "Comparer"
    override val tradeBack: String = "Retour"
    override val tradeBadCode: String = "Ce n’est pas un code TCG Binder lisible."
    override val tradeWrongGame: (String) -> String = { g -> "Ce code est pour le classeur $g. Passez d’abord à ce classeur." }
    override val tradeScanParts: (Int, Int) -> String = { h, n -> "$h sur $n codes lus – montrez le suivant" }
    override val tradeScanHint: String = "Visez le code de votre ami"
    override val menuProfiles: String = "Profils"
    override val profilesTitle: String = "Profils"
    override val profilesNote: String = "Chaque profil a ses propres classeurs, langues, options et sa collection, p. ex. pour vous et votre enfant. Touchez un profil pour changer."
    override val profileDefault: String = "Moi"
    override val profileRename: String = "Modifier"
    override val profileNew: String = "Nouveau profil"
    override val profileName: String = "Nom"
    override val profileNewNote: String = "Le nouveau profil démarre vide, avec son propre choix de classeurs."
    override val profileCreate: String = "Créer et changer"
    override val profileDelete: (String) -> String = { n -> "Supprimer le profil « $n » ?" }
    override val profileDeleteNote: String = "Toute sa collection, sa liste de souhaits, ses decks et ses paramètres seront supprimés. Faites d’abord une sauvegarde si vous voulez les garder."
    override val widgetCards: (Int) -> String = { n -> "$n ${plural(n, "carte", "cartes")}" }
    override val widgetSub: (Int, Int) -> String = { p, w -> "$p ${plural(p, "impression", "impressions")} · $w recherchées" }
    override val widgetChooseProfile: String = "Quel profil le widget doit-il afficher ?"
    override val experimentalPage: String = "Scanner des pages de classeur"
    override val experimentalPageNote: String = "Photographiez une page de 9 pochettes ; l’app lit toutes les cartes d’un coup et les montre pour vérification. + → Scanner une page de classeur."
    override val menuPageScan: String = "Scanner une page de classeur"
    override val pageScanTitle: String = "Scanner une page de classeur"
    override val pageScanNote: String = "Photographiez une page entière bien de face, sans flash (les pochettes reflètent). Choisissez ce qui est sur la page ; les cartes incertaines se corrigent ensuite."
    override val pageScanTake: String = "Prendre la photo"
    override val pageScanGallery: String = "Depuis les photos"
    override val pageReading: String = "Lecture de la page…"
    override val pageNoText: String = "Aucune carte trouvée sur cette photo. Réessayez bien de face, avec moins de reflets."
    override val pageReviewTitle: (Int) -> String = { n -> "$n ${plural(n, "carte trouvée", "cartes trouvées")}" }
    override val pageReviewNote: String = "Touchez une pochette pour changer la carte ou la marquer vide."
    override val pageLegend: String = "Vert : sûr · Jaune : à vérifier · Gris : vide"
    override val pageCellEmpty: String = "vide"
    override val pageCellUnknown: String = "non reconnue"
    override val pageAdd: (Int) -> String = { n -> "Ajouter $n" }
    override val pageAddNext: String = "Ajouter et page suivante"
    override val pageRetake: String = "Nouvelle photo"
    override val pageEditTitle: (Int) -> String = { n -> "Pochette $n" }
    override val pageMarkEmpty: String = "Pochette vide"
    override val pageAdded: (Int) -> String = { n -> "$n ${plural(n, "carte ajoutée", "cartes ajoutées")} depuis la page" }
    override val menuGroupCollection: String = "Collection"
    override val menuGroupData: String = "Échanges et données"
    override val menuGroupApp: String = "Application"
    override val noPicture: String = "Pas encore d’image dans la base"
    override val noDataFrom: (String) -> String = { src -> "$src n’a pas (encore) de données pour cette carte." }
    override val manualEntry: String = "Saisir à la main"
    override val notInList: String = "Absente ? La saisir à la main"
    override val manualTitle: String = "Saisir une carte à la main"
    override val manualNote: (String) -> String = { src -> "Enregistrée comme fiche provisoire non vérifiée, avec votre photo comme image. TCG Binder vérifie chaque jour si $src connaît la carte et propose alors de passer aux vraies données." }
    override val manualName: String = "Nom de la carte"
    override val manualSet: String = "Code d’extension (facultatif)"
    override val manualNumber: String = "Numéro de carte (facultatif)"
    override val manualRarity: String = "Rareté (facultatif)"
    override val manualType: String = "Type de carte (facultatif)"
    override val manualLang: String = "Langue de la carte"
    override val unverifiedBadge: String = "NON VÉRIFIÉE"
    override val placeholderInfo: (String) -> String = { src -> "Saisie à la main – non vérifiée. $src ne connaît pas encore cette carte ; TCG Binder vérifie chaque jour et vous prévient dès que des données existent." }
    override val checkNow: String = "Vérifier maintenant"
    override val checkNothing: String = "Pas encore dans la base."
    override val foundTitle: String = "Cartes maintenant disponibles"
    override val foundBody: String = "Des données existent maintenant pour des cartes saisies à la main. Passer aux vraies cartes ? Quantités, emplacement, état, notes, liste de souhaits et decks sont conservés."
    override val switchOver: String = "Remplacer"
    override val later: String = "Plus tard"
    override val switched: (Int) -> String = { n -> if (n == 1) "1 carte passée aux vraies données" else "$n cartes passées aux vraies données" }
    override val legendOwn: String = "Limite propre pour les Légendes"
    override val legendKeep: String = "Garder par Légende"
    override val updateTitle: String = "Nouvelle version disponible"
    override val updateBody: (String, String) -> String = { new, old -> "TCG Binder $new est disponible sur GitHub (installée : $old). Téléchargez l’APK sur la page de la version et installez-la par-dessus l’app actuelle ; votre collection est conservée." }
    override val updateDownload: String = "Ouvrir la page de la version"
    override val updateSkip: String = "Ignorer cette version"
    override val updateCheckTitle: String = "Rechercher des mises à jour"
    override val updateCheckNote: String = "Vérifie une fois par jour sur GitHub s’il existe une version plus récente de l’app."
    override val updateCheckNow: String = "Rechercher des mises à jour"
    override val updateNone: String = "Vous avez la dernière version."
    override val updateFailed: String = "Impossible de joindre GitHub."
    override val liveSoundTitle: String = "Son de confirmation"
    override val liveSoundNote: String = "Petit son quand une carte est ajoutée (suit le volume des notifications)."
    override val liveHold: String = "Tenez une carte dans le cadre…"
    override val liveSeen: (String) -> String = { n -> "Reconnue : $n" }
    override val liveNotYet: String = "Pas encore reconnue – ne bougez pas, moins de reflets"
    override val liveTorchOn: String = "Lumière"
    override val liveTorchOff: String = "Éteindre"
    override val liveExperimental: String = "Scan en direct expérimental · retirez la carte avant de scanner la même à nouveau"
    override val version: (String) -> String = { v -> "Version $v" }
    override val aboutIntro: String = "Un classeur de collection pour les jeux de cartes à collectionner. Votre collection est enregistrée uniquement sur ce téléphone."
    override val aboutCyberpunk: String = "Données et images issues de la base de cartes officielle de Netdeck.gg. Le Cyberpunk Trading Card Game est produit par Weird Co. " +
        "sous licence de CD PROJEKT RED. Cyberpunk et Cyberpunk 2077 sont des marques de CD PROJEKT RED S.A. L’univers Cyberpunk a été créé à l’origine par Mike Pondsmith."
    override val aboutMagic: String = "Données et images fournies par Scryfall. Magic: The Gathering est une marque de Wizards of the Coast."
    override val aboutYuGiOh: String = "Données et images fournies par YGOPRODeck. Yu-Gi-Oh! ainsi que les noms, textes et illustrations des cartes appartiennent à Konami et à leurs propriétaires respectifs."
    override val aboutPokemon: String = "Données et images fournies par TCGdex. Pokémon ainsi que les noms, textes et illustrations des cartes appartiennent à Nintendo, Creatures, GAME FREAK et The Pokémon Company."
    override val aboutLorcana: String = "Données et images fournies par Lorcast. TCG Binder uses trademarks and/or copyrights associated with Disney Lorcana TCG, used under Ravensburger's Community Code Policy. We are expressly prohibited from charging you to use or access this content. TCG Binder is not published, endorsed, or specifically approved by Disney or Ravensburger."
    override val aboutOnePiece: String = "Données et images fournies par l’OPTCG API (optcgapi.com). One Piece et le One Piece Card Game appartiennent à Eiichiro Oda, Shueisha, Toei Animation et Bandai."
    override val aboutWeiss: String = "Données de la base communautaire WeissSchwarz-ENG-DB, images du site officiel anglais de Weiß Schwarz. Weiß Schwarz appartient à Bushiroad ; les séries des cartes appartiennent à leurs propriétaires respectifs."
    override val aboutUnofficialTitle: String = "Application non officielle"
    override val aboutUnofficialBody: String = "TCG Binder est une application de fan gratuite, sans lien avec les sociétés et bases de données citées ici, ni approuvée par elles."
    override val kofi: String = "Me soutenir sur Ko-fi ☕"
}

fun stringsFor(l: AppLanguage): Strings = when (l) {
    AppLanguage.EN -> EnglishStrings
    AppLanguage.DE -> GermanStrings
    AppLanguage.FR -> FrenchStrings
}

val LocalStrings = staticCompositionLocalOf { EnglishStrings }
