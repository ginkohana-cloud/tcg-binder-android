package com.tcgbinder.app

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Badge colour for cards that are entered by hand and not verified. */
val UnverifiedColor = Color(0xFFE8A33A)

/** What's needed to open the manual entry: the scan photo (kept as the card's picture) and a name to start with. */
data class ManualDraft(val photo: Uri?, val name: String)

/** Enter a card the database doesn't know (yet). It's saved as a placeholder and checked against the database later. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ManualCardDialog(
    game: Game,
    draft: ManualDraft,
    repo: Repo,
    langs: Set<String>,
    lastFinish: String,
    onDone: (TCard, String, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val provider = repo.provider(game)
    var name by remember { mutableStateOf(draft.name) }
    var set by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    var rarity by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf(langs.firstOrNull() ?: provider.defaultLanguages.first()) }
    var finish by remember { mutableStateOf(if (lastFinish in game.finishes) lastFinish else game.finishes.first()) }
    var qty by remember { mutableIntStateOf(1) }
    var saving by remember { mutableStateOf(false) }
    val langChoices = provider.languages.filter { it.code in langs || it.code == lang }.ifEmpty { provider.languages }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(s.manualTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (draft.photo != null) {
                    PhotoPreview(draft.photo)
                    Spacer(Modifier.height(6.dp))
                }
                Text(s.manualNote(dataSource(game)), color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(s.manualName) }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(set, { set = it }, singleLine = true, label = { Text(s.manualSet) }, modifier = Modifier.weight(1f))
                    OutlinedTextField(number, { number = it }, singleLine = true, label = { Text(s.manualNumber) }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(rarity, { rarity = it }, singleLine = true, label = { Text(s.manualRarity) }, modifier = Modifier.weight(1f))
                    OutlinedTextField(type, { type = it }, singleLine = true, label = { Text(s.manualType) }, modifier = Modifier.weight(1f))
                }
                if (game.types.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        game.types.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = if (type == t) "" else t }, label = { Text(t, fontSize = 12.sp) })
                        }
                    }
                }
                if (langChoices.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    Text(s.manualLang, color = Muted, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        langChoices.forEach { l ->
                            FilterChip(selected = lang == l.code, onClick = { lang = l.code }, label = { Text(l.label, fontSize = 12.sp) })
                        }
                    }
                }
                if (game.finishes.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    Text(s.finishTitle, color = Muted, fontSize = 13.sp)
                    FinishPicker(game, game.finishes, finish) { finish = it }
                }
                Spacer(Modifier.height(6.dp))
                Text(s.copiesToAdd, color = Muted, fontSize = 13.sp)
                Stepper(qty, 1, 99) { qty = it }
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp), color = p.accent)
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && !saving, shape = Shape,
                onClick = {
                    saving = true
                    scope.launch {
                        val card = repo.createPlaceholder(game, name, set, number, lang, rarity, type, draft.photo, finish, qty)
                        saving = false
                        onDone(card, finish, qty)
                    }
                },
            ) { Text(s.add) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(s.cancel) } },
    )
}

/** Placeholders the database now knows: offer to switch them to the real cards. */
@Composable
fun PlaceholderFoundDialog(found: List<Pair<TCard, TCard>>, onSwitch: (List<Pair<TCard, TCard>>) -> Unit, onLater: () -> Unit) {
    val s = LocalStrings.current
    var chosen by remember(found) { mutableStateOf(found.map { it.first.id }.toSet()) }
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text(s.foundTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(s.foundBody, color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                found.forEach { (ph, real) ->
                    val on = ph.id in chosen
                    Row(
                        Modifier.fillMaxWidth().clip(Shape).clickable { chosen = if (on) chosen - ph.id else chosen + ph.id }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = on, onCheckedChange = { chosen = if (it) chosen + ph.id else chosen - ph.id })
                        CardPicture(ph.imageFront, ph.shownName, Modifier.width(40.dp).aspectRatio(ph.game.aspect))
                        Text("→", color = Muted, modifier = Modifier.padding(horizontal = 6.dp))
                        CardPicture(real.imageFront, real.shownName, Modifier.width(40.dp).aspectRatio(real.game.aspect))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(real.shownName, color = Paper, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2)
                            Text(listOf(real.setName.ifBlank { real.set.uppercase() }, real.number, langLabel(real.lang)).filter { it.isNotBlank() }.joinToString(" · "), color = Muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSwitch(found.filter { it.first.id in chosen }) }, enabled = chosen.isNotEmpty(), shape = Shape) { Text(s.switchOver) }
        },
        dismissButton = { TextButton(onClick = onLater) { Text(s.later) } },
    )
}
