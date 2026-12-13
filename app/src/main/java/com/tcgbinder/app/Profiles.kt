package com.tcgbinder.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/* ---------------- Profiles ---------------- */

/** A collection on this phone with its own binders, settings and cards (e.g. "Papa" and "Kid"). */
data class Profile(val id: String, val name: String, val icon: String)

const val MAIN_PROFILE = "main"

/** Preferences and database names of a profile. The first profile keeps the names from before profiles existed. */
fun settingsName(id: String) = if (id == MAIN_PROFILE) "settings" else "settings_$id"
fun dbName(id: String) = if (id == MAIN_PROFILE) "tcgbinder.db" else "tcgbinder_$id.db"

val PROFILE_ICONS = listOf("🙂", "🧑", "👧", "👦", "👨", "👩", "🐉", "⭐", "🎴", "🦊")

class ProfileStore(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("profiles", Context.MODE_PRIVATE)

    var list by mutableStateOf(load())
        private set
    var current by mutableStateOf(prefs.getString("current", MAIN_PROFILE)?.takeIf { id -> list.any { it.id == id } } ?: MAIN_PROFILE)
        private set

    private fun load(): List<Profile> {
        val a = runCatching { JSONArray(prefs.getString("list", "[]")) }.getOrDefault(JSONArray())
        val l = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { Profile(it.optString("id"), it.optString("n"), it.optString("i", "🙂")) }
        return l.ifEmpty { listOf(Profile(MAIN_PROFILE, "", "🙂")) }
    }

    private fun save() {
        val a = JSONArray().apply { list.forEach { put(JSONObject().put("id", it.id).put("n", it.name).put("i", it.icon)) } }
        prefs.edit().putString("list", a.toString()).putString("current", current).apply()
    }

    fun profile(id: String = current): Profile = list.firstOrNull { it.id == id } ?: list.first()

    fun select(id: String) {
        if (list.any { it.id == id }) {
            current = id
            save()
        }
    }

    fun add(name: String, icon: String): Profile {
        val p = Profile(UUID.randomUUID().toString().take(8), name.trim(), icon)
        list = list + p
        save()
        return p
    }

    fun update(p: Profile) {
        list = list.map { if (it.id == p.id) p else it }
        save()
    }

    /** Deletes a profile with its collection and settings (not the first profile). */
    fun delete(id: String) {
        if (id == MAIN_PROFILE) return
        list = list.filter { it.id != id }
        if (current == id) current = MAIN_PROFILE
        save()
        ctx.deleteDatabase(dbName(id))
        ctx.deleteSharedPreferences(settingsName(id))
    }
}

/** Display name: the first profile has no name until it gets one. */
fun Profile.label(s: Strings) = name.ifBlank { s.profileDefault }

@Composable
fun ProfilesDialog(store: ProfileStore, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    var editing by remember { mutableStateOf<Profile?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Profile?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.profilesTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(s.profilesNote, color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                store.list.forEach { pr ->
                    Row(
                        Modifier.fillMaxWidth().clip(Shape).background(if (pr.id == store.current) p.raised else Color.Transparent)
                            .clickable { store.select(pr.id); onDismiss() }.padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(pr.icon, fontSize = 22.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(pr.label(s), color = Paper, fontWeight = if (pr.id == store.current) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                        TextButton(onClick = { editing = pr }) { Text(s.profileRename, fontSize = 12.sp) }
                        if (pr.id != MAIN_PROFILE) TextButton(onClick = { deleting = pr }) { Text(s.delete, fontSize = 12.sp, color = Danger) }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { creating = true }, shape = Shape) { Text(s.profileNew) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.close) } },
    )
    if (creating || editing != null) {
        val start = editing
        var name by remember { mutableStateOf(start?.name ?: "") }
        var icon by remember { mutableStateOf(start?.icon ?: PROFILE_ICONS[1]) }
        AlertDialog(
            onDismissRequest = { creating = false; editing = null },
            title = { Text(if (start == null) s.profileNew else s.profileRename) },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(24) }, singleLine = true, label = { Text(s.profileName) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    ChipRow(PROFILE_ICONS, PROFILE_ICONS, icon) { icon = it }
                    if (start == null) Text(s.profileNewNote, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank() || start?.id == MAIN_PROFILE, shape = Shape, onClick = {
                    if (start == null) {
                        val np = store.add(name, icon)
                        store.select(np.id)
                        creating = false
                        onDismiss()
                    } else {
                        store.update(start.copy(name = name.trim(), icon = icon))
                        editing = null
                    }
                }) { Text(if (start == null) s.profileCreate else s.save) }
            },
            dismissButton = { TextButton(onClick = { creating = false; editing = null }) { Text(s.cancel) } },
        )
    }
    deleting?.let { pr ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(s.profileDelete(pr.label(s))) },
            text = { Text(s.profileDeleteNote, color = Danger) },
            confirmButton = { Button(onClick = { store.delete(pr.id); deleting = null }, shape = Shape) { Text(s.delete) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(s.cancel) } },
        )
    }
}

/* ---------------- Home screen widget ---------------- */

/**
 * Home screen widget: a profile's collection at a glance (cards, printings, wishlist, top binders) and a random card
 * of the collection whose picture is already on the phone. Each widget shows the profile chosen when it was placed.
 */
class TcgWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ids.forEach { update(ctx, manager, it) }
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDeleted(ctx: Context, ids: IntArray) {
        val prefs = ctx.getSharedPreferences("widgets", Context.MODE_PRIVATE).edit()
        ids.forEach { prefs.remove("w_$it") }
        prefs.apply()
    }

    companion object {
        fun profileOf(ctx: Context, widgetId: Int): String =
            ctx.getSharedPreferences("widgets", Context.MODE_PRIVATE).getString("w_$widgetId", MAIN_PROFILE) ?: MAIN_PROFILE

        fun setProfile(ctx: Context, widgetId: Int, profile: String) {
            ctx.getSharedPreferences("widgets", Context.MODE_PRIVATE).edit().putString("w_$widgetId", profile).apply()
        }

        /** Redraws all widgets (after the collection changed). */
        fun refreshAll(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            val ids = m.getAppWidgetIds(ComponentName(ctx, TcgWidget::class.java))
            if (ids.isEmpty()) return
            ctx.sendBroadcast(Intent(ctx, TcgWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }

        fun update(ctx: Context, manager: AppWidgetManager, widgetId: Int) {
            val pid = profileOf(ctx, widgetId)
            val store = ProfileStore(ctx)
            val profile = store.list.firstOrNull { it.id == pid } ?: store.list.first()
            val settings = Settings(ctx, profile.id)
            val s = stringsFor(settings.language)
            val db = Db(ctx, dbName(profile.id))
            val entries = runCatching { db.entries() }.getOrDefault(emptyList()).filter { it.total > 0 }
            val wishes = runCatching { db.wishes() }.getOrDefault(emptyList())
            val byGame = entries.groupBy { it.game }.mapValues { (_, l) -> l.sumOf { it.total } }.entries.sortedByDescending { it.value }
            val game = settings.current?.takeIf { it in settings.games } ?: byGame.firstOrNull()?.key ?: Game.MAGIC

            val v = RemoteViews(ctx.packageName, R.layout.widget)
            v.setTextViewText(R.id.w_title, profile.icon + " " + profile.label(s))
            v.setTextViewText(R.id.w_count, s.widgetCards(entries.sumOf { it.total }))
            v.setTextViewText(R.id.w_sub, s.widgetSub(entries.size, wishes.sumOf { it.qty }))
            v.setTextViewText(R.id.w_games, byGame.take(3).joinToString("\n") { (g, n) -> "${g.title}: $n" })
            v.setTextColor(R.id.w_count, game.palette.accent.toArgb())

            // A random card of the collection whose picture is already stored on the phone.
            val keys = entries.shuffled().take(40).map { it.key }
            val pic = runCatching { db.cards(keys) }.getOrDefault(emptyList()).firstNotNullOfOrNull { c -> fromDisk(ctx, c.imageFront) }
            if (pic != null) v.setImageViewBitmap(R.id.w_card, pic) else v.setImageViewResource(R.id.w_card, R.drawable.ic_fg)

            val open = PendingIntent.getActivity(
                ctx, widgetId,
                Intent(ctx, MainActivity::class.java).putExtra("profile", profile.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            v.setOnClickPendingIntent(R.id.w_root, open)
            manager.updateAppWidget(widgetId, v)
            db.close()
        }

        /** A card picture from the app's picture store, small enough for a widget; null if it isn't stored. */
        private fun fromDisk(ctx: Context, url: String): Bitmap? {
            if (url.isBlank()) return null
            val name = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
            val f = File(File(ctx.filesDir, "images"), "$name.img")
            if (!f.exists()) return null
            val opts = BitmapFactory.Options().apply { inSampleSize = 2; inPreferredConfig = Bitmap.Config.RGB_565 }
            return runCatching { BitmapFactory.decodeFile(f.path, opts) }.getOrNull()
        }
    }
}

/** Asked when a widget is placed: which profile should it show? */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val store = ProfileStore(this)
        fun choose(id: String) {
            TcgWidget.setProfile(this, widgetId, id)
            TcgWidget.update(this, AppWidgetManager.getInstance(this), widgetId)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
        // With only one profile there's nothing to choose.
        if (store.list.size == 1) {
            choose(store.list.first().id)
            return
        }
        val settings = Settings(this, store.current)
        setContent {
            CompositionLocalProvider(LocalStrings provides stringsFor(settings.language)) {
                Themed(settings.current ?: Game.MAGIC, settings) {
                    val s = LocalStrings.current
                    Surface(color = LocalPalette.current.background, modifier = Modifier.fillMaxSize()) {
                        Column(Modifier.padding(20.dp)) {
                            Text(s.widgetChooseProfile, color = Paper, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Spacer(Modifier.height(12.dp))
                            store.list.forEach { pr ->
                                Row(Modifier.fillMaxWidth().clip(Shape).clickable { choose(pr.id) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(pr.icon, fontSize = 24.sp)
                                    Spacer(Modifier.width(12.dp))
                                    Text(pr.label(s), color = Paper, fontSize = 17.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
