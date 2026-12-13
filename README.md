# TCG Binder

One Android app for your trading card collections, with a binder for each game:
**Cyberpunk TCG, Magic: The Gathering, Yu-Gi-Oh!, Pokémon TCG, Disney Lorcana, One Piece Card Game and Weiß Schwarz.**

- **First start:** choose which binders you want (and the app language). Binders you don't choose stay hidden; switch them on or off later in Settings.
- **Switching binders:** tap the binder name at the top; a dropdown lists your binders. Each binder has its own colour scheme. The names are plain lettering, not the official logos (those are trademarks).
- **Scan:** tap **+** (bottom right) → Scan with camera. Text recognition runs on the phone; then the app finds the card:
  - Magic: set code + collector number + language at the bottom left (e.g. `BLB • EN`) → exact printing; otherwise the name.
  - Yu-Gi-Oh!: set code (e.g. `LOB-DE005`) → exact printing and language; otherwise the name.
  - Pokémon: name + number at the bottom (e.g. `136/189`) → exact card; otherwise the name.
  - Cyberpunk: the card name (from the full card list on the phone); then pick the printing.
- **Printings, finishes, languages:** every printing is counted separately, with separate counters per finish (Magic: normal/foil/etched; Pokémon: normal/reverse holo/holo/1st edition; Yu-Gi-Oh!: unlimited/1st edition). Card languages per game in Settings (English by default).
- **Mine / Missing / Whole set:** "Missing" shows the cards of a set you don't own yet (any language or finish counts).
- **Filters:** rarity on the start page; colour / type / card kind / edition, card type, special finishes and sorting (name, copies, newest, set & number, card number, Pokédex number for Pokémon, rarity) under "Filters".
- **Card details:** full card image, stats (cost, power, ATK/DEF, HP …), card text, printed text for other languages, your copies per finish, all printings with your amounts.
- **Statistics:** cards, printings, copies; completion per set (tap a set to see what's missing); copies by rarity and by colour/type.
- **Import / export:** menu → Import… / Export…, then choose **Text** or **CSV file**.
  - Text: one line per printing, to share or paste:
    ```
    2 Lightning Bolt (M10) 146 *F*
    3 Dark Magician (LOB) EN005 *1st* [DE]
    2 Furret (SWSH3) 136 *R*
    3x Goro Takemura — Hands Unclean (Legend) [Beta | Box Toppers — Beta | #β003 | EN]
    ```
    The Cyberpunk binder uses the Night City Binder format and the Magic binder the MtG Binder / Moxfield format, so exports from the old apps can be imported directly.
  - CSV: a table for Excel, Numbers or Google Sheets (commas in English, semicolons in German and French). CSV import reads TCG Binder's own CSV files in any app language and lists from other collection apps, as long as the first line has a name column; quantity, set, number, finish and language columns are used when present.
- **Serial scan:** menu → Serial scan. Choose once what you're scanning (Cyberpunk: edition and product; others: finish; language). Each recognised card is added right away, a bar at the bottom shows it with Undo and quick corrections (edition or finish), and the camera opens again by itself. Unclear cards are asked for as usual.
- **Wishlist:** ☆ on cards in Missing / Whole set, or "Add to wishlist" in a card's details (this printing or any printing, finish, number wanted). Own view "Wishlist"; cards you add are ticked off automatically. Share as text or import a list into the wishlist.
- **Trade list:** switch on per game in Settings and set how many copies you keep per printing; everything above appears in the "Trade" view and can be shared together with the wishlist.
- **Backup & restore:** menu → Backup & restore. One file with all binders, amounts, wishlist and settings; restore by adding or replacing.
- **Extras per binder** (Settings → Extras per binder, each switchable per game):
  - **Storage locations:** a location per printing (e.g. "Folder 2, page 14"), with suggestions, a filter and search.
  - **Condition:** MT / NM / EX / GD / LP / PL / PO per printing, shown on the tile.
  - **Binder view:** in "Whole set", switch between grid and binder pages (3 × 3 pockets in set order, empty pockets for missing cards).
  - **Decks:** create decks from a list (Arena/Moxfield text, .ydk, PTCG Live, "3x Name") or by hand; see what you own (any printing, or 📌 one printing), put the missing cards on the wishlist, share the list. Optionally, cards used in decks are not offered for trade.
- More extras per binder: **notes** per card, **grading** (PSA / BGS / CGC / SGC / TAG with grade, badge on the tile), **"Almost complete"** list in statistics (sets with 1–5 missing), **Cardmarket button** in card details.
- **History:** menu → History. Every change by day, with undo per line.
- **Booster diary:** in the serial scan, switch on "Open boosters" and tap "Next booster" between boosters. Menu → Booster diary shows boosters opened, cards per booster, best pulls, pulls by rarity and each booster's cards.
- **Automatic backup:** Settings → Automatic backup. Choose a folder (e.g. Google Drive), daily / weekly / monthly, and how many backups to keep; runs when the app is opened and a backup is due.
- **Design:** dark, light or like the phone, with each game's colours.
- **Experimental live scan** (Settings → Experimental): the serial scan runs with the camera inside the app and adds each card as soon as it is recognised twice in a row; take a card away before scanning the same card again. Needs camera permission. With the option off, the normal serial scan (phone camera app) is used.
- **Trade with a friend:** show your code (QR, several pages for long lists), scan a friend's code or paste their list; the app shows what you can give them and what they can give you. Works offline.
- **Achievements:** across all binders and per game, announced when reached.
- **New sets:** shown when a binder's set list gets a new set; optionally a daily background check with a notification (Settings → New sets).
- **Profiles:** several collections on one phone (e.g. parent and child), each with its own binders, card languages, extras, wishlist, decks and backups. Menu → Profiles to switch, create, rename or delete.
- **Home screen widget:** cards, printings, wishlist, top binders and a random card of the collection; when placing it you choose which profile it shows. Tapping it opens the app in that profile.
- **Experimental binder page scan** (Settings → Experimental): photograph a whole 9-pocket page; the app reads all cards at once, shows them in a 3 × 3 grid (green = sure, yellow = please check, grey = empty) and adds them after checking. Pockets can be corrected or marked empty.
- **Menu:** **+** (bottom right) adds cards (camera, serial scan, binder page, photos, search). The ☰ menu is grouped into Collection, Trade & data and App; profiles open with a tap on the profile name at the top, "Refresh card data" is in Settings.
- **App languages:** English, Deutsch, Français.

## Moving over from Night City Binder and MtG Binder

1. In the old app: menu → Export as text (Night City Binder: "Export"), and save or send the text to yourself.
2. In TCG Binder: open the matching binder → menu → Import… → Text → paste the text or open the file → Import.
3. Check the numbers, then you can uninstall the old app.

## Data sources

| Binder | Data and images | Notes |
| --- | --- | --- |
| Cyberpunk | Netdeck.gg (official card database) | Whole card list kept on the phone, refreshed weekly |
| Magic | Scryfall | Stays within Scryfall's rate limit; images never cropped |
| Yu-Gi-Oh! | YGOPRODeck | Max. 20 requests/s allowed; images downloaded once and kept |
| Pokémon | TCGdex | Free, open source, many languages |
| Disney Lorcana | Lorcast | Whole card list kept on the phone, refreshed weekly; images are AVIF (shown on Android 12+) |
| One Piece | OPTCG API (optcgapi.com) | English cards; whole list in three requests, refreshed weekly |
| Weiß Schwarz | WeissSchwarz-ENG-DB (GitHub), images from en.ws-tcg.com | English cards; set files only downloaded again when changed |

Your collection is stored only on the phone. Cards you own and set lists you open are kept, so your binders work offline; searching, scanning and opening new sets need internet.

TCG Binder uses trademarks and/or copyrights associated with Disney Lorcana TCG, used under Ravensburger's Community Code Policy. We are expressly prohibited from charging you to use or access this content. TCG Binder is not published, endorsed, or specifically approved by Disney or Ravensburger.

TCG Binder is unofficial Fan Content permitted under the Fan Content Policy. Not approved/endorsed by Wizards. Portions of the materials used are property of Wizards of the Coast. ©Wizards of the Coast LLC.
Yu-Gi-Oh! belongs to Konami; Pokémon to Nintendo, Creatures, GAME FREAK and The Pokémon Company; Cyberpunk to CD PROJEKT RED (the Cyberpunk TCG is produced by Weird Co.). This is a free fan-made app, not affiliated with or endorsed by any of them or the databases.

Needs Android 8.0 or newer.

## Build the APK

**GitHub:** create a repository, upload all files of this folder (including the hidden `.github` folder), open **Actions**, wait for "Build APK" (about 5 minutes), download **TCGBinder-apk**, unzip, install `app-debug.apk`.

**Android Studio:** File → Open → this folder. Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK: Java 17–21 (e.g. "jbr-21"). Build → Build APK(s); the APK is in `app/build/outputs/apk/debug/`.
