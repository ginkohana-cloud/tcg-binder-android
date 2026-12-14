package com.tcgbinder.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A release on GitHub. */
data class AppRelease(val version: String, val title: String, val notes: String, val page: String)

/** Looks for new versions of the app in the GitHub releases of the repository. */
object Updates {
    const val REPO = "ginkohana-cloud/tcg-binder-android"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases/latest"

    fun installedVersion(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0"

    /** The latest published release, or null if there is none (or GitHub can't be reached). */
    suspend fun latest(): AppRelease? = runCatching {
        val o = Http.json("https://api.github.com/repos/$REPO/releases/latest", 0)
        val tag = o.optString("tag_name").ifBlank { return null }
        AppRelease(
            version = tag.trimStart('v', 'V'),
            title = o.optString("name").ifBlank { tag },
            notes = plain(o.optString("body")),
            page = o.optString("html_url").ifBlank { RELEASES_PAGE },
        )
    }.getOrNull()

    /** True when [candidate] is a higher version than [installed] (e.g. 1.10.0 > 1.9.2). */
    fun isNewer(candidate: String, installed: String): Boolean {
        fun parts(v: String) = v.split('.', '-', ' ').mapNotNull { it.takeWhile { c -> c.isDigit() }.toIntOrNull() }
        val a = parts(candidate)
        val b = parts(installed)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Release notes are Markdown: show them as plain text. */
    private fun plain(md: String): String = md.lines()
        .map { it.trimEnd() }
        .filterNot { it.startsWith("```") }
        .joinToString("\n") { l ->
            l.replace(Regex("^#+\\s*"), "").replace("**", "").replace(Regex("^\\s*[-*]\\s+"), "• ")
                .replace(Regex("\\[([^\\]]*)]\\(([^)]*)\\)"), "$1")
        }
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
        .let { if (it.length > 1500) it.take(1500).trimEnd() + " …" else it }
}

@Composable
fun UpdateDialog(release: AppRelease, installed: String, onSkip: () -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.updateTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(s.updateBody(release.version, installed), color = Paper)
                if (release.notes.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(release.title, fontWeight = FontWeight.Bold, color = Paper)
                    Spacer(Modifier.height(4.dp))
                    Text(release.notes, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                try {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.page)))
                } catch (e: ActivityNotFoundException) {
                    // No browser installed.
                }
                onDismiss()
            }, shape = Shape) { Text(s.updateDownload) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onSkip) { Text(s.updateSkip) }
                TextButton(onClick = onDismiss) { Text(s.later) }
            }
        },
    )
}
