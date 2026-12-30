package app.scanner

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.unit.IntOffset as PxOffset
import androidx.compose.ui.unit.IntSize as PxSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibility as AnimVis
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.key
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.IntOffset
import app.scanner.editor.v2.CheckmarkDraw
import app.scanner.editor.v2.LocalReducedMotion
import app.scanner.editor.v2.OdometerNumber
import app.scanner.editor.v2.dragLift
import app.scanner.editor.v2.pressScale
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import app.scanner.editor.v2.EditorTheme
import app.scanner.editor.v2.EditorTypography
import app.scanner.editor.v2.EditorThemeId
import app.scanner.editor.v2.theme
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import app.scanner.editor.v2.EditorTokens
import app.scanner.editor.v2.HapticKind
import app.scanner.editor.v2.SkeletonRows
import app.scanner.editor.v2.hapticPerformer
import androidx.compose.runtime.MutableState

// Camera / Crop / Editor screens extracted from App (method-size limit).
// CamScanner 1:1 layout, Sir palettes. State shared via property refs.
@Composable
fun CameraCropEditor(
    t: EditorTokens, headlineFont: FontFamily, reducedMotion: Boolean,
    ctx: Context,
    screenState: MutableState<String>,
    toolState: MutableState<String>,
    bmpState: MutableState<Bitmap?>,
    statusState: MutableState<String>,
    ocrTextState: MutableState<String>,
    lastFileState: MutableState<File?>,
    lastPdfState: MutableState<File?>,
    docsTickState: androidx.compose.runtime.MutableIntState,
    filterState: MutableState<String>,
    brightState: androidx.compose.runtime.MutableFloatState,
    cropInsetState: androidx.compose.runtime.MutableFloatState,
    watermarkState: MutableState<String>,
    drawingState: MutableState<Boolean>,
    strokesState: MutableState<List<List<Pair<Float, Float>>>>,
    camGranted: Boolean, camAsked: Boolean, camDenyCount: Int,
    pagesState: MutableState<List<Bitmap>>,
    addingPageState: MutableState<Boolean>,
    pageIndexState: androidx.compose.runtime.MutableIntState,
    askPerms: (String) -> Unit,
    pickImage: () -> Unit, pickPdf: () -> Unit,
    edited: () -> Bitmap?
) {
    var screen by screenState
    var tool by toolState
    var bmp by bmpState
    var status by statusState
    var ocrText by ocrTextState
    var lastFile by lastFileState
    var lastPdf by lastPdfState
    var docsTick by docsTickState
    var filter by filterState
    var bright by brightState
    var cropInset by cropInsetState
    var watermark by watermarkState
    var drawing by drawingState
    var strokes by strokesState
    var pages by pagesState
    var addingPage by addingPageState
    var pageIndex by pageIndexState
    val haptic = hapticPerformer()
if (screen == "camera") {
    // In-app CameraX camera, CamScanner layout 1:1 (Sir 04:45):
    // X/flash/HD/overflow, full preview, mode strip, All Features
    // | white shutter accent ring | Import Images | Import Files.
    var camMode by remember { mutableStateOf("Single") }
    var flashOn by remember { mutableStateOf(false) }
    var batchCount by remember { mutableIntStateOf(0) }
    var focusPt by remember { mutableStateOf<Offset?>(null) }
    var cameraReady by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    val imageCapture = remember { androidx.camera.core.ImageCapture.Builder().build() }
    Column(Modifier.fillMaxSize().background(t.stage)) {
        Row(Modifier.fillMaxWidth().background(t.stage).statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).semantics { contentDescription = "Close camera" }
                .clickable { screen = "home" }, Alignment.Center) {
                Icon(Icons.Outlined.Close, "Close", tint = t.onStage, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(48.dp).semantics { contentDescription = "Flash" }
                .clickable { flashOn = !flashOn
                    imageCapture.flashMode = if (flashOn)
                        androidx.camera.core.ImageCapture.FLASH_MODE_ON
                    else androidx.camera.core.ImageCapture.FLASH_MODE_OFF },
                Alignment.Center) {
                Icon(if (flashOn) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                    "Flash", tint = if (flashOn) t.accent else t.onStage,
                    modifier = Modifier.size(24.dp))
            }
            Box(Modifier.height(48.dp).padding(horizontal = 8.dp), Alignment.Center) {
                Text("HD", color = t.onStage, fontSize = EditorTypography.label, fontWeight = FontWeight.Bold,
                    modifier = Modifier.border(1.5.dp, t.onStage, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp))
            }
            Box(Modifier.size(48.dp), Alignment.Center) {
                Icon(Icons.Outlined.MoreVert, "More", tint = t.onStage, modifier = Modifier.size(24.dp))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(t.stage)
            .pointerInput(Unit) {
                detectTapGestures { o -> focusPt = o }
            }) {
            if (camGranted) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { c ->
                        val pv = androidx.camera.view.PreviewView(c)
                        val future = androidx.camera.lifecycle.ProcessCameraProvider.getInstance(c)
                        future.addListener({
                            runCatching {
                                val provider = future.get()
                                val preview = androidx.camera.core.Preview.Builder().build()
                                    .also { it.setSurfaceProvider(pv.surfaceProvider) }
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    c as androidx.lifecycle.LifecycleOwner,
                                    androidx.camera.core.CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview, imageCapture)
                                cameraReady = true
                            }.onFailure { cameraFailed = true }
                        }, ContextCompat.getMainExecutor(c))
                        pv
                    }, modifier = Modifier.fillMaxSize())
            } else {
                val rationale = (ctx as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == true
                val camState = when {
                    !camAsked -> "first"
                    camDenyCount >= 2 || !rationale -> "blocked"
                    else -> "denied"
                }
                Column(Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.PhotoCamera, null, tint = t.onStage,
                        modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(when (camState) {
                            "first" -> "Camera access"
                            "denied" -> "Camera permission is off"
                            else -> "Camera is blocked" },
                        color = t.onStage, fontSize = EditorTypography.bodyLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text(when (camState) {
                            "first" -> "Scanner uses the camera only to scan pages. Photos stay on this phone."
                            "denied" -> "Allow it to scan in the app, or import a page instead."
                            else -> "Android will not ask again. Turn Camera on in app settings, then come back: this screen updates by itself." },
                        color = t.onStage, fontSize = EditorTypography.bodySmall, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    if (camState != "blocked") {
                        Button(onClick = { askPerms(Manifest.permission.CAMERA) },
                            Modifier.height(52.dp), shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                            Text("Allow camera", fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (camState != "first") {
                        OutlinedButton(onClick = {
                            runCatching { ctx.startActivity(android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:" + ctx.packageName))) }
                        }, Modifier.height(48.dp), shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = t.onStage)) {
                            Text("Open app settings", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    TextButton(onClick = { pickImage() }) {
                        Text("Import Images instead", color = t.accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (camGranted && cameraFailed) {
                Column(Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.PhotoCamera, null, tint = t.onStage, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("No camera on this device", color = t.onStage, fontSize = EditorTypography.bodyLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text("Import a page instead: everything else works the same.",
                        color = t.onStage, fontSize = EditorTypography.bodySmall, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { pickImage() }, Modifier.height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                        Text("Import Images", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (camGranted && !cameraFailed) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 14.dp)
                    .clip(RoundedCornerShape(999.dp)).background(t.stage.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 7.dp)) {
                    Text("Align document within frame", color = t.onStage, fontSize = EditorTypography.label)
                }
            }
            // Auto edge-detection overlay: complete frame + accent corners
            Canvas(Modifier.fillMaxSize().padding(36.dp)) {
                drawRect(t.onStage.copy(alpha = 0.35f), style = Stroke(width = 1.5f))
                val arm = 44.dp.toPx(); val sw = 3.dp.toPx()
                val pts = listOf(
                    Offset(0f, 0f) to (1f to 1f), Offset(size.width, 0f) to (-1f to 1f),
                    Offset(size.width, size.height) to (-1f to -1f),
                    Offset(0f, size.height) to (1f to -1f))
                pts.forEach { (c, d) ->
                    drawLine(t.accent, c, Offset(c.x + d.first * arm, c.y), sw,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawLine(t.accent, c, Offset(c.x, c.y + d.second * arm), sw,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round)
                }
            }
            focusPt?.let { fp ->
                Box(Modifier.offset { IntOffset(fp.x.toInt() - 36, fp.y.toInt() - 36) }
                    .size(72.dp).border(2.dp, t.accent, RoundedCornerShape(8.dp)))
            }
            if (batchCount > 0) {
                Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)
                    .clip(RoundedCornerShape(999.dp)).background(t.accentFill)
                    .padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("$batchCount pages", color = t.onAccentFill,
                        fontSize = EditorTypography.label, fontWeight = FontWeight.Bold)
                }
            }
        }
        // Mode strip
        Row(Modifier.fillMaxWidth().background(t.stage)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically) {
            listOf("Extract Text", "To Word", "Sign", "Single", "Batch",
                "Smart Erase", "ID Cards", "QR Code").forEach { mode ->
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { camMode = mode; tool = mode }) {
                    Text(mode, fontSize = EditorTypography.bodySmall,
                        color = if (mode == camMode) t.accent else t.onStage,
                        fontWeight = if (mode == camMode) FontWeight.Bold else FontWeight.Normal)
                    if (mode == camMode) Box(Modifier.padding(top = 4.dp)
                        .width(26.dp).height(3.dp)
                        .clip(RoundedCornerShape(999.dp)).background(t.accentFill))
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(t.stage)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            @Composable fun CamSide(icon: ImageVector, label: String, act: () -> Unit) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(76.dp).clickable { act() }.padding(vertical = 6.dp)) {
                    Icon(icon, label, tint = t.onStage, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(label, color = t.onStage, fontSize = EditorTypography.label, textAlign = TextAlign.Center)
                }
            }
            CamSide(Icons.Outlined.Apps, "All Features") { screen = "home" }
            // Shutter: big white circle, accent ring (CamScanner style)
            val shutterInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            Box(Modifier.size(76.dp).clip(CircleShape)
                .border(4.dp, t.accent, CircleShape)
                .padding(6.dp).clip(CircleShape).background(t.onStage)
                .semantics { contentDescription = "Shutter" }
                .clickable(interactionSource = shutterInteraction, indication = null) {
                    if (!camGranted) { askPerms(Manifest.permission.CAMERA) }
                    else {
                        val out = File(ctx.cacheDir, "capture-${System.currentTimeMillis()}.jpg")
                        val opts = androidx.camera.core.ImageCapture.OutputFileOptions.Builder(out).build()
                        imageCapture.takePicture(opts, ContextCompat.getMainExecutor(ctx),
                            object : androidx.camera.core.ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(r: androidx.camera.core.ImageCapture.OutputFileResults) {
                                    bg({
                                        val raw = android.graphics.BitmapFactory.decodeFile(out.absolutePath)
                                            ?: throw IllegalStateException("Capture unreadable")
                                        val full = Core.scaleDown(raw, 3000)
                                        mainHandler.post {
                                            haptic(HapticKind.Shutter)
                                            bmp = full
                                            status = "Page captured"
                                            if (camMode == "Batch") {
                                                batchCount++
                                                pages = pages + full
                                                pageIndex = pages.lastIndex
                                            } else screen = "crop"
                                        }
                                        "Captured"
                                    }) { status = it }
                                }
                                override fun onError(e: androidx.camera.core.ImageCaptureException) {
                                    status = "Capture did not work. Try again."
                                }
                            })
                    }
                })
            CamSide(Icons.Outlined.Image, "Import Images") { pickImage() }
            CamSide(Icons.Outlined.Folder, "Import Files") { pickPdf() }
        }
        if (batchCount > 0) {
            TextButton(onClick = { screen = "editor" },
                Modifier.fillMaxWidth().background(t.stage)) {
                Text("Done: " + Engines.plural(batchCount, "page") + " to editor", color = t.accent,
                    fontWeight = FontWeight.Bold)
            }
        }
    }
    return
}

if (screen == "crop") {
    // Crop 1:1: back + Crop, full image black bg, accent frame
    // corner dots + edge pills draggable, Left/Right/Auto/Next.
    // Real outline: 4 independent corner points (fractions), dragged
    // directly; edge pills drag a whole edge; Next = perspective warp.
    val originalPts = listOf(0.06f to 0.06f, 0.94f to 0.06f, 0.94f to 0.94f, 0.06f to 0.94f)
    var pts by remember { mutableStateOf(originalPts) }
    var detectMsg by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(t.stage)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clickable { screen = "home" }, Alignment.Center) {
                Icon(Icons.Outlined.ArrowBack, "Back", tint = t.onStage, modifier = Modifier.size(24.dp))
            }
            Text("Crop", color = t.onStage, fontSize = EditorTypography.title, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(t.stage)) {
            val b = bmp
            if (b != null) {
                Image(b.asImageBitmap(), null, Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit)
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    // Displayed rect of the Fit-centred bitmap: handles and
                    // boundary sit on the document, not the letterbox.
                    val scale = minOf(maxWidth.value / b.width, maxHeight.value / b.height)
                    val W = (b.width * scale).dp; val H = (b.height * scale).dp
                    val offX = (maxWidth - W) / 2; val offY = (maxHeight - H) / 2
                    Canvas(Modifier.fillMaxSize()) {
                        for (i in 0..3) {
                            val a = pts[i]; val c = pts[(i + 1) % 4]
                            val p1 = Offset(offX.toPx() + size.width * 0f + W.toPx() * a.first, offY.toPx() + H.toPx() * a.second)
                            val p2 = Offset(offX.toPx() + W.toPx() * c.first, offY.toPx() + H.toPx() * c.second)
                            drawLine(t.onStage, p1, p2, strokeWidth = 7f)
                            drawLine(t.accent, p1, p2, strokeWidth = 3.5f)
                        }
                    }
                    if (detectMsg.isNotBlank()) Box(Modifier.align(Alignment.TopCenter).padding(top = 14.dp)
                        .clip(RoundedCornerShape(999.dp)).background(t.stage.copy(alpha = 0.65f))
                        .padding(horizontal = 14.dp, vertical = 7.dp)) {
                        Text(detectMsg, color = t.onStage, fontSize = EditorTypography.label)
                    }
                    @Composable fun Handle(fx: Float, fy: Float, pill: Boolean,
                                          move: (Float, Float) -> Unit) {
                        Box(Modifier.offset(x = offX + W * fx - 24.dp, y = offY + H * fy - 24.dp)
                            .size(48.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    move(drag.x / (W.value * density),
                                         drag.y / (H.value * density))
                                }
                            }, Alignment.Center) {
                            if (pill) Box(Modifier.width(28.dp).height(10.dp)
                                .clip(RoundedCornerShape(999.dp)).background(t.accentFill)
                                .border(1.5.dp, t.onStage, RoundedCornerShape(999.dp)))
                            else Box(Modifier.size(14.dp).clip(CircleShape).background(t.accentFill)
                                .border(1.5.dp, t.onStage, CircleShape))
                        }
                    }
                    pts.forEachIndexed { i, pt ->
                        Handle(pt.first, pt.second, false) { dx, dy ->
                            pts = pts.mapIndexed { j, q ->
                                if (j == i) (q.first + dx).coerceIn(0f, 1f) to
                                    (q.second + dy).coerceIn(0f, 1f) else q
                            }
                        }
                    }
                    // Edge pill handles: drag whole edge
                    for (i in 0..3) {
                        val a = pts[i]; val c = pts[(i + 1) % 4]
                        Handle((a.first + c.first) / 2f, (a.second + c.second) / 2f, true) { dx, dy ->
                            pts = pts.mapIndexed { j, q ->
                                if (j == i || j == (i + 1) % 4)
                                    (q.first + dx).coerceIn(0f, 1f) to
                                        (q.second + dy).coerceIn(0f, 1f) else q
                            }
                        }
                    }
                }
            } else {
                Text("No page yet.", color = t.onStage,
                    modifier = Modifier.align(Alignment.Center))
            }
        }
        Row(Modifier.fillMaxWidth().background(t.stageBar)
            .navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            @Composable fun CropBtn(icon: ImageVector, label: String, act: () -> Unit) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(72.dp).clickable { act() }.padding(vertical = 6.dp)) {
                    Icon(icon, label, tint = t.onStage, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(label, color = t.onStage, fontSize = EditorTypography.label, maxLines = 1)
                }
            }
            CropBtn(Icons.Outlined.RotateLeft, "Left") { bmp?.let { bmp = Core.rotate(it, -90f) } }
            CropBtn(Icons.Outlined.RotateRight, "Right") { bmp?.let { bmp = Core.rotate(it, 90f) } }
            CropBtn(Icons.Outlined.RestartAlt, "Reset") {
                pts = originalPts; detectMsg = "Crop reset"
            }
            CropBtn(Icons.Outlined.CropFree, "Auto Detect") {
                val src = bmp
                if (src == null) detectMsg = "No page to detect."
                else bg({
                    val q = Engines.detectQuad(src)
                    mainHandler.post {
                        if (q != null) {
                            pts = q.pts
                            detectMsg = "Edges detected (${(q.confidence * 100).toInt()}%): drag corners to adjust"
                            status = "Edges detected"
                        } else {
                            detectMsg = "No clear page edge: drag corners manually"
                            status = "No clear page edge"
                        }
                    }
                    "Detect done"
                }) { }
            }
            Box(Modifier.size(56.dp).clip(CircleShape).background(t.accentFill)
                .semantics { contentDescription = "Next" }
                .clickable {
                    haptic(HapticKind.CropSnap)
                    bmp?.let {
                        val warped = Core.warpQuad(it, pts)
                        bmp = warped
                        if (addingPage && pages.isNotEmpty()) {
                            pages = pages + warped; pageIndex = pages.lastIndex
                        } else { pages = listOf(warped); pageIndex = 0 }
                        addingPage = false
                    }
                    screen = "editor"
                }, Alignment.Center) {
                Icon(Icons.Outlined.ArrowForward, "Next", tint = t.onAccentFill,
                    modifier = Modifier.size(26.dp))
            }
        }
    }
    return
}

if (screen == "editor") {
    // Editor 1:1 CamScanner flow (Sir device shot): back + title,
    // Compare pill, full document, filter thumbnail strip of the
    // actual doc, bottom Left/Markup/Extract Text/Sign + accent
    // check (export sheet). No pill dump, no always-on sliders.
    var compare by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf("none") }
    val titlePrefs = remember { ctx.getSharedPreferences("scanner", Context.MODE_PRIVATE) }
    var docTitle by remember { mutableStateOf(
        titlePrefs.getString("docTitle", null) ?:
        ("Scanner " + java.text.SimpleDateFormat("dd-MM-yyyy HH.mm", java.util.Locale.US)
            .format(java.util.Date()))) }
    var editingTitle by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var zoomOffset by remember { mutableStateOf(Offset.Zero) }
    var pagesOpen by remember { mutableStateOf(true) }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(t.stage)) {
        Row(Modifier.fillMaxWidth().background(t.stageBar).statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clickable { screen = "home" }, Alignment.Center) {
                Icon(Icons.Outlined.ArrowBack, "Back", tint = t.onStage, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                if (editingTitle) {
                    val titleFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                    LaunchedEffect(Unit) { runCatching { titleFocus.requestFocus() } }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.text.BasicTextField(docTitle,
                            { docTitle = it }, singleLine = true,
                            textStyle = TextStyle(color = t.onStage, fontSize = EditorTypography.body,
                                fontWeight = FontWeight.SemiBold),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(t.accent),
                            modifier = Modifier.weight(1f)
                                .focusRequester(titleFocus)
                                .semantics { contentDescription = "Document title" })
                        TextButton(onClick = {
                            titlePrefs.edit().putString("docTitle", docTitle).apply()
                            editingTitle = false; status = "Title saved"
                        }) { Text("Save title", color = t.accent, fontWeight = FontWeight.Bold, fontSize = EditorTypography.label) }
                    }
                } else Text(docTitle, color = t.onStage, fontSize = EditorTypography.body,
                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.clickable { editingTitle = true }
                        .semantics { contentDescription = "Edit title" })
                Canvas(Modifier.fillMaxWidth(0.92f).height(2.dp)) {
                    var x = 0f
                    while (x < size.width) {
                        drawLine(t.onStage.copy(alpha = 0.55f), Offset(x, 1f),
                            Offset(minOf(x + 10f, size.width), 1f), strokeWidth = 1.5f)
                        x += 18f
                    }
                }
            }
            if (bmp != null) Box(Modifier.clip(RoundedCornerShape(999.dp))
                .background(t.onStage.copy(alpha = 0.14f))
                .clickable { compare = !compare }
                .padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(if (compare) "Showing original: tap to return" else "Compare original",
                    color = t.onStage, fontSize = EditorTypography.label, fontWeight = FontWeight.SemiBold)
            }
        }
        val b = bmp
        if (b == null) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Text("Add a page first, with the camera or from your files. It stays on your phone.",
                    color = t.onStage, fontSize = EditorTypography.bodySmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { screen = "camera" }, Modifier.height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                        Text("Camera Scan", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(onClick = { pickImage() }, Modifier.height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = t.onStage)) {
                        Text("Import Image")
                    }
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth().background(t.stage)
                .pointerInput(drawing) {
                    if (!drawing) detectTransformGestures { centroid, pan, zoom, _ ->
                        val z = Engines.zoomTransform(zoomScale, zoom, pan.x, pan.y,
                            zoomOffset.x, zoomOffset.y, centroid.x, centroid.y)
                        zoomScale = z.scale; zoomOffset = Offset(z.offsetX, z.offsetY)
                    }
                }
                .pointerInput(drawing) {
                    // F-10: double-tap toggles zoom; pinch stays primary.
                    if (!drawing) detectTapGestures(onDoubleTap = {
                        if (zoomScale > 1f) { zoomScale = 1f; zoomOffset = Offset.Zero }
                        else zoomScale = 2f
                    })
                }
                .pointerInput(drawing) {
                    if (drawing) detectDragGestures(
                        onDragStart = { o -> strokes = strokes + listOf(listOf(o.x / size.width to o.y / size.height)) },
                        onDrag = { change, _ ->
                            val p = change.position.x / size.width to change.position.y / size.height
                            if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) + listOf(strokes.last() + p)
                        })
                }) {
                Crossfade(targetState = if (compare) "Original" else filter + bright.toString(),
                    animationSpec = tween(if (reducedMotion) 0 else 220, easing = FastOutSlowInEasing),
                    label = "filterCrossfade") {
                    Image((if (compare) b else edited()!!).asImageBitmap(), null,
                        Modifier.fillMaxSize().graphicsLayer {
                            scaleX = zoomScale; scaleY = zoomScale
                            translationX = zoomOffset.x; translationY = zoomOffset.y
                        }, contentScale = ContentScale.Fit)
                }
                if (drawing) {
                    Row(Modifier.align(Alignment.BottomCenter).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {
                            bmp = Core.drawStrokes(b, strokes); strokes = emptyList()
                            drawing = false; status = "Drawing applied"
                        }, Modifier.height(48.dp), shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                            Text("Apply drawing", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(onClick = { drawing = false; strokes = emptyList() },
                            Modifier.height(48.dp), shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = t.onStage)) {
                            Text("Cancel")
                        }
                    }
                }
                // F-10: zoom lives in a small overlay badge, no text band.
                // Labels kept verbatim for walk: Zoom N% / Zoom in / Reset zoom.
                Row(Modifier.align(Alignment.TopEnd).padding(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(t.stage.copy(alpha = 0.62f))
                    .border(1.dp, t.onStage.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Zoom ${(zoomScale * 100).toInt()}%", color = t.onStage, fontSize = EditorTypography.badge)
                    Text("Zoom in", color = t.accent, fontSize = EditorTypography.label, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { zoomScale = (zoomScale * 1.5f).coerceAtMost(5f) }
                            .padding(vertical = 6.dp))
                    Text("Reset zoom", color = t.accent, fontSize = EditorTypography.label, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { zoomScale = 1f; zoomOffset = Offset.Zero }
                            .padding(vertical = 6.dp))
                }
                if (status.isNotBlank() && status != "Page ready" && status != "Page captured" &&
                    status != "Edges detected") {
                    Text(status, color = t.onStage.copy(alpha = 0.85f), fontSize = EditorTypography.label,
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(t.stage.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            // F-10: pages strip collapsible; header (Pages:/Add page)
            // always reachable, thumbnails toggle away. Default open.
            Row(Modifier.fillMaxWidth().background(t.stageBar)
                .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pages: ${maxOf(pages.size, 1)}", color = t.onStage,
                    fontSize = EditorTypography.label, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = { addingPage = true; pickImage() }) {
                    Text("Add page", color = t.accent, fontWeight = FontWeight.Bold, fontSize = EditorTypography.label)
                }
                TextButton(onClick = { pagesOpen = !pagesOpen }) {
                    Text(if (pagesOpen) "Hide pages" else "Show pages", color = t.onStage, fontSize = EditorTypography.label)
                }
            }
            if (pagesOpen) Row(Modifier.fillMaxWidth().background(t.stageBar)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pages.forEachIndexed { i, pg ->
                    val sel = i == pageIndex
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { pageIndex = i; bmp = pg }
                            .semantics { contentDescription = "Page ${i + 1}" }) {
                        Image(remember(pg) { Core.scaleDown(pg, 160) }.asImageBitmap(),
                            "Page ${i + 1}", Modifier.width(44.dp).height(56.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(if (sel) 2.5.dp else 1.dp,
                                    if (sel) t.accent else t.onStage.copy(alpha = 0.35f),
                                    RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
                        Text("${i + 1}", color = if (sel) t.accent else t.onStage, fontSize = EditorTypography.badge,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            if (pagesOpen && pages.size > 1) {
                Row(Modifier.fillMaxWidth().background(t.stageBar)
                    .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        if (pageIndex > 0) {
                            val l = pages.toMutableList()
                            val tmp = l[pageIndex - 1]; l[pageIndex - 1] = l[pageIndex]; l[pageIndex] = tmp
                            pages = l; pageIndex -= 1; status = "Page moved"
                        }
                    }) { Text("Move left", color = t.onStage, fontSize = EditorTypography.label) }
                    TextButton(onClick = {
                        if (pageIndex < pages.lastIndex) {
                            val l = pages.toMutableList()
                            val tmp = l[pageIndex + 1]; l[pageIndex + 1] = l[pageIndex]; l[pageIndex] = tmp
                            pages = l; pageIndex += 1; status = "Page moved"
                        }
                    }) { Text("Move right", color = t.onStage, fontSize = EditorTypography.label) }
                    TextButton(onClick = {
                        pages = pages.filterIndexed { i, _ -> i != pageIndex }
                        pageIndex = pageIndex.coerceAtMost(pages.lastIndex)
                        bmp = pages.getOrNull(pageIndex); status = "Page removed"
                    }) { Text("Remove page", color = t.danger, fontSize = EditorTypography.label) }
                }
            }
            // Filter thumbnail strip: actual document thumbnails
            Row(Modifier.fillMaxWidth().background(t.stage)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Original", "Lighten", "Magic", "B/W", "Grayscale").forEach { f ->
                    val selected = f == filter
                    val thumb = remember(f, b) {
                        Core.scaleDown(Core.filter(b, f, 0f, 0f), 240)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(76.dp).clickable { filter = f }) {
                        Box(Modifier.fillMaxWidth().height(64.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(if (selected) 2.5.dp else 0.dp, t.accent,
                                RoundedCornerShape(6.dp))) {
                            Image(thumb.asImageBitmap(), f, Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop)
                            if (selected) Box(Modifier.align(Alignment.Center)
                                .clip(RoundedCornerShape(999.dp))
                                .background(t.stage.copy(alpha = 0.45f))
                                .clickable { sheet = "adjust" }
                                .padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Text("Adjust", color = t.onStage, fontSize = EditorTypography.label)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(f, color = if (selected) t.accent else t.onStage,
                            fontSize = EditorTypography.label,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            // Bottom bar 1:1
            Row(Modifier.fillMaxWidth().background(t.stageBar)
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                @Composable fun EdBtn(icon: ImageVector, label: String, act: () -> Unit) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).clickable { act() }
                            .padding(vertical = 6.dp)) {
                        Icon(icon, label, tint = t.onStage, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.height(4.dp))
                        Text(label, color = t.onStage, fontSize = EditorTypography.label)
                    }
                }
                EdBtn(Icons.Outlined.RotateLeft, "Left") {
                    bmp = Core.rotate(b, -90f); status = "Rotated"
                }
                EdBtn(Icons.Outlined.Draw, "Markup") { drawing = true }
                EdBtn(Icons.Outlined.TextFields, "Extract Text") {
                    status = "Reading text..."; sheet = "text"
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                        .process(InputImage.fromBitmap(edited()!!, 0))
                        .addOnSuccessListener { r -> ocrText = r.text
                            status = if (r.text.isBlank()) "No text found on this page."
                            else "Text extracted (" + Engines.plural(r.text.length, "character") + ")"; sheet = "text" }
                        .addOnFailureListener { e -> status = "Reading text did not work. Try again." }
                }
                EdBtn(Icons.Outlined.Gesture, "Sign") { drawing = true }
                Box(Modifier.width(76.dp).height(52.dp)
                    .clip(RoundedCornerShape(12.dp)).background(t.accentFill)
                    .semantics { contentDescription = "Export" }
                    .clickable { sheet = "export" }, Alignment.Center) {
                    Icon(Icons.Outlined.Check, "Export", tint = t.onAccentFill,
                        modifier = Modifier.size(28.dp))
                }
            }
        }
    }
    // Sheets: adjust / export grouped / extracted text
    AnimatedVisibility(sheet != "none", Modifier.align(Alignment.BottomCenter),
        enter = if (reducedMotion) fadeIn(tween(0)) else slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
        exit = if (reducedMotion) fadeOut(tween(0)) else slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160))) {
        val b2 = bmp
        Column(Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(t.surface)
            .border(1.dp, t.hairline.copy(alpha = 0.6f),
                RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .navigationBarsPadding().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(when (sheet) { "adjust" -> "Adjust"; "text" -> "Extracted text"
                    else -> "Export" },
                    color = t.ink, fontSize = EditorTypography.title, fontWeight = FontWeight.Bold,
                    fontFamily = headlineFont, modifier = Modifier.weight(1f))
                Box(Modifier.size(48.dp).clickable { sheet = "none" }, Alignment.Center) {
                    Icon(Icons.Outlined.Close, "Close", tint = t.inkSoft,
                        modifier = Modifier.size(22.dp))
                }
            }
            if (b2 != null) {
                @Composable fun SheetRow(icon: ImageVector, label: String, act: () -> Unit) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .clickable { act() }.padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, label, tint = t.accent, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(label, color = t.ink, fontSize = EditorTypography.body)
                    }
                }
                when (sheet) {
                    "adjust" -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Brightness ", color = t.inkSoft, fontSize = EditorTypography.label)
                            OdometerNumber((bright * 100).toInt(), "") { v ->
                                Text(v, color = t.ink, fontSize = EditorTypography.label, fontWeight = FontWeight.Bold) }
                        }
                        Slider(bright, { bright = it }, valueRange = -0.5f..0.5f,
                            colors = androidx.compose.material3.SliderDefaults.colors(
                                thumbColor = t.accent, activeTrackColor = t.accent))
                        OutlinedTextField(watermark, { watermark = it },
                            label = { Text("Watermark text (optional)") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedTextColor = t.ink, unfocusedTextColor = t.ink,
                                focusedLabelColor = t.accent, unfocusedLabelColor = t.inkSoft,
                                focusedBorderColor = t.accent, unfocusedBorderColor = t.hairline,
                                focusedContainerColor = t.panel, unfocusedContainerColor = t.panel,
                                cursorColor = t.accent))
                        if (watermark.isNotBlank()) SheetRow(Icons.Outlined.WaterDrop, "Apply watermark") {
                            bmp = Core.watermark(b2, watermark); status = "Watermark applied"; sheet = "none"
                        }
                    }
                    "text" -> {
                        if (status == "Reading text...") {
                            SkeletonRows(rows = 4, label = "Reading text")
                            Spacer(Modifier.height(10.dp))
                            Text("Reading text...", color = t.inkSoft,
                                fontSize = EditorTypography.labelLarge)
                        } else Text(ocrText.ifBlank { "No text found on this page." },
                            color = t.inkSoft, fontSize = EditorTypography.labelLarge,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()))
                    }
                    else -> {
                        Text("Export", color = t.inkSoft, fontSize = EditorTypography.label,
                            fontWeight = FontWeight.Bold)
                        SheetRow(Icons.Outlined.PictureAsPdf, "Image to PDF") {
                            val allPages = if (pages.size > 1)
                                pages.mapIndexed { i, pg ->
                                    if (i == pageIndex) edited()!! else Core.filter(pg, filter, bright, 0f) }
                            else listOf(edited()!!)
                            bg({ val f = Core.imagesToPdf(ctx, allPages, Core.safeName(docTitle) + ".pdf")
                                mainHandler.post { lastFile = f; lastPdf = f; docsTick++ }
                                "PDF saved (" + Engines.plural(allPages.size, "page") + ", ${f.length() / 1024} KB)" }) { haptic(HapticKind.ExportSuccess); status = it }
                            sheet = "none"
                        }
                        SheetRow(Icons.Outlined.Image, "Save JPG") {
                            bg({ val f = Core.saveJpg(ctx, edited()!!)
                                mainHandler.post { lastFile = f; docsTick++ }
                                "JPG saved (${f.length() / 1024} KB)" }) { status = it }
                            sheet = "none"
                        }
                        SheetRow(Icons.Outlined.TableChart, "Excel") {
                            val rows = ocrText.lines().filter { it.isNotBlank() }
                                .map { it.split(Regex("\\s{2,}|\\t")).map { c -> c.trim() } }
                            if (rows.isEmpty()) status = "Extract Text first, then Excel."
                            else bg({ val f = Core.writeXlsx(ctx, rows)
                                mainHandler.post { lastFile = f; docsTick++ }
                                "Excel saved (${f.length() / 1024} KB)" }) { status = it }
                            sheet = "none"
                        }
                        SheetRow(Icons.Outlined.Slideshow, "PPT") {
                            bg({ val f = Core.writePptx(ctx, "Scan",
                                ocrText.lines().filter { it.isNotBlank() }, edited())
                                mainHandler.post { lastFile = f; docsTick++ }
                                "Slides saved (${f.length() / 1024} KB)" }) { status = it }
                            sheet = "none"
                        }
                        SheetRow(Icons.Outlined.ViewDay, "Long Image") {
                            bg({ val f = Core.longImage(ctx, if (pages.size > 1) pages else listOf(edited()!!))
                                mainHandler.post { lastFile = f; docsTick++ }
                                "Long image saved (${f.length() / 1024} KB)" }) { status = it }
                            sheet = "none"
                        }
                        Text("Tools", color = t.inkSoft, fontSize = EditorTypography.label,
                            fontWeight = FontWeight.Bold)
                        SheetRow(Icons.Outlined.Portrait, "ID Photo") {
                            bg({ val f = Core.idPhoto(ctx, edited()!!, 35f, 45f)
                                mainHandler.post { lastFile = f; docsTick++ }
                                "ID photo saved" }) { status = it }
                            sheet = "none"
                        }
                        SheetRow(Icons.Outlined.QrCodeScanner, "QR / Barcode") {
                            status = "Scanning code..."
                            BarcodeScanning.getClient().process(InputImage.fromBitmap(b2, 0))
                                .addOnSuccessListener { codes ->
                                    status = codes.firstOrNull()?.rawValue?.let { "Code: $it" }
                                        ?: "No QR/barcode found on this page." }
                                .addOnFailureListener { e -> status = "Code scan did not work. Try again." }
                            sheet = "none"
                        }
                        SheetRow(Icons.Outlined.PictureAsPdf, "PDF to Image") {
                            val pdf = lastPdf
                            if (pdf == null) status = "Import a PDF or make one first."
                            else bg({ val fs = Core.pdfToImages(ctx, pdf)
                                mainHandler.post { lastFile = fs.firstOrNull(); docsTick++ }
                                "PDF to image: " + Engines.plural(fs.size, "page") + " saved" }) { status = it }
                            sheet = "none"
                        }
                        SheetRow(Icons.Outlined.CallSplit, "Split PDF") {
                            val pdf = lastPdf
                            if (pdf == null) status = "Import a PDF first."
                            else bg({ val fs = Core.splitPdf(ctx, pdf)
                                mainHandler.post { docsTick++ }
                                "Split into " + Engines.plural(fs.size, "PDF") }) { status = it }
                            sheet = "none"
                        }
                        SheetRow(Icons.Outlined.Share, "Share last file") {
                            val f = lastFile
                            if (f == null) status = "Save something first, then share."
                            else runCatching { shareFile(ctx, f) }
                                .onFailure { status = "Sharing did not work. Try again." }
                            sheet = "none"
                        }
                    }
                }
            }
        }
    }
    }
    return
}

}
