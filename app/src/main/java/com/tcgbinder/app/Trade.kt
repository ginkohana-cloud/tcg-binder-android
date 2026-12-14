package com.tcgbinder.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.zip.Deflater
import java.util.zip.Inflater

/* ---------------- Trade code ---------------- */

/** A card someone wants or offers: [id] of the printing ("" = any printing of [group]), finish ("" = any), amount. */
data class TradeItem(val id: String, val group: String, val finish: String, val qty: Int)

/** What a friend's code contains: their wishlist and their trade list for one game. */
data class TradePayload(val game: Game, val wants: List<TradeItem>, val offers: List<TradeItem>)

/**
 * The code exchanged between two phones: JSON, compressed and Base64-encoded, split into parts that fit a QR code.
 * Each part looks like "TCGB1:<message id>:<part>/<parts>:<data>".
 */
object TradeCode {
    private const val PREFIX = "TCGB1"
    private const val PART = 1400

    fun encode(game: Game, wants: List<TradeItem>, offers: List<TradeItem>): List<String> {
        fun arr(l: List<TradeItem>) = JSONArray().apply { l.forEach { put(JSONArray().put(it.id).put(it.group).put(it.finish).put(it.qty)) } }
        val json = JSONObject().put("g", game.key).put("w", arr(wants)).put("t", arr(offers)).toString()
        val deflater = Deflater(Deflater.BEST_COMPRESSION).apply { setInput(json.toByteArray(Charsets.UTF_8)); finish() }
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
        deflater.end()
        val data = Base64.encodeToString(out.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val id = java.lang.Long.toString(System.currentTimeMillis() % 1_679_616, 36)
        val chunks = data.chunked(PART)
        return chunks.mapIndexed { i, c -> "$PREFIX:$id:${i + 1}/${chunks.size}:$c" }
    }

    /** Message id, part number and part count of a scanned code, or null if it isn't one of ours. */
    fun header(text: String): Triple<String, Int, Int>? {
        val p = text.trim().split(':', limit = 4)
        if (p.size < 4 || p[0] != PREFIX) return null
        val (i, n) = p[2].split('/').mapNotNull { it.toIntOrNull() }.let { if (it.size == 2) it[0] to it[1] else return null }
        return Triple(p[1], i, n)
    }

    fun isCode(text: String) = text.trim().startsWith("$PREFIX:")

    /** Joins all parts (any order) and reads them. */
    fun decode(parts: Collection<String>): TradePayload? = runCatching {
        val sorted = parts.mapNotNull { t -> header(t)?.let { h -> h.second to t.trim().split(':', limit = 4)[3] } }.sortedBy { it.first }
        val data = sorted.joinToString("") { it.second }
        val bytes = Base64.decode(data, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val inflater = Inflater().apply { setInput(bytes) }
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
            out.write(buf, 0, n)
        }
        inflater.end()
        val o = JSONObject(out.toString("UTF-8"))
        fun items(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONArray(it) }.map {
            TradeItem(it.optString(0), it.optString(1), it.optString(2), it.optInt(3, 1))
        }
        TradePayload(Game.of(o.optString("g")) ?: error("game"), items(o.optJSONArray("w")), items(o.optJSONArray("t")))
    }.getOrNull()

    fun qr(text: String, size: Int = 900): Bitmap {
        val m = QRCodeWriter().encode(
            text, BarcodeFormat.QR_CODE, size, size,
            mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2, EncodeHintType.CHARACTER_SET to "UTF-8"),
        )
        val px = IntArray(size * size) { i -> if (m.get(i % size, i / size)) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.RGB_565)
    }
}

/** My side of a trade: wishlist and trade list of a game as trade items. */
fun myTradeItems(repo: Repo, game: Game, keep: Int, reserve: Boolean, legendKeep: Int = 0): Pair<List<TradeItem>, List<TradeItem>> {
    val wants = repo.wishes(game).map { TradeItem(if (it.anyPrinting) "" else it.id, it.group, it.finish, it.qty) }
    val offers = repo.tradeable(game, keep, reserve, legendKeep).map { (c, f, n) -> TradeItem(c.id, c.group, f, n) }
    return wants to offers
}

/** One line of a trade result: a card and how many copies. */
data class TradeRow(val card: TCard?, val name: String, val finish: String, val qty: Int)

/** What I can give my friend (their wishes ∩ my trade list) and what they can give me (their trade list ∩ my wishes). */
fun matchTrade(repo: Repo, p: TradePayload, keep: Int, reserve: Boolean, legendKeep: Int = 0): Pair<List<TradeRow>, List<TradeRow>> {
    val g = p.game
    val mine = repo.tradeable(g, keep, reserve, legendKeep).map { Triple(it.first, it.second, it.third) }.toMutableList()
    val give = ArrayList<TradeRow>()
    for (w in p.wants) {
        var need = w.qty
        for (i in mine.indices) {
            if (need <= 0) break
            val (c, f, n) = mine[i]
            if (n <= 0) continue
            val fits = (if (w.id.isNotEmpty()) c.id == w.id else c.group == w.group) && (w.finish.isEmpty() || w.finish == f)
            if (!fits) continue
            val k = minOf(n, need)
            give += TradeRow(c, c.shownName, f, k)
            mine[i] = Triple(c, f, n - k)
            need -= k
        }
    }
    val offers = p.offers.toMutableList()
    val get = ArrayList<TradeRow>()
    for (w in repo.wishes(g)) {
        var need = w.qty
        for (i in offers.indices) {
            if (need <= 0) break
            val o = offers[i]
            if (o.qty <= 0) continue
            val fits = (if (w.anyPrinting) o.group == w.group else o.id == w.id) && (w.finish.isEmpty() || w.finish == o.finish)
            if (!fits) continue
            val k = minOf(o.qty, need)
            val c = repo.card(g, o.id) ?: repo.card(g, w.id)
            get += TradeRow(c, c?.shownName ?: o.group, o.finish, k)
            offers[i] = o.copy(qty = o.qty - k)
            need -= k
        }
    }
    return give.groupBy { it.card?.id to it.finish }.map { (_, l) -> l.first().copy(qty = l.sumOf { it.qty }) } to
        get.groupBy { it.card?.id to it.finish }.map { (_, l) -> l.first().copy(qty = l.sumOf { it.qty }) }
}

/** Reads a friend's list that was shared as text ("Looking for … / Offering …") instead of a code. */
suspend fun tradeFromText(repo: Repo, game: Game, text: String, langs: Set<String>): TradePayload {
    val provider = repo.provider(game)
    val wantLines = StringBuilder()
    val offerLines = StringBuilder()
    var section = 0
    val wantWords = listOf("suche", "looking", "recherche", "want")
    val offerWords = listOf("biete", "offer", "propose", "trade", "tausch")
    for (raw in text.lines()) {
        val l = raw.trim()
        if (l.isEmpty()) continue
        if (!l.first().isDigit()) {
            val low = l.lowercase()
            if (wantWords.any { low.startsWith(it) }) section = 1
            if (offerWords.any { low.startsWith(it) }) section = 2
            continue
        }
        // Without headings, lines count as the friend's trade list.
        (if (section == 1) wantLines else offerLines).append(l).append('\n')
    }
    suspend fun items(t: String, wants: Boolean): List<TradeItem> {
        val (rows, _) = provider.parse(t)
        if (rows.isEmpty()) return emptyList()
        val cards = provider.resolve(rows, setOf("en") + langs) {}
        return rows.mapIndexedNotNull { i, r ->
            val c = cards.getOrNull(i) ?: return@mapIndexedNotNull null
            repo.store(listOf(c))
            val any = wants && r.set.isBlank() && r.number.isBlank() && r.extra.isBlank()
            val f = if (r.finish == game.finishes.first() && wants) "" else r.finish
            TradeItem(if (any) "" else c.id, c.group, f, r.qty)
        }
    }
    return TradePayload(game, items(wantLines.toString(), true), items(offerLines.toString(), false))
}

/* ---------------- Screens ---------------- */

@Composable
fun TradeDialog(game: Game, repo: Repo, settings: Settings, langs: Set<String>, onShare: (String) -> Unit, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val configured = settings.tradeKeep[game] ?: 0
    val keep = if (configured > 0) configured else 1
    val reserve = settings.has(game, "reserve")
    var mode by remember { mutableStateOf("menu") }
    var page by remember { mutableIntStateOf(0) }
    var pasted by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<Pair<List<TradeRow>, List<TradeRow>>?>(null) }
    val codes = remember(mode) {
        if (mode != "show") emptyList() else myTradeItems(repo, game, keep, reserve, settings.legendKeep).let { (w, o) -> TradeCode.encode(game, w, o) }
    }

    fun open(payload: TradePayload?) {
        when {
            payload == null -> error = s.tradeBadCode
            payload.game != game -> error = s.tradeWrongGame(payload.game.title)
            else -> {
                result = matchTrade(repo, payload, keep, reserve, settings.legendKeep)
                mode = "result"
            }
        }
    }

    if (mode == "scan") {
        QrScanDialog(onCode = { parts -> mode = "menu"; open(TradeCode.decode(parts)) }, onClose = { mode = "menu" })
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.tradeTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (mode) {
                    "show" -> {
                        Text(s.tradeShowNote, color = Muted, fontSize = 13.sp)
                        if (configured == 0) Text(s.tradeKeepNote(keep), color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        val bmp = remember(codes, page) { codes.getOrNull(page)?.let { TradeCode.qr(it).asImageBitmap() } }
                        if (bmp != null) {
                            Image(bmp, contentDescription = s.tradeTitle, modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(Color.White))
                        }
                        if (codes.size > 1) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = { page = (page - 1).coerceAtLeast(0) }, enabled = page > 0) { Text("‹") }
                                Text(s.tradeCodePart(page + 1, codes.size), color = Paper, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                TextButton(onClick = { page = (page + 1).coerceAtMost(codes.size - 1) }, enabled = page < codes.size - 1) { Text("›") }
                            }
                        }
                        TextButton(onClick = { onShare(codes.joinToString("\n")) }) { Text(s.tradeShareCode) }
                    }
                    "paste" -> {
                        Text(s.tradePasteHint, color = Muted, fontSize = 13.sp)
                        OutlinedTextField(value = pasted, onValueChange = { pasted = it; error = null }, minLines = 4, maxLines = 10, modifier = Modifier.fillMaxWidth(), enabled = !busy)
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
                    }
                    "result" -> {
                        val (give, get) = result ?: (emptyList<TradeRow>() to emptyList())
                        Text(s.tradeYouGive, fontWeight = FontWeight.Bold, color = p.accent)
                        if (give.isEmpty()) Text(s.tradeNothing, color = Muted, fontSize = 13.sp)
                        give.forEach { TradeRowView(it) }
                        Spacer(Modifier.height(12.dp))
                        Text(s.tradeYouGet, fontWeight = FontWeight.Bold, color = p.accent)
                        if (get.isEmpty()) Text(s.tradeNothing, color = Muted, fontSize = 13.sp)
                        get.forEach { TradeRowView(it) }
                        if (give.isNotEmpty() || get.isNotEmpty()) {
                            TextButton(onClick = {
                                fun lines(l: List<TradeRow>) = l.joinToString("\n") { "${it.qty}× ${it.name}" + if (it.finish.isNotBlank() && it.finish != game.finishes.first()) " (${s.finishLabel(game, it.finish)})" else "" }
                                onShare(s.tradeYouGive + "\n" + lines(give) + "\n\n" + s.tradeYouGet + "\n" + lines(get))
                            }) { Text(s.tradeShareResult) }
                        }
                    }
                    else -> {
                        Text(s.tradeIntro, color = Muted, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        ExportChoice(s.tradeShowCode, s.tradeShowCodeBody) { error = null; page = 0; mode = "show" }
                        Spacer(Modifier.height(8.dp))
                        ExportChoice(s.tradeScan, s.tradeScanBody) { error = null; mode = "scan" }
                        Spacer(Modifier.height(8.dp))
                        ExportChoice(s.tradePaste, s.tradePasteBody) { error = null; mode = "paste" }
                    }
                }
                error?.let { Text(it, color = Danger, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            if (mode == "paste") {
                Button(
                    enabled = pasted.isNotBlank() && !busy, shape = Shape,
                    onClick = {
                        val text = pasted
                        if (TradeCode.isCode(text)) {
                            open(TradeCode.decode(text.lines().filter { TradeCode.isCode(it) }))
                        } else {
                            scope.launch {
                                busy = true
                                val r = runCatching { tradeFromText(repo, game, text, langs) }
                                busy = false
                                r.onSuccess { open(it) }.onFailure { error = s.importFailed }
                            }
                        }
                    },
                ) { Text(s.tradeCompare) }
            }
        },
        dismissButton = {
            Row {
                if (mode != "menu") TextButton(onClick = { mode = "menu"; error = null }) { Text("‹ " + s.tradeBack) }
                TextButton(onClick = onDismiss) { Text(s.close) }
            }
        },
    )
}

@Composable
private fun TradeRowView(r: TradeRow) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        val c = r.card
        if (c != null) CardPicture(c.imageFront, c.shownName, Modifier.width(30.dp).aspectRatio(c.game.aspect))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(r.name, color = Paper, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (c != null) {
                Text(
                    listOf(c.set.uppercase(), c.number, if (r.finish.isNotBlank() && r.finish != c.game.finishes.first()) s.finishLabel(c.game, r.finish) else "")
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    color = Muted, fontSize = 11.sp, maxLines = 1,
                )
            }
        }
        Text("${r.qty}×", color = LocalPalette.current.accent, fontWeight = FontWeight.Bold)
    }
}

/** Camera that reads TCG Binder QR codes; collects all parts of a multi-part code. */
@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
fun QrScanDialog(onCode: (List<String>) -> Unit, onClose: () -> Unit) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; if (!ok) onClose() }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    val parts = remember { mutableStateMapOf<Int, String>() }
    var message by remember { mutableStateOf<String?>(null) }
    var total by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(false) }
    val onCodeNow by rememberUpdatedState(onCode)

    fun found(raw: String) {
        if (done) return
        val h = TradeCode.header(raw) ?: return
        if (message != null && message != h.first) parts.clear()
        message = h.first
        total = h.third
        parts[h.second] = raw
        if (parts.size >= h.third) {
            done = true
            onCodeNow(parts.values.toList())
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                if (granted) {
                    AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
                        val view = PreviewView(c)
                        val future = ProcessCameraProvider.getInstance(c)
                        future.addListener({
                            val cp = future.get()
                            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                            val scanner = BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build())
                            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                            analysis.setAnalyzer(Executors.newSingleThreadExecutor()) { proxy ->
                                val media = proxy.image
                                if (media == null) {
                                    proxy.close()
                                    return@setAnalyzer
                                }
                                scanner.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                                    .addOnSuccessListener { codes ->
                                        codes.mapNotNull { it.rawValue }.forEach { v -> ContextCompat.getMainExecutor(c).execute { found(v) } }
                                    }
                                    .addOnCompleteListener { proxy.close() }
                            }
                            runCatching {
                                cp.unbindAll()
                                cp.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                            }
                        }, ContextCompat.getMainExecutor(c))
                        view
                    })
                    DisposableEffect(Unit) { onDispose { runCatching { ProcessCameraProvider.getInstance(ctx).get().unbindAll() } } }
                    Box(Modifier.align(Alignment.Center).fillMaxWidth(0.7f).aspectRatio(1f).border(2.dp, p.accent, Shape))
                }
                Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Color(0x99000000)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (total > 1) s.tradeScanParts(parts.size, total) else s.tradeScanHint,
                        color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClose) { Text(s.cancel, color = Color.White) }
                }
            }
        }
    }
}
