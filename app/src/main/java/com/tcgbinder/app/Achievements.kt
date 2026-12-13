package com.tcgbinder.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.File
import java.util.concurrent.TimeUnit

/* ---------------- Achievements ---------------- */

/** An achievement: [have] of [need] reached. [game] is null for the ones across all binders. */
data class Achievement(val id: String, val game: Game?, val key: String, val n: Int, val have: Int, val need: Int) {
    val done get() = have >= need
}

/** All achievements for the binders in use, computed from the collection (nothing extra is stored). */
fun achievements(repo: Repo, games: List<Game>): List<Achievement> {
    val out = ArrayList<Achievement>()
    val owned = games.associateWith { repo.owned(it) }
    val copies = owned.values.sumOf { l -> l.sumOf { it.first.total } }
    val printings = owned.values.sumOf { it.size }
    listOf(10, 100, 500, 1000, 5000).forEach { out += Achievement("copies_$it", null, "copies", it, copies, it) }
    listOf(50, 250, 1000).forEach { out += Achievement("printings_$it", null, "printings", it, printings, it) }
    out += Achievement("binders_3", null, "binders", 3, owned.count { it.value.isNotEmpty() }, 3)
    val packs = repo.packs.size
    listOf(1, 10, 50, 100).forEach { out += Achievement("packs_$it", null, "packs", it, packs, it) }
    out += Achievement("deck_1", null, "deck", 1, repo.decks.size, 1)
    val completeDecks = repo.decks.count { d ->
        d.lines.groupBy { it.pinned to (if (it.pinned) it.id else it.group) }.values.all { ls -> repo.ownedFor(d.game, ls.first()) >= ls.sumOf { it.qty } } && d.lines.isNotEmpty()
    }
    out += Achievement("deckdone_1", null, "deckdone", 1, completeDecks, 1)
    out += Achievement("graded_1", null, "graded", 1, repo.entries.count { it.total > 0 && it.grade.isNotBlank() }, 1)
    out += Achievement("wishes_10", null, "wishes", 10, repo.wishes.size, 10)

    for (g in games) {
        val mine = owned[g].orEmpty()
        val c = mine.sumOf { it.first.total }
        out += Achievement("${g.key}_first", g, "first", 1, c, 1)
        out += Achievement("${g.key}_100", g, "gamecopies", 100, c, 100)
        // Complete sets: every card number of the set owned (any language or finish), going by the set size of the database.
        val slots = mine.map { it.second.slot }.toSet()
        val bySet = mine.groupBy { it.second.set }
        val complete = bySet.count { (code, _) ->
            val listed = repo.setCards(g, code)
            val total = if (listed.isNotEmpty()) listed.map { it.slot }.toSet().size else repo.setInfo(g, code)?.cardCount ?: 0
            val have = if (listed.isNotEmpty()) listed.map { it.slot }.toSet().count { it in slots } else bySet[code].orEmpty().map { it.second.slot }.toSet().size
            total > 0 && have >= total
        }
        out += Achievement("${g.key}_set1", g, "set", 1, complete, 1)
        out += Achievement("${g.key}_set3", g, "set", 3, complete, 3)
        // Rarest: a card of one of the three highest rarities (promos left out).
        val top = g.rarityOrder.filterNot { it.contains("promo", true) || it == "PR" || it == "P" }.takeLast(3).map { it.lowercase() }
        out += Achievement("${g.key}_rare", g, "rare", 1, mine.count { it.second.rarity.lowercase().substringBefore(" (") in top }, 1)
        if (g.finishes.size > 1) {
            out += Achievement("${g.key}_special", g, "special", 1, mine.count { it.first.special > 0 }, 1)
        }
    }
    return out
}

@Composable
fun AchievementsDialog(game: Game, repo: Repo, games: List<Game>, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val list = remember(repo.entries.size, repo.packs.size, repo.decks.size) { achievements(repo, games) }
    val general = list.filter { it.game == null }
    val mine = list.filter { it.game == game }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.achTitle + " · " + list.count { it.done } + "/" + list.size) },
        text = {
            LazyColumn(Modifier.heightIn(max = 480.dp)) {
                item { Text(game.title, color = p.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp)) }
                items(mine, key = { it.id }) { AchievementRow(it, game) }
                item { Text(s.achGeneral, color = p.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) }
                items(general, key = { it.id }) { AchievementRow(it, game) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
}

@Composable
private fun AchievementRow(a: Achievement, game: Game) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val (title, desc) = s.achText(a.key, a.n, (a.game ?: game).title)
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).alpha(if (a.done) 1f else 0.6f), verticalAlignment = Alignment.CenterVertically) {
        Text(if (a.done) "🏆" else "🔒", fontSize = 22.sp, modifier = Modifier.width(36.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Paper, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(desc, color = Muted, fontSize = 12.sp)
            if (!a.done && a.need > 1) {
                Spacer(Modifier.height(3.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(Shape).background(p.raised)) {
                    Box(Modifier.fillMaxWidth((a.have.toFloat() / a.need).coerceIn(0f, 1f)).fillMaxHeight().background(p.accent))
                }
                Text("${minOf(a.have, a.need)} / ${a.need}", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

/* ---------------- New sets ---------------- */

object NewSets {
    /** Sets that weren't known yet. The first check of a game only remembers its sets and reports nothing. */
    @Synchronized
    fun check(ctx: Context, g: Game, list: List<TSet>): List<TSet> {
        if (list.isEmpty()) return emptyList()
        val f = File(ctx.filesDir, "known_sets_${g.key}.txt")
        val codes = list.map { it.code }
        if (!f.exists()) {
            f.writeText(codes.joinToString("\n"))
            return emptyList()
        }
        val known = f.readLines().toSet()
        val new = list.filter { it.code !in known }
        if (new.isNotEmpty()) f.writeText((known + codes).joinToString("\n"))
        return new
    }

    private const val WORK = "new_sets"
    private const val CHANNEL = "new_sets"

    fun schedule(ctx: Context, on: Boolean) {
        val wm = WorkManager.getInstance(ctx)
        if (!on) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val req = PeriodicWorkRequestBuilder<NewSetWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun notify(ctx: Context, s: Strings, found: List<Pair<Game, TSet>>) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, s.setAlertsTitle, NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = found.groupBy { it.first }.entries.joinToString("\n") { (g, l) -> g.title + ": " + l.joinToString(", ") { it.second.name } }
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_fg)
            .setContentTitle(s.newSetsNotifTitle)
            .setContentText(text.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(4711, n) }
    }
}

/** Daily background check for new sets in the binders in use (only when switched on in Settings). */
class NewSetWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        // Every profile that switched the alerts on adds its binders.
        val profiles = ProfileStore(ctx).list.map { Settings(ctx, it.id) }.filter { it.setAlerts }
        val settings = profiles.firstOrNull() ?: return Result.success()
        val providers = providersFor(ctx)
        val found = ArrayList<Pair<Game, TSet>>()
        for (g in profiles.flatMap { it.games }.distinct()) {
            val list = runCatching { providers[g]?.sets() }.getOrNull() ?: continue
            NewSets.check(ctx, g, list).forEach { found += g to it }
        }
        if (found.isNotEmpty()) NewSets.notify(ctx, stringsFor(settings.language), found)
        return Result.success()
    }
}
