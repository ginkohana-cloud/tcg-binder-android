package com.tcgbinder.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Experimental live scan: the camera runs inside the app and adds cards as soon as it recognises them.
 *
 * A card is added when the same printing is recognised in two scans in a row. The same printing is only added again
 * after the picture was empty in between (card taken away), so a card lying still isn't counted twice.
 */
@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
fun LiveScanDialog(
    game: Game,
    repo: Repo,
    langs: Set<String>,
    state: SerialState,
    sound: Boolean,
    onAdd: (TCard) -> Unit,
    onUnclear: (ScanResult) -> Unit,
    onClose: () -> Unit,
    bar: @Composable () -> Unit,
) {
    val s = LocalStrings.current
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val provider = repo.provider(game)

    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> granted = ok; if (!ok) onClose() }
    LaunchedEffect(Unit) { if (!granted) askPermission.launch(Manifest.permission.CAMERA) }

    var hint by remember { mutableStateOf(s.liveHold) }
    var torch by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }

    // Recognition state, only touched on the main thread.
    val busy = remember { AtomicBoolean(false) }
    var lastAdded by remember { mutableStateOf<String?>(null) }
    var candidate by remember { mutableStateOf<String?>(null) }
    var askedGroup by remember { mutableStateOf<String?>(null) }
    var emptyFrames by remember { mutableIntStateOf(0) }
    val cache = remember { HashMap<String, ScanResult>() }
    val paused = state.paused
    val pausedNow by rememberUpdatedState(paused)
    val stateNow by rememberUpdatedState(state)
    val addNow by rememberUpdatedState(onAdd)
    val unclearNow by rememberUpdatedState(onUnclear)
    val scope = rememberCoroutineScope()

    // Vibrate (and ping, if switched on) when a card was added. The ping follows the phone's notification volume.
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }
    LaunchedEffect(state.count) {
        if (state.count > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (sound) runCatching { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 120) }
        }
    }
    LaunchedEffect(paused) { hint = if (paused) s.serialPaused else s.liveHold }

    fun onLines(lines: List<OcrLine>) {
        if (pausedNow) return
        val chars = lines.sumOf { it.text.length }
        if (lines.size < 2 || chars < 8) {
            emptyFrames++
            if (emptyFrames >= 2) {
                lastAdded = null
                candidate = null
                askedGroup = null
                hint = s.liveHold
            }
            return
        }
        emptyFrames = 0
        if (busy.getAndSet(true)) return
        // Errors inside the live scan never crash the app.
        scope.launch(CoroutineExceptionHandler { _, _ -> busy.set(false) }) {
            try {
                val sig = lines.sortedWith(compareBy({ it.top }, { it.left })).joinToString("|") { norm(it.text) }
                val result = cache[sig] ?: runCatching { provider.scan(lines, setOf(stateNow.preset.lang) + langs) }.getOrElse { ScanResult(null, false) }
                    .also { if (cache.size > 200) cache.clear(); cache[sig] = it }
                if (pausedNow) return@launch
                val pick = serialPick(result, stateNow.preset, repo)
                when {
                    pick != null -> {
                        hint = s.liveSeen(pick.shownName)
                        if (pick.id == lastAdded) return@launch
                        if (candidate == pick.id) {
                            lastAdded = pick.id
                            candidate = null
                            addNow(pick)
                        } else {
                            candidate = pick.id
                        }
                    }
                    result.card != null && result.sure -> {
                        // Recognised, but the printing isn't clear: ask as usual (once, until the card is taken away).
                        candidate = null
                        if (askedGroup != result.card.group) {
                            askedGroup = result.card.group
                            unclearNow(result)
                        }
                    }
                    else -> hint = s.liveNotYet
                }
            } finally {
                busy.set(false)
            }
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (granted) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { c ->
                                val view = PreviewView(c).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
                                val future = ProcessCameraProvider.getInstance(c)
                                future.addListener({
                                    val cp = future.get()
                                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                                    val analysis = ImageAnalysis.Builder()
                                        .setResolutionSelector(
                                            ResolutionSelector.Builder()
                                                .setResolutionStrategy(ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                                                .build(),
                                        )
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                                    val executor = Executors.newSingleThreadExecutor()
                                    var lastRun = 0L
                                    analysis.setAnalyzer(executor) { proxy ->
                                        val media = proxy.image
                                        val now = System.currentTimeMillis()
                                        if (media == null || now - lastRun < 450 || busy.get()) {
                                            proxy.close()
                                            return@setAnalyzer
                                        }
                                        lastRun = now
                                        val img = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                                        recognizer.process(img)
                                            .addOnSuccessListener { text ->
                                                val lines = text.textBlocks.flatMap { b ->
                                                    b.lines.map { l ->
                                                        val box = l.boundingBox
                                                        OcrLine(l.text.trim(), box?.top ?: 0, box?.left ?: 0, box?.height() ?: 0, box?.width() ?: 0)
                                                    }
                                                }.filter { it.text.isNotBlank() }
                                                ContextCompat.getMainExecutor(c).execute { onLines(lines) }
                                            }
                                            .addOnCompleteListener { proxy.close() }
                                    }
                                    runCatching {
                                        cp.unbindAll()
                                        camera = cp.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                                    }
                                }, ContextCompat.getMainExecutor(c))
                                view
                            },
                        )
                        DisposableEffect(Unit) {
                            onDispose { runCatching { ProcessCameraProvider.getInstance(ctx).get().unbindAll() } }
                        }
                        // Frame to aim at.
                        Box(
                            Modifier.align(Alignment.Center).fillMaxWidth(0.72f).aspectRatio(game.aspect)
                                .border(2.dp, p.accent.copy(alpha = 0.8f), Shape),
                        )
                    }
                    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Color(0x99000000)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(hint, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                        TextButton(onClick = { torch = !torch; camera?.cameraControl?.enableTorch(torch) }) {
                            Text(if (torch) s.liveTorchOff else s.liveTorchOn, color = Color.White, fontSize = 13.sp)
                        }
                    }
                    Text(
                        s.liveExperimental, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp),
                    )
                }
                bar()
            }
        }
    }
}

