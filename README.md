<h1 align="center">TCG Binder</h1>

<p align="center">
  <b>Your trading cards. Every printing. One app.</b><br>
  A free Android app to scan your cards, count every printing separately and see what you're still missing in each set.<br>
  No account, no server, no ads – your collection stays on your phone.
</p>

<p align="center">
  <a href="https://ginkohana-cloud.github.io/tcg-binder-android/"><img src="https://img.shields.io/badge/Website-TCG%20Binder-e8b04a?style=for-the-badge" alt="Website"></a>
  <a href="https://github.com/ginkohana-cloud/tcg-binder-android/releases/latest"><img src="https://img.shields.io/github/v/release/ginkohana-cloud/tcg-binder-android?style=for-the-badge&label=Download&color=2ea043" alt="Download"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+">
</p>

<p align="center">
  <a href="https://ko-fi.com/I3I24ELKD"><img src="https://ko-fi.com/img/githubbutton_sm.svg" alt="Support me on Ko-fi"></a>
</p>

<!--
  Screenshots: put PNG files into docs/screenshots/ and uncomment this block.
<p align="center">
  <img src="docs/screenshots/binder.png" width="220" alt="Binder">
  <img src="docs/screenshots/scan.png" width="220" alt="Scan">
  <img src="docs/screenshots/stats.png" width="220" alt="Statistics">
</p>
-->

## Supported games

| | Game | Data source |
| :---: | --- | --- |
| 🟨 | Cyberpunk TCG | Netdeck.gg |
| 🟫 | Magic: The Gathering | Scryfall |
| 🟧 | Yu-Gi-Oh! | YGOPRODeck |
| 🟡 | Pokémon TCG | TCGdex |
| 🔷 | Disney Lorcana | Lorcast |
| 🟥 | One Piece Card Game | OPTCG API |
| 🔴 | Weiß Schwarz | WeissSchwarz-ENG-DB |

Each game is its own binder with its own colours, in dark and light themes.

## Highlights

| | |
| --- | --- |
| 📷 **Scan** | Camera, serial scan for whole boosters, live scan and whole binder pages (experimental) |
| 🗂️ **Every printing** | Counted by set, number, language and variant (foil, reverse holo, 1st edition …) |
| ⭐ **Wishlist & trading** | Wishlist that ticks itself off, trade list, trade with friends via QR code – offline |
| 🃏 **Decks** | Import Arena/Moxfield, .ydk or PTCG Live lists and see what you're missing |
| 📊 **Overview** | Statistics, set progress, achievements, history with undo, booster diary |
| 👨‍👧 **Profiles & widget** | Several collections on one phone, home screen widget, new set alerts |
| 💾 **Your data** | Text/CSV import and export, backups and automatic backups to a folder of your choice |
| 🌍 **Languages** | English, Deutsch, Français |

## Install

1. Download the `.apk` from the [latest release](https://github.com/ginkohana-cloud/tcg-binder-android/releases/latest).
2. Open it on your phone and allow installing from unknown sources.
3. Pick your language and binders, then tap **+** to scan your first card.

Requires Android 8.0 or newer. Lorcana card images need Android 12 or newer.

---

<details>
<summary><b>All features in detail</b></summary>

- **First start:** choose which binders you want (and the app language). Binders you don't choose stay hidden; switch them on or off later in Settings.
- **Switching binders:** tap the binder name at the top; a dropdown lists your binders. Each binder has its own colour scheme. The names are plain lettering, not the official logos (those are trademarks).
- **Scan:** tap **+** (bottom right) → Scan with camera. Text recognition runs on the phone; then the app finds the card:
  - Magic: set code + collector number + language at the bottom left (e.g. `BLB • EN`) → exact printing; otherwise the name.
  - Yu-Gi-Oh!: set code (e.g. `LOB-DE005`) → exact printing and language; otherwise the name.
  - Pokémon: name + number at the bottom (e.g. `136/189`) → exact card; Black Star promos by their code (e.g. `MEP 117`); otherwise the name.
  - Lorcana: the number line at the bottom (e.g. `125/204 • EN • 11`).
  - One Piece: the card number (e.g. `OP01-001`).
  - Weiß Schwarz: the card code (e.g. `UMA/W119-E001`).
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
- **Serial scan:** **+** → Serial scan. Choose once what you're scanning (Cyberpunk: edition and product; others: finish; language). Each recognised card is added right away, a bar at the bottom shows it with Undo and quick corrections (edition or finish), and the camera opens again by itself. Unclear cards are asked for as usual.
- **Wishlist:** ☆ on cards in Missing / Whole set, or "Add to wishlist" in a card's details (this printing or any printing, finish, number wanted). Own view "Wishlist"; cards you add are ticked off automatically. Share as text or import a list into the wishlist.
- **Trade list:** switch on per game in Settings and set how many copies you keep per printing; everything above appears in the "Trade" view and can be shared together with the wishlist. Cyberpunk Legends can have a keep limit of their own.
- **Cards the database doesn't know (yet):** when a scan or search finds nothing, the app says which database has no data and offers **Enter by hand** (also "Not listed? Enter it by hand" below the printings). The card is saved as a placeholder with your scan photo as its picture and an **UNVERIFIED** badge. Once a day the app asks the database about placeholders only; when one is found, a dialog offers to switch it to the real card, keeping copies, location, condition, notes, wishes and decks.
- **Trade with a friend:** show your code (QR, several pages for long lists), scan a friend's code or paste their list; the app shows what you can give them and what they can give you. Works offline.
- **Backup & restore:** menu → Backup & restore. One file with all binders, amounts, wishlist and settings; restore by adding or replacing.
- **Automatic backup:** Settings → Automatic backup. Choose a folder (e.g. Google Drive), daily / weekly / monthly, and how many backups to keep; runs when the app is opened and a backup is due.
- **Extras per binder** (Settings → Extras per binder, each switchable per game):
  - **Storage locations:** a location per printing (e.g. "Folder 2, page 14"), with suggestions, a filter and search.
  - **Condition:** MT / NM / EX / GD / LP / PL / PO per printing, shown on the tile.
  - **Grading:** PSA / BGS / CGC / SGC / TAG with grade, badge on the tile.
  - **Notes** per card.
  - **"Almost complete"** list in statistics (sets with 1–5 missing).
  - **Cardmarket button** in card details.
  - **Binder view:** in "Whole set", switch between grid and binder pages (3 × 3 pockets in set order, empty pockets for missing cards); optionally as the default view.
  - **Decks:** create decks from a list (Arena/Moxfield text, .ydk, PTCG Live, "3x Name") or by hand; see what you own (any printing, or 📌 one printing), put the missing cards on the wishlist, share the list. Optionally, cards used in decks are not offered for trade.
- **History:** menu → History. Every change by day, with undo per line.
- **Booster diary:** in the serial scan, switch on "Open boosters" and tap "Next booster" between boosters. Menu → Booster diary shows boosters opened, cards per booster, best pulls, pulls by rarity and each booster's cards.
- **Achievements:** across all binders and per game, announced when reached.
- **New sets:** shown when a binder's set list gets a new set; optionally a daily background check with a notification (Settings → New sets).
- **Profiles:** several collections on one phone (e.g. parent and child), each with its own binders, card languages, extras, wishlist, decks and backups. Tap the profile name at the top or Settings → Profiles to switch, create, rename or delete.
- **Home screen widget:** cards, printings, wishlist, top binders and a random card of the collection; when placing it you choose which profile it shows. Tapping it opens the app in that profile.
- **Experimental live scan** (Settings → Experimental): the serial scan runs with the camera inside the app and adds each card as soon as it is recognised twice in a row; take a card away before scanning the same card again. Optional ping sound.
- **Experimental binder page scan** (Settings → Experimental): photograph a whole 9-pocket page; the app reads all cards at once, shows them in a 3 × 3 grid (green = sure, yellow = please check, grey = empty) and adds them after checking. Pockets can be corrected or marked empty.
- **Menu:** **+** (bottom right) adds cards (camera, serial scan, binder page, photos, search). The ☰ menu is grouped into Collection, Trade & data and App; "Refresh card data" is in Settings.
- **Design:** dark, light or like the phone, with each game's colours.
- **Update check:** once a day the app looks at this repository's latest release and offers to open the release page when there's a newer version (Settings → Check for updates; also About → Check for updates).

</details>

<details>
<summary><b>Moving over from Night City Binder and MtG Binder</b></summary>

1. In the old app: menu → Export as text (Night City Binder: "Export"), and save or send the text to yourself.
2. In TCG Binder: open the matching binder → menu → Import… → Text → paste the text or open the file → Import.
3. Check the numbers, then you can uninstall the old app.

</details>

<details>
<summary><b>Data sources</b></summary>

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

</details>

<details>
<summary><b>Build the APK yourself</b></summary>

**GitHub:** fork or clone this repository; **Actions** → "Build APK" builds a debug APK on every push (about 5 minutes). Download **TCGBinder-apk**, unzip, install `app-debug.apk`.

**Android Studio:** File → Open → this folder. Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK: Java 17–21 (e.g. "jbr-21"). Build → Build APK(s); the APK is in `app/build/outputs/apk/debug/`.

The project website lives in [`docs/`](docs/) and is published with GitHub Pages (Settings → Pages → branch `main`, folder `/docs`).

</details>

---

<sub>
TCG Binder is unofficial Fan Content permitted under the Fan Content Policy. Not approved/endorsed by Wizards. Portions of the materials used are property of Wizards of the Coast. ©Wizards of the Coast LLC.<br><br>
TCG Binder uses trademarks and/or copyrights associated with Disney Lorcana TCG, used under Ravensburger's Community Code Policy. We are expressly prohibited from charging you to use or access this content. TCG Binder is not published, endorsed, or specifically approved by Disney or Ravensburger.<br><br>
Yu-Gi-Oh! belongs to Konami; Pokémon to Nintendo, Creatures, GAME FREAK and The Pokémon Company; One Piece Card Game to Bandai; Weiß Schwarz to Bushiroad; Cyberpunk to CD PROJEKT RED (the Cyberpunk TCG is produced by Weird Co.). This is a free fan-made app, not affiliated with or endorsed by any of them or the databases.
</sub>
