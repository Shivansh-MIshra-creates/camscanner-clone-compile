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
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import app.scanner.editor.v2.EditorThemeId
import app.scanner.editor.v2.theme
import app.scanner.editor.v2.tokensFor
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        // Test/deep-link hook: theme + onboarding flag only, nothing sensitive.
        intent?.let { i ->
            val e = getSharedPreferences("scanner", Context.MODE_PRIVATE).edit()
            i.getStringExtra("theme")?.let { e.putString("theme", it) }
            if (i.hasExtra("onboarded")) e.putBoolean("onboarded", i.getBooleanExtra("onboarded", false))
            e.apply()
        }
        enableEdgeToEdge()
        setContent { App() }
    }
}

/** Export-done alert (the real feature behind POST_NOTIFICATIONS). */
private fun notifyDone(ctx: Context, text: String) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return
    val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
    nm.createNotificationChannel(NotificationChannel(
        "exports", "Exports", NotificationManager.IMPORTANCE_DEFAULT))
    runCatching {
        NotificationManagerCompat.from(ctx).notify(1001,
            NotificationCompat.Builder(ctx, "exports")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Scanner")
                .setContentText(text)
                .setAutoCancel(true).build())
    }
}

val mainHandler = Handler(Looper.getMainLooper())
fun bg(work: () -> String, done: (String) -> Unit) {
    Thread {
        val msg = try { work() } catch (e: Exception) { "That did not work. Try again." }
        mainHandler.post { done(msg) }
    }.start()
}

fun shareFile(ctx: Context, f: File) {
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    val type = when (f.extension.lowercase()) {
        "pdf" -> "application/pdf"; "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        else -> "*/*"
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        this.type = type; putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(intent, "Share ${f.name}"))
}



/** Soft luminous edge glow (reel type, not flat border): layered inset
 *  strokes + two travelling glow pools around the perimeter, breathing.
 *  No particles, no grain. Reduced motion = static soft edge. */
@Composable
private fun EdgeGlow(primary: Color, secondary: Color, strength: Float, reduced: Boolean) {
    // Siri-style edge light: luminous inset bloom travelling the perimeter.
    // Finite (reels: never loop forever): ~2 travel cycles + breathing,
    // then settles to a soft static edge. Reduced motion = static soft edge.
    val phase = remember { Animatable(0.12f) }
    val breath = remember { Animatable(if (reduced) 0.85f else 0.62f) }
    LaunchedEffect(reduced) {
        if (!reduced) {
            launch {
                phase.animateTo(2.12f, tween(5600, easing = LinearEasing))
            }
            repeat(3) {
                breath.animateTo(1f, tween(1050, easing = FastOutSlowInEasing))
                breath.animateTo(0.62f, tween(1050, easing = FastOutSlowInEasing))
            }
            breath.animateTo(0.8f, tween(600, easing = FastOutSlowInEasing))
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        // Reel geometry (Charles Liu, Sir side-by-side 04:43): thick soft
        // aura band ~10% of screen width, bright rim at the very edge,
        // bloom falloff into dark centre, corners hottest. NOT a border.
        val band = w * 0.11f
        val a = strength * breath.value
        // Four edge aura gradients (rim bright -> transparent at band depth)
        drawRect(Brush.horizontalGradient(
            listOf(primary.copy(alpha = 0.85f * a), primary.copy(alpha = 0.38f * a),
                primary.copy(alpha = 0.10f * a), Color.Transparent),
            startX = 0f, endX = band))
        drawRect(Brush.horizontalGradient(
            listOf(Color.Transparent, primary.copy(alpha = 0.10f * a),
                primary.copy(alpha = 0.38f * a), primary.copy(alpha = 0.85f * a)),
            startX = w - band, endX = w))
        drawRect(Brush.verticalGradient(
            listOf(primary.copy(alpha = 0.85f * a), primary.copy(alpha = 0.38f * a),
                primary.copy(alpha = 0.10f * a), Color.Transparent),
            startY = 0f, endY = band))
        drawRect(Brush.verticalGradient(
            listOf(Color.Transparent, primary.copy(alpha = 0.10f * a),
                primary.copy(alpha = 0.38f * a), primary.copy(alpha = 0.85f * a)),
            startY = h - band, endY = h))
        // Corners hottest
        listOf(Offset(0f, 0f), Offset(w, 0f), Offset(0f, h), Offset(w, h)).forEach { c ->
            drawRect(Brush.radialGradient(
                listOf(secondary.copy(alpha = 0.55f * a), primary.copy(alpha = 0.22f * a),
                    Color.Transparent),
                center = c, radius = band * 1.9f))
        }
        // Bright rim core, softened by two wider faint strokes
        listOf(10.dp.toPx() to 0.30f, 5.dp.toPx() to 0.55f, 2.dp.toPx() to 0.95f)
            .forEach { (widthPx, alpha) ->
                drawRoundRect(
                    color = primary.copy(alpha = alpha * a),
                    topLeft = Offset(widthPx / 2f, widthPx / 2f),
                    size = Size(w - widthPx, h - widthPx),
                    cornerRadius = CornerRadius(30.dp.toPx(), 30.dp.toPx()),
                    style = Stroke(width = widthPx))
            }
        // Travelling intensity pool along the perimeter
        fun perimeterPoint(t: Float): Offset {
            val per = 2f * (w + h); var d = ((t % 1f) + 1f) % 1f * per
            return when {
                d < w -> Offset(d, 0f)
                d < w + h -> Offset(w, d - w)
                d < 2f * w + h -> Offset(w - (d - w - h), h)
                else -> Offset(0f, h - (d - 2f * w - h))
            }
        }
        listOf(phase.value to primary, phase.value + 0.5f to secondary).forEach { (t, col) ->
            val c = perimeterPoint(t)
            drawRect(Brush.radialGradient(
                colors = listOf(col.copy(alpha = 0.50f * a),
                    col.copy(alpha = 0.18f * strength), Color.Transparent),
                center = c, radius = w * 0.46f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun App() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("scanner", Context.MODE_PRIVATE) }
    val intent = (ctx as? Activity)?.intent
    var themeId by remember {
        mutableStateOf(runCatching { EditorThemeId.valueOf(
            intent?.getStringExtra("theme") ?: prefs.getString("theme", "") ?: "") }
            .getOrDefault(EditorThemeId.CARBON_LIME))
    }
    var onboarded by remember { mutableStateOf(
        if (intent?.hasExtra("onboarded") == true) intent.getBooleanExtra("onboarded", false)
        else prefs.getBoolean("onboarded", false)) }
    val screenState = remember { mutableStateOf(
        when (intent?.getStringExtra("open")) { "camera" -> "camera"; "batch" -> "batch"; else -> "home" }) }
    var screen by screenState
    val toolState = remember { mutableStateOf("Scan") }
    var tool by toolState
    val bmpState = remember { mutableStateOf<Bitmap?>(null) }
    var bmp by bmpState
    var originalBmp by remember { mutableStateOf<Bitmap?>(null) }
    var batchPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var batchSel by remember { mutableIntStateOf(0) }
    val pagesState = remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    val addingPageState = remember { mutableStateOf(false) }
    val pageIndexState = remember { mutableIntStateOf(0) }
    val statusState = remember { mutableStateOf("Scan a page, or bring one in from your files.") }
    var status by statusState
    // Fix round 6: batch recovery. Pages persist to filesDir/batch/
    // page_N.jpg on every change (list order = export order) and are
    // restored on launch; originals the pages came from are retained.
    var batchLoaded by remember { mutableStateOf(false) }
    var batchSkipPersist by remember { mutableStateOf(false) }
    var batchConfirmCancel by remember { mutableStateOf(false) }
    val batchGen = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    val batchLock = remember { Any() }
    fun persistBatch(pages: List<Bitmap>) {
        val gen = batchGen.incrementAndGet()
        Thread {
            synchronized(batchLock) {
                if (gen == batchGen.get()) runCatching {
                    val dir = File(ctx.filesDir, "batch").apply { mkdirs() }
                    pages.forEachIndexed { i, pg ->
                        val tmp = File(dir, Engines.batchPageName(i) + ".tmp")
                        tmp.outputStream().use { pg.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                        val dst = File(dir, Engines.batchPageName(i))
                        if (!tmp.renameTo(dst)) { tmp.copyTo(dst, overwrite = true); tmp.delete() }
                    }
                    dir.listFiles()?.forEach { f ->
                        val idx = Engines.batchPageIndex(f.name)
                        if ((idx != null && idx >= pages.size) || f.name.endsWith(".tmp")) f.delete()
                    }
                }
            }
        }.start()
    }
    LaunchedEffect(Unit) {
        bg({
            val dir = File(ctx.filesDir, "batch")
            val files = dir.listFiles()
                ?.filter { Engines.batchPageIndex(it.name) != null }
                ?.sortedBy { Engines.batchPageIndex(it.name) } ?: emptyList()
            val loaded = files.mapNotNull {
                runCatching { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
            mainHandler.post {
                if (batchPages.isEmpty() && loaded.isNotEmpty()) {
                    batchSkipPersist = true // already on disk; no re-encode
                    batchPages = loaded; batchSel = 0
                    status = "Batch recovered: ${loaded.size} page(s)"
                }
                batchLoaded = true
            }
            ""
        }) { }
    }
    LaunchedEffect(batchPages, batchLoaded) {
        if (batchLoaded) {
            if (batchSkipPersist) batchSkipPersist = false else persistBatch(batchPages)
        }
    }
    val ocrTextState = remember { mutableStateOf("") }
    var ocrText by ocrTextState
    val lastFileState = remember { mutableStateOf<File?>(null) }
    var lastFile by lastFileState
    val lastPdfState = remember { mutableStateOf<File?>(null) }
    var lastPdf by lastPdfState
    val docsTickState = remember { mutableIntStateOf(0) }
    var docsTick by docsTickState
    val filterState = remember { mutableStateOf("Original") }
    var filter by filterState
    val brightState = remember { mutableFloatStateOf(0f) }
    var bright by brightState
    val cropInsetState = remember { mutableFloatStateOf(0f) }
    var cropInset by cropInsetState
    val watermarkState = remember { mutableStateOf("") }
    var watermark by watermarkState
    val drawingState = remember { mutableStateOf(false) }
    var drawing by drawingState
    val strokesState = remember { mutableStateOf<List<List<Pair<Float, Float>>>>(emptyList()) }
    var strokes by strokesState
    var previewSize by remember { mutableStateOf(IntSize.Zero) }

    fun finishOnboarding() {
        prefs.edit().putBoolean("onboarded", true).apply(); onboarded = true
    }
    fun edited(): Bitmap? = bmp?.let {
        var b = it
        if (cropInset > 0.01f) b = Core.cropInset(b, cropInset)
        Core.filter(b, filter, bright, 0f)
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) bg({ val b = Core.load(ctx, uri); mainHandler.post { bmp = b; originalBmp = b; screen = "crop" }; "Page ready" }) { status = it }
    }
    var batchReplace by remember { mutableStateOf(false) }
    val pickBatch = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) bg({ val b = Core.load(ctx, uri)
            mainHandler.post {
                if (batchReplace && batchPages.isNotEmpty()) {
                    batchPages = batchPages.mapIndexed { i, pg -> if (i == batchSel) b else pg }
                    status = "Page ${batchSel + 1} retaken"
                } else {
                    batchPages = batchPages + b; batchSel = batchPages.lastIndex
                    status = "Batch: ${batchPages.size} page(s)"
                }
                batchReplace = false
            }; "Batch page added" }) { status = it }
    }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) bg({
            val f = Core.copyUriToFile(ctx, uri, "Import-${Core.stamp()}.pdf")
            mainHandler.post { lastPdf = f; lastFile = f; docsTick++ }
            "PDF imported. Use PDF to Image, Split or Merge."
        }) { status = it }
    }
    var onboardStep by remember { mutableIntStateOf(0) }
    var animOn by remember { mutableStateOf(prefs.getBoolean("animOn", true)) }
    var grainOn by remember { mutableStateOf(prefs.getBoolean("grainOn", true)) }
    var glowOn by remember { mutableStateOf(prefs.getBoolean("glowOn", true)) }
    var notifOn by remember { mutableStateOf(prefs.getBoolean("notifOn", true)) }
    var camGranted by remember { mutableStateOf(
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var camAsked by remember { mutableStateOf(prefs.getBoolean("camAsked", false)) }
    var camDenyCount by remember { mutableIntStateOf(prefs.getInt("camDenyCount", 0)) }
    // Settings return refresh: re-read permission on every ON_RESUME.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                camGranted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                camAsked = prefs.getBoolean("camAsked", false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    var notifGranted by remember { mutableStateOf(
        Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()) { res ->
        res[Manifest.permission.CAMERA]?.let { camGranted = it; camAsked = true
            camDenyCount = if (it) 0 else camDenyCount + 1
            prefs.edit().putBoolean("camAsked", true).putInt("camDenyCount", camDenyCount).apply() }
        res[Manifest.permission.POST_NOTIFICATIONS]?.let { notifGranted = it }
    }
    fun askPerms(vararg perms: String) { permLauncher.launch(arrayOf(*perms)) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b ->
        if (b != null) { bmp = Core.scaleDown(b, 2400); status = "Captured ${bmp!!.width}x${bmp!!.height}"; screen = "editor" }
    }

    EditorTheme(themeId) {
        val t = theme()
        val reducedMotion = LocalReducedMotion.current || !animOn
        LaunchedEffect(status) {
            if (status.contains("saved", true) && onboarded && notifOn) notifyDone(ctx, status)
        }
        // Motion budget: 100-200ms micro, 200-350ms transitions, onboarding
        // delight <=600ms; max 2-3 elements moving; reduced = instant.
        val screenEnter = remember { Animatable(0f) }
        LaunchedEffect(onboarded, screen) {
            if (reducedMotion) screenEnter.snapTo(1f) else {
                screenEnter.snapTo(0f)
                screenEnter.animateTo(1f, tween(250, easing = FastOutSlowInEasing))
            }
        }
        val headlineFont = FontFamily(Font(R.font.oswald_bold, FontWeight.Bold))
        // Sir 04:43: heading and subheading DIFFERENT fonts. Heading =
        // Oswald condensed bold (Strave/Edition type). Subheading/body =
        // Space Grotesk (OFL, clean sharp). Golden scale 42/26/16.
        val bodyFont = FontFamily(
            Font(R.font.space_grotesk_regular, FontWeight.Normal),
            Font(R.font.space_grotesk_medium, FontWeight.Medium),
            Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
            Font(R.font.space_grotesk_semibold, FontWeight.Bold))
        MaterialTheme(typography = Typography(
            bodyLarge = TextStyle(fontFamily = bodyFont),
            bodyMedium = TextStyle(fontFamily = bodyFont),
            bodySmall = TextStyle(fontFamily = bodyFont),
            labelLarge = TextStyle(fontFamily = bodyFont, fontWeight = FontWeight.SemiBold),
            titleMedium = TextStyle(fontFamily = bodyFont))) {
        Box(Modifier.fillMaxSize()) {
        fun mix(a: Color, b: Color, f: Float) = androidx.compose.ui.graphics.lerp(a, b, f)
        val palA=t.palA; val palB=t.palB; val palC=t.palC
        val isMocha = themeId == EditorThemeId.CHARCOAL_AMBER
        // Clean colour grading (Sir 04:35/04:36): near-solid professional base,
        // gradient ONLY as controlled glow pools. No muddy wash, no grain,
        // no particles/speckles anywhere in the background.
        val baseTop=t.baseTop
        val baseBottom=t.baseBottom
        val view = LocalView.current
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // True edge-to-edge: transparent system bars, app background shows
            // through; insets (status/navigation padding) keep content clear.
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = isMocha
                isAppearanceLightNavigationBars = isMocha
            }
        }
        // Telegram Cloud Drive UI v3 background type (Sir 04:37), recoloured
        // with Sir palettes: solid deep base + 3 large radial glow pools
        // (accent 20% top-left, brand 22% bottom-right, deep 28% top-right)
        // + subtle film grain overlay 5% (fractal noise tile, NOT speckles).
        val grainTile = remember {
            // Crunchy film grain (Sir 04:40): per-pixel fractal-ish noise,
            // contrast-stretched, theme-tinted at draw time via overlay.
            // Texture, never dots/particles: grain size = 1 device px.
            val n = 256
            var seed = 0x51AB3L
            fun rnd(): Float { seed = seed * 6364136223846793005L + 1442695040888963407L
                return ((seed ushr 33) and 0xFFFFFF) / 16777216f }
            val raw = FloatArray(n * n) { rnd() }
            val px = IntArray(n * n)
            for (y in 0 until n) for (x in 0 until n) {
                val i = y * n + x
                val blur = (raw[i] * 2f + raw[y * n + (x + 1) % n] +
                    raw[((y + 1) % n) * n + x]) / 4f
                val v = ((blur - 0.5f) * 1.9f + 0.5f).coerceIn(0f, 1f)
                val g = (v * 255).toInt()
                px[i] = android.graphics.Color.rgb(g, g, g)
            }
            Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(baseTop, baseBottom)))
            drawRect(Brush.radialGradient(
                colors = listOf(palB.copy(alpha = if (isMocha) 0.10f else 0.14f), Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * -0.06f),
                radius = size.width * 0.72f))
            drawRect(Brush.radialGradient(
                colors = listOf(mix(palB, palC, 0.35f).copy(alpha = if (isMocha) 0.12f else 0.15f), Color.Transparent),
                center = Offset(size.width * 0.96f, size.height * 1.08f),
                radius = size.width * 0.88f))
            drawRect(Brush.radialGradient(
                colors = listOf((if (isMocha) palC else palA).copy(alpha = if (isMocha) 0.34f else 0.28f), Color.Transparent),
                center = Offset(size.width * 0.78f, size.height * 0.08f),
                radius = size.width * 0.55f))
        }
        // Theme change: token colours crossfade atomically (EditorTheme),
        // no wipe overlay / low-contrast intermediate state.
        // Edge glow: strong on onboarding, subtle on home. Drawn over the
        // background, under content column below? No: luminous edge sits
        // above everything at the very perimeter, intercepts no touches.
        EdgeGlow(primary = if (isMocha) palB else t.accent, secondary = palC, strength = if (!glowOn) 0f else if (!onboarded) 0.34f else if (status.endsWith("...")) 0.7f else 0.15f, reduced = reducedMotion)
        Canvas(Modifier.fillMaxSize()) {
            val tile = 128.dp.toPx().toInt()
            var ty = 0
            while (ty < size.height) {
                var tx = 0
                while (tx < size.width) {
                    drawImage(grainTile, dstOffset = PxOffset(tx, ty),
                        dstSize = PxSize(tile, tile), alpha = if (!grainOn) 0f else if (isMocha) 0.05f else 0.08f, blendMode = BlendMode.Overlay)
                    tx += tile
                }
                ty += tile
            }
        }
        if (onboarded && (screen == "camera" || screen == "crop" || screen == "editor")) {
            CameraCropEditor(t, headlineFont, reducedMotion, ctx,
                screenState, toolState, bmpState, statusState, ocrTextState, lastFileState, lastPdfState,
                docsTickState, filterState, brightState, cropInsetState, watermarkState, drawingState,
                strokesState, camGranted, camAsked, camDenyCount, pagesState, addingPageState, pageIndexState, { askPerms(it) },
                { pickImage.launch("image/*") }, { pickPdf.launch("application/pdf") },
                { edited() })
        }
        // ---- Fix round 5: real tool screens + batch assembly ----
        if (onboarded && (screen == "tool" || screen == "batch")) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).semantics { contentDescription = "Back" }
                        .clickable { screen = "home" }, Alignment.Center) {
                        Icon(Icons.Outlined.ArrowBack, "Back", tint = t.ink, modifier = Modifier.size(24.dp))
                    }
                    Text(if (screen == "batch") "Batch Scan" else tool, color = t.ink,
                        fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                }
                Spacer(Modifier.height(12.dp))
                @Composable fun ToolField(label: String, value: String, set: (String) -> Unit) {
                    OutlinedTextField(value, set, label = { Text(label) },
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                        singleLine = false,
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedTextColor = t.ink, unfocusedTextColor = t.ink,
                            focusedLabelColor = t.accent, unfocusedLabelColor = t.inkSoft,
                            focusedBorderColor = t.accent, unfocusedBorderColor = t.hairline,
                            focusedContainerColor = t.panel, unfocusedContainerColor = t.panel,
                            cursorColor = t.accent))
                    Spacer(Modifier.height(12.dp))
                }
                @Composable fun ToolBtn(label: String, primary: Boolean = true, act: () -> Unit) {
                    if (primary) Button(onClick = act, Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                        Text(label, fontWeight = FontWeight.SemiBold)
                    } else OutlinedButton(onClick = act, Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = t.accent)) {
                        Text(label, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                @Composable fun OutText(text: String) {
                    if (text.isNotBlank()) {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(t.surface).border(1.dp, t.hairline, RoundedCornerShape(16.dp))
                            .padding(14.dp)) {
                            Text(text, color = t.ink, fontSize = 16.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
                if (screen == "batch") {
                    Text("Add pages in order, retake or remove any page, then export one PDF. " +
                        "Pages are saved on this device as you go and recovered after a restart; " +
                        "export order follows the page order below. Originals are retained.",
                        color = t.inkSoft, fontSize = 15.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Batch: ${batchPages.size} page(s)", color = t.ink,
                        fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    if (batchPages.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            batchPages.forEachIndexed { i, pg ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable { batchSel = i }
                                        .semantics { contentDescription = "Batch page ${i + 1}" }) {
                                    Image(remember(pg) { Core.scaleDown(pg, 200) }.asImageBitmap(),
                                        "Batch page ${i + 1}",
                                        Modifier.width(76.dp).height(100.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(if (i == batchSel) 3.dp else 1.dp,
                                                if (i == batchSel) t.accent else t.hairline,
                                                RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop)
                                    Text("Page ${i + 1}", color = if (i == batchSel) t.accent else t.inkSoft,
                                        fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = {
                                if (batchSel > 0) {
                                    val l = batchPages.toMutableList()
                                    val tmp = l[batchSel - 1]; l[batchSel - 1] = l[batchSel]; l[batchSel] = tmp
                                    batchPages = l; batchSel -= 1; status = "Page moved"
                                }
                            }) { Text("Move left", color = t.accent, fontWeight = FontWeight.Bold) }
                            TextButton(onClick = {
                                if (batchSel < batchPages.lastIndex) {
                                    val l = batchPages.toMutableList()
                                    val tmp = l[batchSel + 1]; l[batchSel + 1] = l[batchSel]; l[batchSel] = tmp
                                    batchPages = l; batchSel += 1; status = "Page moved"
                                }
                            }) { Text("Move right", color = t.accent, fontWeight = FontWeight.Bold) }
                            TextButton(onClick = {
                                batchPages = batchPages.filterIndexed { i, _ -> i != batchSel }
                                batchSel = batchSel.coerceAtMost(maxOf(0, batchPages.lastIndex))
                                status = "Page removed. Batch: ${batchPages.size} page(s)"
                            }) { Text("Remove page", color = t.danger, fontWeight = FontWeight.Bold) }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    ToolBtn("Import page", false) { batchReplace = false; pickBatch.launch("image/*") }
                    if (batchPages.isNotEmpty()) {
                        ToolBtn("Retake page ${batchSel + 1}", false) {
                            batchReplace = true; pickBatch.launch("image/*")
                        }
                        ToolBtn("Export batch PDF") {
                            val pagesCopy = batchPages
                            bg({ val f = Core.imagesToPdf(ctx, pagesCopy, "Batch-${Core.stamp()}.pdf")
                                mainHandler.post { lastFile = f; lastPdf = f; docsTick++ }
                                "Batch PDF saved (${pagesCopy.size} page(s))" }) { status = it }
                        }
                        if (!batchConfirmCancel) {
                            ToolBtn("Cancel batch", false) { batchConfirmCancel = true }
                        } else {
                            Text("Cancel this batch? ${batchPages.size} saved page(s) will be " +
                                "removed from this device. Originals you imported from are retained.",
                                color = t.inkSoft, fontSize = 15.sp)
                            Spacer(Modifier.height(10.dp))
                            ToolBtn("Confirm cancel batch") {
                                batchPages = emptyList(); batchSel = 0
                                batchConfirmCancel = false
                                status = "Batch cancelled. Originals retained."
                            }
                            ToolBtn("Keep batch", false) { batchConfirmCancel = false }
                        }
                    }
                    OutText(status)
                } else when (tool) {
                    "Lock PDF" -> {
                        var password by remember { mutableStateOf("") }
                        var out by remember { mutableStateOf("") }
                        val src = lastPdf ?: Core.dir(ctx).listFiles()
                            ?.filter { it.extension.equals("pdf", true) && !it.name.contains("-locked") }
                            ?.maxByOrNull { it.lastModified() }
                        Text(if (src == null) "Save or import a PDF first, then lock it here."
                            else "Lock ${src.name} with a password. Reopening asks for it.",
                            color = t.inkSoft, fontSize = 15.sp)
                        Spacer(Modifier.height(12.dp))
                        ToolField("PDF password", password) { password = it }
                        ToolBtn("Lock this PDF") {
                            if (src == null) out = "No PDF yet."
                            else bg({ val f = Engines.lockPdf(ctx, src, password)
                                val enc = Engines.pdfIsEncrypted(ctx, f)
                                mainHandler.post { lastFile = f; docsTick++ }
                                "Locked PDF saved: ${f.name} (encrypted=$enc)" }) { out = it; status = it }
                        }
                        ToolBtn("Verify unlock") {
                            val locked = Core.dir(ctx).listFiles()
                                ?.filter { it.name.contains("-locked") }
                                ?.maxByOrNull { it.lastModified() }
                            if (locked == null) out = "Lock a PDF first."
                            else bg({ val n = Engines.verifyLockedPdf(ctx, locked, password)
                                "Unlock verified: ${locked.name} opens with password ($n page(s))" }) {
                                out = if (it.startsWith("Unlock")) it
                                    else "Unlock failed: wrong password."; status = out }
                        }
                        OutText(out)
                    }
                    "Translate" -> {
                        var input by remember { mutableStateOf(
                            ocrText.ifBlank { "Hello world document page one" }) }
                        var out by remember { mutableStateOf("") }
                        Text("English to Hindi, offline dictionary on this phone. " +
                            "Extract Text first to translate a scanned page.",
                            color = t.inkSoft, fontSize = 15.sp)
                        Spacer(Modifier.height(12.dp))
                        ToolField("Text to translate", input) { input = it }
                        ToolBtn("Translate now") {
                            val r = Engines.translateEnHi(input)
                            out = "Hindi: ${r.text}\n(${r.translated}/${r.total} words translated offline)"
                            status = "Translated ${r.translated}/${r.total} words"
                        }
                        OutText(out)
                    }
                    "Formula" -> {
                        var input by remember { mutableStateOf(
                            Engines.extractFormula(ocrText) ?: "12 + 8 * 3") }
                        var out by remember { mutableStateOf("") }
                        Text("Type a formula, or Extract Text on a formula page first. " +
                            "Supports + - * / ^ % ( ) sqrt pi.",
                            color = t.inkSoft, fontSize = 15.sp)
                        Spacer(Modifier.height(12.dp))
                        ToolField("Formula", input) { input = it }
                        ToolBtn("Calculate") {
                            out = runCatching {
                                val v = Engines.evalFormula(input)
                                "$input = ${Engines.formatNumber(v)}"
                            }.getOrElse { "Could not read that formula. Try 12 + 8 * 3." }
                            status = out
                        }
                        OutText(out)
                    }
                    "Erase", "Restore" -> {
                        var erased by remember { mutableStateOf<Bitmap?>(null) }
                        var out by remember { mutableStateOf("") }
                        // Fix round 6: user-defined erase region (bitmap
                        // fractions x0,y0,x1,y1), padding slider, undo stack.
                        var sel by remember { mutableStateOf<FloatArray?>(null) }
                        var brush by remember { mutableFloatStateOf(0.02f) }
                        var undoStack by remember { mutableStateOf<List<Bitmap?>>(emptyList()) }
                        val cur = bmp
                        if (cur == null) {
                            Text("Import a page first, then erase marks from it.",
                                color = t.inkSoft, fontSize = 15.sp)
                            Spacer(Modifier.height(12.dp))
                            ToolBtn("Import page") { pickImage.launch("image/*") }
                        } else {
                            Text(if (tool == "Erase")
                                "Drag on the Before page to select the marks, adjust the region " +
                                "size, then erase. No selection erases the centre band. " +
                                "Text outside the region is kept."
                                else "Restore brings back the original page before edits.",
                                color = t.inkSoft, fontSize = 15.sp)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("Before", color = t.ink, fontWeight = FontWeight.Bold)
                                    // Fit letterboxes: map drag px -> bitmap
                                    // fractions through the displayed rect.
                                    fun toBmp(px: Float, py: Float, bw: Int, bh: Int): Pair<Float, Float> {
                                        if (bw <= 0 || bh <= 0) return 0f to 0f
                                        val sc = minOf(bw.toFloat() / cur.width, bh.toFloat() / cur.height)
                                        val dw = cur.width * sc; val dh = cur.height * sc
                                        return ((px - (bw - dw) / 2f) / dw).coerceIn(0f, 1f) to
                                            ((py - (bh - dh) / 2f) / dh).coerceIn(0f, 1f)
                                    }
                                    Box(Modifier.fillMaxWidth().height(220.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .semantics { contentDescription = "Before - drag to select erase region" }
                                        .pointerInput(tool, cur) {
                                            if (tool == "Erase") detectDragGestures(
                                                onDragStart = { off ->
                                                    val p = toBmp(off.x, off.y, size.width, size.height)
                                                    sel = floatArrayOf(p.first, p.second, p.first, p.second)
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val p = toBmp(change.position.x, change.position.y,
                                                        size.width, size.height)
                                                    sel = sel?.let { floatArrayOf(it[0], it[1], p.first, p.second) }
                                                })
                                        }) {
                                        Image(cur.asImageBitmap(), "Before",
                                            Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                                        sel?.let { s ->
                                            Canvas(Modifier.fillMaxSize()) {
                                                val sc = minOf(size.width / cur.width, size.height / cur.height)
                                                val dw = cur.width * sc; val dh = cur.height * sc
                                                val ox = (size.width - dw) / 2f; val oy = (size.height - dh) / 2f
                                                val l = ox + minOf(s[0], s[2]) * dw
                                                val tp = oy + minOf(s[1], s[3]) * dh
                                                val rw = kotlin.math.abs(s[2] - s[0]) * dw
                                                val rh = kotlin.math.abs(s[3] - s[1]) * dh
                                                drawRect(t.accent.copy(alpha = 0.25f),
                                                    Offset(l, tp), Size(rw, rh))
                                                drawRect(t.accent, Offset(l, tp), Size(rw, rh),
                                                    style = Stroke(width = 2.dp.toPx()))
                                            }
                                        }
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("After", color = t.ink, fontWeight = FontWeight.Bold)
                                    val after = erased ?: originalBmp
                                    if (after != null) Image(after.asImageBitmap(), "After",
                                        Modifier.fillMaxWidth().height(220.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Fit)
                                    else Text("Not erased yet.", color = t.inkSoft)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            if (tool == "Erase") {
                                Text("Region size padding: ${(brush * 100).toInt()}%",
                                    color = t.inkSoft, fontSize = 14.sp)
                                Slider(value = brush, onValueChange = { brush = it },
                                    valueRange = 0f..0.06f,
                                    modifier = Modifier.fillMaxWidth()
                                        .semantics { contentDescription = "Erase region size" },
                                    colors = androidx.compose.material3.SliderDefaults.colors(
                                        thumbColor = t.accent, activeTrackColor = t.accent,
                                        inactiveTrackColor = t.hairline))
                                if (sel != null) TextButton(onClick = { sel = null }) {
                                    Text("Clear selection", color = t.accent, fontWeight = FontWeight.Bold)
                                }
                                ToolBtn("Erase selected region") {
                                    val src = erased ?: cur
                                    val rect = sel?.let {
                                        Engines.normalizeEraseRect(it[0], it[1], it[2], it[3], brush)
                                    } ?: Engines.EraseRect(0.06f, 0.30f, 0.88f, 0.22f)
                                    undoStack = undoStack + erased
                                    bg({ val e = Engines.smartErase(src, rect.fx, rect.fy, rect.fw, rect.fh)
                                        mainHandler.post { erased = e }
                                        "Marks erased" }) { out = it; status = it }
                                }
                                if (undoStack.isNotEmpty()) ToolBtn("Undo erase", false) {
                                    erased = undoStack.last()
                                    undoStack = undoStack.dropLast(1)
                                    out = "Erase undone"; status = out
                                }
                                if (erased != null) ToolBtn("Apply erased page") {
                                    bmp = erased; undoStack = emptyList(); sel = null
                                    out = "Erased page applied"; status = out
                                }
                            } else {
                                ToolBtn("Restore original") {
                                    val orig = originalBmp
                                    if (orig != null) {
                                        bmp = orig; erased = null
                                        undoStack = emptyList(); sel = null
                                        out = "Original restored"; status = out
                                    } else out = "No original saved for this page."
                                }
                            }
                            OutText(out)
                        }
                    }
                    "Widgets" -> {
                        var out by remember { mutableStateOf("") }
                        Text("Home-screen widgets: 2x1 one-tap Scan, 2x2 Scan / Files / Tools / Batch. " +
                            "Long-press your home screen, tap Widgets, choose Scanner.",
                            color = t.inkSoft, fontSize = 15.sp)
                        Spacer(Modifier.height(14.dp))
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(t.panel).border(2.dp, t.accent, RoundedCornerShape(20.dp))
                            .padding(16.dp)) {
                            Text("📷  Scan document", color = t.ink, fontSize = 17.sp,
                                fontWeight = FontWeight.Bold)
                            Text("2x1 widget preview", color = t.inkSoft, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(t.panel).border(2.dp, t.accent, RoundedCornerShape(20.dp))
                            .padding(16.dp)) {
                            Text("Scanner", color = t.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceAround) {
                                Text("📷 Scan", color = t.ink); Text("📁 Files", color = t.ink)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceAround) {
                                Text("🧰 Tools", color = t.ink); Text("📚 Batch", color = t.ink)
                            }
                            Text("2x2 widget preview", color = t.inkSoft, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(14.dp))
                        ToolBtn("Add widget") {
                            val mgr = android.appwidget.AppWidgetManager.getInstance(ctx)
                            val ok = if (mgr.isRequestPinAppWidgetSupported) {
                                mgr.requestPinAppWidget(
                                    android.content.ComponentName(ctx, ScannerWidget2x2::class.java),
                                    null, null)
                            } else false
                            out = if (ok) "Widget pin requested — confirm on your home screen."
                                else "Long-press home screen > Widgets > Scanner to add it."
                            status = out
                        }
                        OutText(out)
                    }
                    else -> OutText(status)
                }
                Spacer(Modifier.height(40.dp))
            }
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)
            .graphicsLayer { translationY = (1f - screenEnter.value) * 28f }) {
            if (onboarded && screen != "home") return@Column
            if (!onboarded && onboardStep == 2) {
                // Permissions step (Sir 04:43): every permission the app
                // needs, asked once here, each wired to a real feature.
                Spacer(Modifier.height(48.dp))
                Text("Permissions", color = t.ink, fontSize = 42.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                Spacer(Modifier.height(8.dp))
                Text("Two permissions, asked once. Nothing else, and your files still stay on this phone.",
                    color = t.inkSoft, fontSize = 16.sp)
                Spacer(Modifier.height(24.dp))
                @Composable fun PermRow(index: Int, icon: ImageVector, title: String, reason: String,
                                         granted: Boolean, onAllow: (() -> Unit)?) {
                    val enter = remember(title) { Animatable(if (reducedMotion) 1f else 0f) }
                    LaunchedEffect(title) {
                        if (!reducedMotion) {
                            kotlinx.coroutines.delay((index * 70).toLong())
                            enter.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
                        }
                    }
                    Row(Modifier.fillMaxWidth()
                        .graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 18f }
                        .clip(RoundedCornerShape(20.dp)).background(t.surface)
                        .border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                        .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(CircleShape).background(t.panel), Alignment.Center) {
                            Icon(icon, title, tint = t.accent, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(if (granted) "Allowed. You can change this anytime in Settings."
                                 else reason, color = t.inkSoft, fontSize = 14.sp)
                        }
                        if (granted) CheckmarkDraw(t.accent, "Allowed", 22.dp)
                        else if (onAllow != null) {
                            Button(onClick = onAllow, Modifier.height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                                Text("Allow", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                PermRow(0, Icons.Outlined.PhotoCamera, "Camera",
                    "For Smart Scan, so you can capture pages without leaving the app.",
                    camGranted) { askPerms(Manifest.permission.CAMERA) }
                PermRow(1, Icons.Outlined.Notifications, "Notifications",
                    "A quiet alert when a PDF, Excel or slides export finishes.",
                    notifGranted) {
                    if (Build.VERSION.SDK_INT >= 33) askPerms(Manifest.permission.POST_NOTIFICATIONS)
                    else notifGranted = true
                }
                PermRow(2, Icons.Outlined.Image, "Photos",
                    "No permission needed. Android's photo picker only shares the image you pick.",
                    true, null)
                Spacer(Modifier.weight(1f))
                if (!camGranted || !notifGranted) {
                    Button(onClick = {
                        val want = mutableListOf<String>()
                        if (!camGranted) want += Manifest.permission.CAMERA
                        if (!notifGranted && Build.VERSION.SDK_INT >= 33) want += Manifest.permission.POST_NOTIFICATIONS
                        if (want.isNotEmpty()) permLauncher.launch(want.toTypedArray())
                    }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                        Text("Allow all", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Button(onClick = { finishOnboarding() },
                    Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (camGranted && notifGranted) t.accent else t.panel,
                        contentColor = if (camGranted && notifGranted) t.onAccent else t.ink)) {
                    Text("Continue", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = { finishOnboarding() }, Modifier.fillMaxWidth()) {
                    Text("Skip for now — change later in Settings > Apps > Scanner > Permissions",
                        color = t.inkSoft, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
                return@Column
            }
            if (!onboarded) {
                // Staged 3D onboarding (Sir 04:44): sequenced, never one-go.
                // 1 edge glow ignites (EdgeGlow) 2 brackets draw corner by
                // corner, document rises w/ perspective, scan line sweeps
                // 3 heading letters cascade 4 subheading/chips after.
                // Feature page: crop snap / filter wipe / export checkmark
                // cards w/ parallax tilt. Progress dots stretch. Skip/Next
                // never blocked. Reduced motion = static final state.
                val stage = remember { Animatable(if (reducedMotion) 1f else 0f) }
                LaunchedEffect(onboardStep) {
                    if (!reducedMotion) {
                        stage.snapTo(0f)
                        stage.animateTo(1f, tween(1900, easing = LinearEasing))
                    } else stage.snapTo(1f)
                }
                fun seg(from: Float, to: Float): Float =
                    ((stage.value - from) / (to - from)).coerceIn(0f, 1f)
                Spacer(Modifier.height(8.dp))
                if (onboardStep == 0) {
                    // --- Logo build: brackets + document + scan sweep ---
                    Box(Modifier.fillMaxWidth().height(187.dp), Alignment.Center) {
                        val docP = seg(0.18f, 0.45f)
                        val scanP = seg(0.42f, 0.78f)
                        Box(Modifier.size(194.dp)
                            .graphicsLayer {
                                rotationX = (1f - docP) * 38f
                                rotationY = (1f - docP) * -22f
                                cameraDistance = 14f * density
                                translationY = (1f - docP) * 46f
                                alpha = docP
                                val sc = 0.82f + docP * 0.18f
                                scaleX = sc; scaleY = sc
                            }) {
                            Canvas(Modifier.fillMaxSize()) {
                                val w = size.width; val h = size.height
                                // soft shadow under document
                                drawRoundRect(t.stage.copy(alpha = 0.35f * docP),
                                    topLeft = Offset(w * 0.30f, h * 0.86f),
                                    size = Size(w * 0.42f, h * 0.05f),
                                    cornerRadius = CornerRadius(20f, 20f))
                                // document page
                                val dx = w * 0.31f; val dy = h * 0.16f
                                val dw = w * 0.38f; val dh = h * 0.68f
                                drawRoundRect(t.page,
                                    topLeft = Offset(dx, dy), size = Size(dw, dh),
                                    cornerRadius = CornerRadius(10f, 10f))
                                // page lines reveal under scan line
                                for (i in 0 until 6) {
                                    val ly = dy + dh * (0.16f + i * 0.13f)
                                    val revealed = ((scanP * dh + dy) > ly)
                                    if (revealed) drawRoundRect(
                                        t.inkSoft.copy(alpha = 0.75f),
                                        topLeft = Offset(dx + dw * 0.14f, ly),
                                        size = Size(dw * (if (i % 2 == 0) 0.72f else 0.52f), 5f),
                                        cornerRadius = CornerRadius(3f, 3f))
                                }
                                // scan line + glow trail
                                val sy = dy + scanP * dh
                                if (scanP in 0.01f..0.99f) {
                                    drawRect(Brush.verticalGradient(
                                        listOf(Color.Transparent, t.accent.copy(alpha = 0.35f)),
                                        startY = sy - h * 0.16f, endY = sy),
                                        topLeft = Offset(dx - w * 0.06f, sy - h * 0.16f),
                                        size = Size(dw + w * 0.12f, h * 0.16f))
                                    drawRoundRect(t.accent,
                                        topLeft = Offset(dx - w * 0.06f, sy - 2f),
                                        size = Size(dw + w * 0.12f, 4f),
                                        cornerRadius = CornerRadius(2f, 2f))
                                }
                                // brackets draw corner by corner
                                val arm = w * 0.17f; val inset = w * 0.10f
                                val corners = listOf(
                                    Offset(inset, inset) to (1f to 1f),
                                    Offset(w - inset, inset) to (-1f to 1f),
                                    Offset(w - inset, h - inset) to (-1f to -1f),
                                    Offset(inset, h - inset) to (1f to -1f))
                                corners.forEachIndexed { ci, (c, dir) ->
                                    val cp = seg(0.05f + ci * 0.09f, 0.20f + ci * 0.09f)
                                    if (cp > 0f) {
                                        val strokeW = 9f
                                        drawLine(t.accent, c,
                                            Offset(c.x + dir.first * arm * cp, c.y),
                                            strokeWidth = strokeW,
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                        drawLine(t.accent, c,
                                            Offset(c.x, c.y + dir.second * arm * cp),
                                            strokeWidth = strokeW,
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // Heading letters cascade with 3D flip
                    Row {
                        "Scanner".forEachIndexed { i, ch ->
                            val lp = seg(0.55f + i * 0.035f, 0.78f + i * 0.035f)
                            Text(ch.toString(), color = t.ink, fontSize = 42.sp,
                                fontWeight = FontWeight.Bold, fontFamily = headlineFont,
                                modifier = Modifier.graphicsLayer {
                                    alpha = lp
                                    translationY = (1f - lp) * 34f
                                    rotationX = (1f - lp) * -70f
                                    cameraDistance = 12f * density
                                })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val subP = seg(0.80f, 0.97f)
                    Text("Scan a page, tidy it up, save it as a PDF. It all stays on your phone. No account, nothing sent anywhere.",
                        color = t.inkSoft, fontSize = 16.sp,
                        modifier = Modifier.graphicsLayer {
                            alpha = subP; translationY = (1f - subP) * 18f })
                    Spacer(Modifier.height(24.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Icons.Outlined.DocumentScanner to "Scan", Icons.Outlined.Crop to "Crop", Icons.Outlined.PictureAsPdf to "PDF", Icons.Outlined.TextFields to "OCR").forEachIndexed { i, (chipIcon, chip) ->
                            val cp = seg(0.84f + i * 0.04f, 1f)
                            Box(Modifier.weight(1f).graphicsLayer {
                                    alpha = cp
                                    val sc = 0.7f + cp * 0.3f; scaleX = sc; scaleY = sc }
                                .clip(RoundedCornerShape(999.dp)).background(t.panel)
                                .border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                .height(40.dp).padding(horizontal = 8.dp), Alignment.Center) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(chipIcon, null, tint = t.accent, modifier = Modifier.size(16.dp))
                                    Text(chip, color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    listOf("Edges find the page for you", "Filters clean shadows and light", "Exports stay on this phone").forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(34.dp)) {
                            CheckmarkDraw(t.accent, "Included", 18.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(line, color = t.inkSoft, fontSize = 14.sp)
                        }
                    }
                } else {
                    // --- Feature page: 3 scanning-themed cards, parallax tilt ---
                    Text("Made for paper", color = t.ink, fontSize = 42.sp,
                        fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                    Spacer(Modifier.height(8.dp))
                    Text("Crop it clean, fix the light, send it anywhere.",
                        color = t.inkSoft, fontSize = 16.sp)
                    Spacer(Modifier.height(24.dp))
                    val cards = listOf(
                        Triple(Icons.Outlined.Crop, "Crop corners snap",
                            "Edges find the page and settle into place."),
                        Triple(Icons.Outlined.AutoFixHigh, "Filters wipe clean",
                            "Magic, B/W and lighten in one tap."),
                        Triple(Icons.Outlined.PictureAsPdf, "Export anywhere",
                            "PDF, Excel, slides or a long image."))
                    cards.forEachIndexed { i, (icon, title, sub) ->
                        val cp = seg(0.08f + i * 0.16f, 0.42f + i * 0.16f)
                        Row(Modifier.fillMaxWidth()
                            .graphicsLayer {
                                alpha = cp
                                translationX = (1f - cp) * (if (i % 2 == 0) 60f else -60f)
                                rotationY = (1f - cp) * (if (i % 2 == 0) 16f else -16f)
                                cameraDistance = 14f * density
                            }
                            .clip(RoundedCornerShape(20.dp)).background(t.surface)
                            .border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                            .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(52.dp).clip(CircleShape).background(t.panel),
                                Alignment.Center) {
                                if (i == 2 && cp > 0.7f) CheckmarkDraw(t.accent, "Done", 26.dp)
                                else Icon(icon, title, tint = t.accent, modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(title, color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text(sub, color = t.inkSoft, fontSize = 14.sp)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                // Progress dots stretch
                Row(Modifier.fillMaxWidth(), Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically) {
                    for (i in 0..2) {
                        val wDot by animateFloatAsState(if (i == onboardStep) 32f else 10f,
                            if (reducedMotion) tween(0) else spring(dampingRatio = 0.6f, stiffness = 500f),
                            label = "dotStretch")
                        Box(Modifier.width(wDot.dp).height(10.dp).clip(RoundedCornerShape(999.dp))
                            .background(if (i == onboardStep) t.accentFill else t.inkSoft.copy(alpha = 0.65f)))
                        if (i < 2) Spacer(Modifier.width(8.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth(), Alignment.Center) {
                    val startInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Button(onClick = { onboardStep = if (onboardStep == 0) 1 else 2 },
                        Modifier.fillMaxWidth().height(52.dp).pressScale(startInteraction),
                        interactionSource = startInteraction,
                        shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                        Text(if (onboardStep == 0) "Get started" else "Next",
                            fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(onClick = { finishOnboarding() }, Modifier.fillMaxWidth()) {
                    Text("Skip", color = t.inkSoft)
                }
                Spacer(Modifier.navigationBarsPadding())
                return@Column
            }

            // Clean home like original hierarchy: title + small appearance box,
            // search, 4-col quick actions, Recents, bottom nav + scan FAB.
            var tab by remember { mutableStateOf(
                when (intent?.getStringExtra("open")) { "files" -> "Files"; "tools" -> "Tools"; else -> "Home" }) }
            var selectedDoc by remember { mutableStateOf<File?>(null) }
            var selectedDocs by remember { mutableStateOf<Set<String>>(emptySet()) }
            var query by remember { mutableStateOf("") }
            val allTools = listOf("Scan", "Batch Scan", "ID Cards", "Extract Text", "ID Photo", "Import PDF", "Merge PDF",
                "Split PDF", "Excel", "PPT", "Long Image", "QR Code", "Sign", "Watermark", "Print / Share",
                "Book", "Slides", "Whiteboard", "Formula", "Translate", "Erase", "Restore", "Lock PDF", "Stamp", "Widgets")
            fun openTool(name: String) {
                tool = name
                when (name) {
                    "Scan", "ID Cards", "Book", "Whiteboard" -> screen = "camera"
                    "Import PDF" -> pickPdf.launch("application/pdf")
                    "Merge PDF" -> {
                        val pdf = lastPdf
                        if (pdf == null) status = "Import a PDF first, then Merge combines it with your last scan PDF."
                        else bg({
                            val scan = Core.dir(ctx).listFiles { f -> f.extension == "pdf" && f != pdf }
                                ?.maxByOrNull { it.lastModified() }
                                ?: throw IllegalStateException("Save a scan as a PDF first, then you can add another.")
                            val f = Core.mergePdfs(ctx, listOf(pdf, scan))
                            mainHandler.post { lastFile = f; lastPdf = f; docsTick++ }
                            "Merged PDF saved"
                        }) { status = it }
                    }
                    "Lock PDF", "Translate", "Formula", "Erase", "Restore", "Widgets" -> screen = "tool"
                    "Batch Scan" -> screen = "batch"
                    "Print / Share" -> {
                        val f = lastFile
                        if (f == null) status = "Save a document first, then Print / Share."
                        else runCatching { shareFile(ctx, f) }.onFailure { status = "Sharing did not work. Try again." }
                    }
                    else -> screen = "editor"
                }
            }
            var showAppearance by remember { mutableStateOf(false) }
            @Composable fun AppearanceBox() {
                // One small appearance button; tap opens the small theme box.
                Box {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(t.panel)
                        .border(1.dp, t.hairline, CircleShape)
                        .semantics { contentDescription = "Appearance" }
                        .clickable { showAppearance = !showAppearance }, Alignment.Center) {
                        Icon(Icons.Outlined.Palette, "Appearance", tint = t.accent, modifier = Modifier.size(20.dp))
                    }
                    if (showAppearance) {
                        val appEnter = remember { Animatable(if (reducedMotion) 1f else 0f) }
                        LaunchedEffect(Unit) {
                            if (!reducedMotion) appEnter.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                        }
                        Row(Modifier.align(Alignment.TopEnd).padding(top = 48.dp)
                            .graphicsLayer {
                                alpha = appEnter.value
                                val sc = 0.82f + appEnter.value * 0.18f
                                scaleX = sc; scaleY = sc
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
                            }
                            .clip(RoundedCornerShape(20.dp)).background(t.panel)
                            .border(1.dp, t.hairline, RoundedCornerShape(20.dp)).padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            val dots = EditorThemeId.values().map { it to tokensFor(it).accentFill }
                            dots.forEach { (id, c) ->
                                Box(Modifier.size(40.dp).clip(CircleShape)
                                    .semantics { contentDescription = id.label }
                                    .clickable { themeId = id; showAppearance = false
                                        prefs.edit().putString("theme", id.name).apply() },
                                    Alignment.Center) {
                                    Box(Modifier.size(22.dp).clip(CircleShape).background(c)
                                        .border(if (id == themeId) 2.dp else 0.dp, t.ink, CircleShape))
                                }
                            }
                        }
                    }
                }
            }
            fun toolIcon(name: String): ImageVector = when (name) {
                "Smart Scan", "Scan", "Batch Scan" -> Icons.Outlined.DocumentScanner
                "PDF Tools" -> Icons.Outlined.PictureAsPdf
                "Import PDF" -> Icons.Outlined.FileDownload
                "Merge PDF" -> Icons.Outlined.CallMerge
                "Split PDF" -> Icons.Outlined.CallSplit
                "Lock PDF" -> Icons.Outlined.Lock
                "Import Images", "Import" -> Icons.Outlined.Image
                "Import Files" -> Icons.Outlined.Folder
                "ID Cards" -> Icons.Outlined.Badge
                "Extract Text" -> Icons.Outlined.TextFields
                "ID Photo" -> Icons.Outlined.Portrait
                "All Tools" -> Icons.Outlined.Apps
                "Excel" -> Icons.Outlined.TableChart
                "PPT", "Slides" -> Icons.Outlined.Slideshow
                "Long Image" -> Icons.Outlined.ViewDay
                "QR Code" -> Icons.Outlined.QrCodeScanner
                "Sign" -> Icons.Outlined.Draw
                "Watermark" -> Icons.Outlined.WaterDrop
                "Print / Share" -> Icons.Outlined.Print
                "Book" -> Icons.Outlined.MenuBook
                "Whiteboard" -> Icons.Outlined.Draw
                "Formula" -> Icons.Outlined.Functions
                "Translate" -> Icons.Outlined.Translate
                "Erase" -> Icons.Outlined.AutoFixHigh
                "Restore" -> Icons.Outlined.Restore
                "Stamp" -> Icons.Outlined.Approval
                "Widgets" -> Icons.Outlined.Widgets
                else -> Icons.Outlined.Description
            }
            // Theme-only icon tints: 3 pastel families derived from THIS
            // theme's palette. No rainbow, no random hues (Sir 04:35).
            fun toolTint(name: String): Pair<Color, Color> {
                val group = when (name) {
                    "Smart Scan", "Scan", "Extract Text", "QR Code", "ID Cards", "Sign", "Stamp" -> 0
                    "PDF Tools", "Merge PDF", "Split PDF", "Import PDF", "Lock PDF", "Excel", "PPT", "Slides", "Book" -> 1
                    else -> 2
                }
                return listOf(t.panel to t.accent, t.surface to t.ink, t.panel to t.inkSoft)[group]
            }
            @Composable fun Quick(label: String, index: Int = 0, onClick: () -> Unit) {
                val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                var burst by remember { mutableIntStateOf(0) }
                LaunchedEffect(pressed) { if (pressed) burst++ }
                val squash by animateFloatAsState(
                    if (pressed && !reducedMotion) 0.88f else 1f,
                    if (reducedMotion) tween(0) else spring(dampingRatio = 0.45f, stiffness = 600f), label = "squash")
                // Staggered entrance (capped, one hero grid, reduced = instant)
                val enter = remember(label) { Animatable(if (reducedMotion) 1f else 0f) }
                LaunchedEffect(label) {
                    if (!reducedMotion && enter.value < 1f) {
                        kotlinx.coroutines.delay((index.coerceAtMost(11) * 32).toLong())
                        enter.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(84.dp).clip(RoundedCornerShape(20.dp))
                        .graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 18f }
                        .clickable(interactionSource = interaction, indication = null) { onClick() }
                        .padding(vertical = 4.dp)) {
                    Box(Modifier.size(52.dp), Alignment.Center) {
                        val (tintBg, tintFg) = toolTint(label)
                        Box(Modifier.size(52.dp).graphicsLayer { scaleX = 2f - squash; scaleY = squash }.clip(CircleShape)
                            .background(tintBg)
                            .border(1.dp, t.hairline.copy(alpha = 0.55f), CircleShape), Alignment.Center) {
                            Icon(toolIcon(label), label, tint = tintFg, modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(label, color = t.ink, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 14.sp, modifier = Modifier.heightIn(min = 38.dp))
                }
            }

            // Doc row: stagger enter + swipe-actions stretch + drag lift +
            // delete collapse (similar types, scored >=27; reduced = instant).
            @Composable fun DocRow(f: File, index: Int, displayName: String = f.name) {
                var deleting by remember(f.absolutePath) { mutableStateOf(false) }
                var dragging by remember(f.absolutePath) { mutableStateOf(false) }
                val collapse = remember(f.absolutePath) { Animatable(1f) }
                val offsetX = remember(f.absolutePath) { Animatable(0f) }
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                val enter = remember(f.absolutePath) { Animatable(if (reducedMotion) 1f else 0f) }
                LaunchedEffect(f.absolutePath) {
                    if (!reducedMotion && enter.value < 1f) {
                        kotlinx.coroutines.delay((index.coerceAtMost(8) * 40).toLong())
                        enter.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
                    }
                }
                LaunchedEffect(deleting) {
                    if (deleting) {
                        if (!reducedMotion) collapse.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                        f.delete(); docsTick++; status = "Deleted"
                    }
                }
                Box(Modifier.fillMaxWidth().height((60f * collapse.value).dp)
                    .graphicsLayer { alpha = enter.value * collapse.value; translationY = (1f - enter.value) * 16f }
                    .clip(RoundedCornerShape(16.dp))
                    .background(t.danger.copy(alpha = (-offsetX.value / 180f).coerceIn(0f, 0.85f)))) {
                    Text("Delete", color = t.page, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
                    Row(Modifier.fillMaxWidth().height(60.dp)
                        .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                        .dragLift(dragging)
                        .background(t.panel)
                        .pointerInput(f.absolutePath) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragging = true },
                                onDragEnd = {
                                    dragging = false
                                    scope.launch {
                                        if (offsetX.value < -140f) deleting = true
                                        else offsetX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 500f))
                                    }
                                },
                                onDragCancel = {
                                    dragging = false
                                    scope.launch { offsetX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 500f)) }
                                }) { change, dragAmount ->
                                change.consume()
                                scope.launch { offsetX.snapTo((offsetX.value + dragAmount).coerceIn(-190f, 0f)) }
                            }
                        }
                        .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val picked = f.absolutePath in selectedDocs
                        Box(Modifier.size(48.dp).semantics { contentDescription = "Select document" }
                            .clickable { selectedDocs = if (picked) selectedDocs - f.absolutePath else selectedDocs + f.absolutePath }, Alignment.Center) {
                            Box(Modifier.size(24.dp).clip(CircleShape)
                                .background(if (picked) t.accentFill else t.surface)
                                .border(1.5.dp, if (picked) t.accentFill else t.hairline, CircleShape),
                                Alignment.Center) {
                                if (picked) Icon(Icons.Outlined.Check, "Selected", tint = t.onAccentFill, modifier = Modifier.size(16.dp))
                            }
                        }
                        Icon(if (f.extension.equals("pdf", true)) Icons.Outlined.PictureAsPdf else Icons.Outlined.Image,
                            null, tint = t.accent, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f).clickable { selectedDoc = f }) {
                            Text(displayName, color = t.ink, fontSize = 14.sp, maxLines = 1)
                            Text("${f.length() / 1024} KB · " + java.text.SimpleDateFormat("dd MMM", java.util.Locale.US).format(java.util.Date(f.lastModified())),
                                color = t.inkSoft, fontSize = 12.sp)
                        }
                        TextButton(onClick = { deleting = true }) {
                            Text("Delete", color = t.danger, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            val tabEnter = remember { Animatable(1f) }
            LaunchedEffect(tab) {
                if (reducedMotion) tabEnter.snapTo(1f) else {
                    tabEnter.snapTo(0f)
                    tabEnter.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                }
            }
            val contentScroll = rememberScrollState()
            var barOverride by remember { mutableStateOf<Boolean?>(null) }
            val barVisible = barOverride ?: (contentScroll.value < 160)
            val barScope = rememberCoroutineScope()
            Box(Modifier.weight(1f).fillMaxWidth()
                .graphicsLayer { translationX = (1f - tabEnter.value) * 36f }) {
                Column(Modifier.fillMaxSize().verticalScroll(contentScroll)) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(when (themeId) { EditorThemeId.CARBON_LIME -> R.drawable.logo_aubergine; EditorThemeId.CHARCOAL_AMBER -> R.drawable.logo_mocha; EditorThemeId.CABERNET -> R.drawable.logo_charcoal }), "Scanner logo", modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Scanner", color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont,
                            modifier = Modifier.weight(1f))
                        AppearanceBox()
                    }
                    Spacer(Modifier.height(12.dp))
                    var searchFocused by remember { mutableStateOf(false) }
                    val searchScale by animateFloatAsState(if (searchFocused && !reducedMotion) 1.015f else 1f,
                        if (reducedMotion) tween(0) else spring(dampingRatio = 0.7f, stiffness = 500f), label = "searchExpand")
                    // Custom field, not M3 OutlinedTextField: M3 animates
                    // container colour internally and lagged the theme
                    // lerp, producing the mixed frame the critic caught.
                    Row(Modifier.fillMaxWidth().height(56.dp)
                        .graphicsLayer { scaleX = searchScale; scaleY = searchScale }
                        .clip(RoundedCornerShape(14.dp)).background(t.panel)
                        .border(1.dp, if (searchFocused) t.accent.copy(alpha = 0.65f) else t.hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Search, "Search", tint = if (searchFocused) t.accent else t.inkSoft, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text("Search tools", color = t.inkSoft, fontSize = 16.sp)
                            androidx.compose.foundation.text.BasicTextField(query, { query = it },
                                singleLine = true,
                                textStyle = TextStyle(color = t.ink, fontSize = 16.sp),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(t.accent),
                                modifier = Modifier.fillMaxWidth()
                                    .onFocusChanged { searchFocused = it.isFocused }
                                    .semantics { contentDescription = "Search tools" })
                        }
                        if (query.isNotEmpty()) Box(Modifier.size(48.dp)
                            .semantics { contentDescription = "Clear search" }
                            .clickable { query = "" }, Alignment.Center) {
                            Icon(Icons.Outlined.Close, "Clear search", tint = t.inkSoft, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (status.isNotBlank() && status != "Scan a page, or bring one in from your files.") {
                        Spacer(Modifier.height(8.dp))
                        // Toast-stack similar: status pill slides/fades per message;
                        // success gets a drawn checkmark, work-in-progress pulses.
                        AnimatedContent(status, transitionSpec = {
                            if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else (slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220))) togetherWith
                                (slideOutVertically(tween(140)) { -it / 2 } + fadeOut(tween(140)))
                        }, label = "statusToast") { msg ->
                            val success = listOf("saved", "imported", "captured", "applied", "rotated", "deleted", "extracted", "merged", "split into")
                                .any { msg.contains(it, true) }
                            val working = msg.endsWith("...") || msg.contains("Reading") || msg.contains("Scanning code")
                            val pulse = if (working && !reducedMotion) {
                                val tr = rememberInfiniteTransition(label = "statusPulse")
                                val v by tr.animateFloat(0.45f, 1f,
                                    infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "statusPulseAlpha")
                                v
                            } else 1f
                            Row(Modifier.clip(RoundedCornerShape(999.dp))
                                .background(t.panel)
                                .border(1.dp, t.hairline, RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .graphicsLayer { alpha = pulse },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                if (success) CheckmarkDraw(t.accent, "Done", 16.dp)
                                Text(msg, color = t.inkSoft, fontSize = 12.sp)
                            }
                        }
                    }
                    @Composable fun FilesBody(sortMode: String, gridMode: Boolean) {
                        val all = remember(docsTick) {
                            Core.dir(ctx).listFiles()?.filter { it.isFile } ?: emptyList()
                        }
                        val docs = all.filter { query.isBlank() || it.name.contains(query, true) }
                            .let { list -> when (sortMode) {
                                "Name" -> list.sortedBy { it.name.lowercase() }
                                "Size" -> list.sortedByDescending { it.length() }
                                else -> list.sortedByDescending { it.lastModified() } } }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf("All documents" to all.size,
                                "PDFs" to all.count { it.extension.equals("pdf", true) },
                                "Images" to all.count { it.extension.lowercase() in listOf("jpg", "jpeg", "png") })
                                .forEach { (label, count) ->
                                    Column(Modifier.weight(1f).height(88.dp).clip(RoundedCornerShape(16.dp))
                                        .background(t.surface)
                                        .border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                        .padding(10.dp)) {
                                        Icon(Icons.Outlined.Folder, label, tint = t.accent, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.height(6.dp))
                                        Text(label, color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text("$count file(s)", color = t.inkSoft, fontSize = 12.sp)
                                    }
                                }
                        }
                        Spacer(Modifier.height(16.dp))
                        if (docs.isEmpty()) {
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                                .background(t.surface)
                                .border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                .padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(44.dp).clip(CircleShape).background(t.panel), Alignment.Center) {
                                    Icon(Icons.Outlined.Description, null, tint = t.accent, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Your documents will appear here", color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text("Scan a new document or import an existing file to get started.",
                                    color = t.inkSoft, fontSize = 14.sp, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { tool = "Scan"; screen = "camera" },
                                    Modifier.height(48.dp), shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                                    Text("Scan document", fontWeight = FontWeight.SemiBold)
                                }
                                TextButton(onClick = { pickPdf.launch("application/pdf") }) {
                                    Text("Import a file", color = t.accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else {
                          if (selectedDocs.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(t.panel)
                                .border(1.dp, t.hairline, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("${selectedDocs.size} selected", color = t.ink, fontSize = 14.sp, maxLines = 1, softWrap = false,
                                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    val files = selectedDocs.map { File(it) }.filter { it.exists() }
                                    runCatching {
                                        val uris = ArrayList(files.map { FileProvider.getUriForFile(ctx, ctx.packageName + ".files", it) })
                                        val i = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                            type = "*/*"; putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        ctx.startActivity(Intent.createChooser(i, "Share documents"))
                                    }.onFailure { status = "Sharing did not work. Try again." }
                                }) { Text("Share", color = t.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, softWrap = false) }
                                var confirmBulkDelete by remember { mutableStateOf(false) }
                                TextButton(onClick = { confirmBulkDelete = true }) {
                                    Text("Delete", color = t.danger, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, softWrap = false) }
                                if (confirmBulkDelete) {
                                    androidx.compose.material3.AlertDialog(
                                        onDismissRequest = { confirmBulkDelete = false },
                                        containerColor = t.surface,
                                        titleContentColor = t.ink, textContentColor = t.inkSoft,
                                        title = { Text("Delete ${selectedDocs.size} documents?") },
                                        text = { Text("Only the selected documents are deleted. This cannot be undone.") },
                                        confirmButton = {
                                            TextButton(onClick = {
                                                val n = selectedDocs.size
                                                selectedDocs.forEach { File(it).delete() }
                                                selectedDocs = emptySet(); docsTick++
                                                confirmBulkDelete = false
                                                status = "Deleted $n document(s)"
                                            }) { Text("Delete", color = t.danger, fontWeight = FontWeight.Bold) }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { confirmBulkDelete = false }) {
                                                Text("Cancel", color = t.accent) }
                                        })
                                }
                                TextButton(onClick = { selectedDocs = emptySet() }) {
                                    Text("Clear", color = t.accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                          }
                          // Duplicate titles get a (2) suffix, display only.
                          val docTitles = Engines.displayTitles(docs.map { it.name })
                          if (gridMode) {
                            docs.indices.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    row.forEach { di -> val f = docs[di]
                                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                            .background(t.surface)
                                            .border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                            .clickable { selectedDoc = f }.padding(14.dp)) {
                                            Icon(if (f.extension.equals("pdf", true)) Icons.Outlined.PictureAsPdf else Icons.Outlined.Image,
                                                f.name, tint = t.accent, modifier = Modifier.size(30.dp))
                                            Spacer(Modifier.height(8.dp))
                                            Text(docTitles[di], color = t.ink, fontSize = 13.sp, maxLines = 2)
                                            Text("${f.length() / 1024} KB", color = t.inkSoft, fontSize = 12.sp)
                                        }
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                          } else docs.forEachIndexed { i, f -> DocRow(f, i, docTitles[i]) }
                        }
                    }
                    when (tab) {
                        "Home" -> {
                            Spacer(Modifier.height(16.dp))
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Quick("Smart Scan", 0) { tool = "Scan"; screen = "camera" }
                                Quick("PDF Tools", 1) { tab = "Tools" }
                                Quick("Import Images", 2) { tool = "Import"; pickImage.launch("image/*") }
                                Quick("Import Files", 3) { pickPdf.launch("application/pdf") }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Quick("ID Cards", 4) { openTool("ID Cards") }
                                Quick("Extract Text", 5) { openTool("Extract Text") }
                                Quick("ID Photo", 6) { openTool("ID Photo") }
                                Quick("All Tools", 7) { tab = "Tools" }
                            }
                            Spacer(Modifier.height(24.dp))
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                                .background(t.surface).border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                .padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Recents", color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont,
                                    modifier = Modifier.weight(1f))
                                TextButton(onClick = { tab = "Files" }) { Text("View All >", color = t.inkSoft, fontSize = 14.sp) }
                            }
                            val docs = remember(docsTick) {
                                Core.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() }?.take(5) ?: emptyList()
                            }
                            if (docs.isEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Box(Modifier.fillMaxWidth(), Alignment.Center) {
                                    Box(Modifier.size(40.dp).clip(CircleShape).background(t.panel)
                                        .border(1.dp, t.hairline, CircleShape), Alignment.Center) {
                                        Icon(Icons.Outlined.Description, null, tint = t.inkSoft, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Nothing scanned yet. Your first scan will live here.", color = t.inkSoft, fontSize = 15.sp,
                                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                                Spacer(Modifier.height(12.dp))
                                Row(Modifier.fillMaxWidth(), Arrangement.Center) {
                                    Box(contentAlignment = Alignment.Center) {
                                    val scanDocInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    val scanDocPressed by scanDocInteraction.collectIsPressedAsState()
                                    OutlinedButton(onClick = { tool = "Import"; pickImage.launch("image/*") },
                                        interactionSource = scanDocInteraction,
                                        shape = RoundedCornerShape(20.dp), modifier = Modifier.height(48.dp).pressScale(scanDocInteraction)
                                            .border(2.dp, t.ink, RoundedCornerShape(20.dp)),
                                        border = androidx.compose.foundation.BorderStroke(1.5.dp, t.ink),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = t.surface,
                                            contentColor = t.accent)) {
                                        Text("Import a document", color = t.ink, fontWeight = FontWeight.Bold)
                                    }
                                    }
                                }
                            } else { val recentTitles = Engines.displayTitles(docs.map { it.name })
                                docs.forEachIndexed { i, f -> DocRow(f, i, recentTitles[i]) } }
                            }
                        }
                        "Tools" -> {
                            Spacer(Modifier.height(16.dp))
                            Text("Tools", color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                            Spacer(Modifier.height(8.dp))
                            val sections = listOf(
                                "Scan" to listOf("Scan", "Batch Scan", "ID Cards", "ID Photo", "QR Code"),
                                "Extract" to listOf("Extract Text", "Formula", "Translate"),
                                "PDF" to listOf("Import PDF", "Merge PDF", "Split PDF", "Lock PDF"),
                                "Convert" to listOf("Excel", "PPT", "Long Image"),
                                "Create" to listOf("Sign", "Watermark", "Stamp", "Slides", "Whiteboard", "Book"),
                                "Utilities" to listOf("Print / Share", "Erase", "Restore", "Widgets"))
                            var toolIndex = 0
                            if (query.isNotBlank() && sections.none { (_, names) -> names.any { it.contains(query, true) } }) {
                                Spacer(Modifier.height(24.dp))
                                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Outlined.SearchOff, null, tint = t.inkSoft, modifier = Modifier.size(36.dp))
                                    Spacer(Modifier.height(10.dp))
                                    Text("No tools match \"$query\"", color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(4.dp))
                                    Text("Try Scan, PDF or Excel.", color = t.inkSoft, fontSize = 14.sp)
                                    Spacer(Modifier.height(10.dp))
                                    TextButton(onClick = { query = "" }) { Text("Clear search", color = t.accent, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                            sections.forEach { (section, names) ->
                                val shown = names.filter { query.isBlank() || it.contains(query, true) }
                                if (shown.isNotEmpty()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text(section, color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                                    Spacer(Modifier.height(8.dp))
                                    shown.chunked(4).forEach { row ->
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                            row.forEach { name -> Quick(name, toolIndex++) { openTool(name) } }
                                            repeat(4 - row.size) { Spacer(Modifier.width(84.dp)) }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            // Keep primary actions reachable for walk + users.
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val camInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                Button(onClick = { tool = "Scan"; screen = "camera" },
                                    Modifier.weight(1f).height(56.dp).pressScale(camInteraction), interactionSource = camInteraction,
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                                    Text("Camera Scan", fontWeight = FontWeight.Bold)
                                }
                                val impInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                OutlinedButton(onClick = { tool = "Import"; pickImage.launch("image/*") },
                                    Modifier.weight(1f).height(56.dp).pressScale(impInteraction),
                                    interactionSource = impInteraction, shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = t.accent)) {
                                    Text("Import Image")
                                }
                            }
                        }
                        "Files" -> {
                            Spacer(Modifier.height(16.dp))
                            var sortMode by remember { mutableStateOf("Date") }
                            var gridMode by remember { mutableStateOf(false) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Files", color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont,
                                    modifier = Modifier.weight(1f))
                                TextButton(onClick = { sortMode = when (sortMode) { "Date" -> "Name"; "Name" -> "Size"; else -> "Date" } }) {
                                    Text("Sort: $sortMode ↓", color = t.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(t.panel).border(1.dp, t.hairline, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 6.dp))
                                }
                                Box(Modifier.size(48.dp).semantics { contentDescription = if (gridMode) "List view" else "Grid view" }
                                    .clickable { gridMode = !gridMode }, Alignment.Center) {
                                    Icon(if (gridMode) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                                        if (gridMode) "List view" else "Grid view", tint = if (gridMode) t.accent else t.inkSoft, modifier = Modifier.size(24.dp))
                                }
                            }
                            FilesBody(sortMode, gridMode)
                        }
                        else -> {
                            // Refresh live permission state on entering Settings
                            // (e.g. returning from Android App Settings).
                            LaunchedEffect(Unit) {
                                camGranted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                notifGranted = Build.VERSION.SDK_INT < 33 ||
                                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                            }
                            Spacer(Modifier.height(16.dp))
                            Text("Settings", color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                            Spacer(Modifier.height(8.dp))
                            Text("Appearance", color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                            Text("Pick a palette. The whole app changes right away.", color = t.inkSoft, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                                val cards = EditorThemeId.values().map { Triple(it, tokensFor(it).baseTop, tokensFor(it).accentFill) }
                                cards.forEach { (id, base, accent) ->
                                    val selected = id == themeId
                                    Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                                        .background(t.surface)
                                        .border(if (selected) 2.dp else 1.dp,
                                            if (selected) t.accent else t.hairline.copy(alpha = 0.6f),
                                            RoundedCornerShape(20.dp))
                                        .semantics { contentDescription = id.label }
                                        .clickable { themeId = id
                                            prefs.edit().putString("theme", id.name).apply() }
                                        .padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(Modifier.fillMaxWidth().height(72.dp)
                                            .clip(RoundedCornerShape(14.dp)).background(base)) {
                                            Box(Modifier.align(Alignment.TopStart).padding(10.dp)
                                                .size(18.dp).clip(CircleShape).background(accent))
                                            Column(Modifier.align(Alignment.BottomStart).padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(Modifier.width(44.dp).height(6.dp).clip(RoundedCornerShape(999.dp))
                                                    .background(tokensFor(id).ink))
                                                Box(Modifier.width(30.dp).height(6.dp).clip(RoundedCornerShape(999.dp))
                                                    .background(accent))
                                            }
                                            if (selected) Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                                                CheckmarkDraw(accent, "Selected", 18.dp)
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            listOf(base, accent,
                                                tokensFor(id).ink)
                                                .forEach { dot ->
                                                    Box(Modifier.size(14.dp).clip(CircleShape).background(dot)
                                                        .border(1.dp, t.hairline, CircleShape))
                                                }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(when (id) { EditorThemeId.CARBON_LIME -> "Deep Aubergine"; EditorThemeId.CHARCOAL_AMBER -> "Mocha"; EditorThemeId.CABERNET -> "Charcoal" }, color = t.ink,
                                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }
                                }
                            }
                            @Composable fun SettingToggle(title: String, sub: String, on: Boolean, set: (Boolean) -> Unit) {
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(title, color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        Text(sub, color = t.inkSoft, fontSize = 14.sp)
                                    }
                                    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    val pressed by interaction.collectIsPressedAsState()
                                    val squash by animateFloatAsState(if (pressed && !reducedMotion) 0.9f else 1f,
                                        if (reducedMotion) tween(0) else spring(dampingRatio = 0.5f, stiffness = 600f), label = "toggleSquash")
                                    val knobX by animateFloatAsState(if (on) 22f else 2f,
                                        if (reducedMotion) tween(0) else tween(140, easing = FastOutSlowInEasing), label = "toggleKnob")
                                    val track = if (on) t.accentFill else t.panel
                                    Box(Modifier.width(52.dp).height(48.dp)
                                        .semantics { contentDescription = title }
                                        .clickable(interactionSource = interaction, indication = null) { set(!on) },
                                        Alignment.Center) {
                                        Box(Modifier.width(48.dp).height(28.dp)
                                            .graphicsLayer { scaleX = 2f - squash; scaleY = squash }
                                            .clip(RoundedCornerShape(999.dp)).background(track)) {
                                            Box(Modifier.offset(x = knobX.dp).align(Alignment.CenterStart)
                                                .size(24.dp).clip(CircleShape)
                                                .background(if (on) t.onAccentFill else t.inkSoft))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                            Text("Motion", color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                            SettingToggle("Animations", "Micro-animations and transitions.", animOn) {
                                animOn = it; prefs.edit().putBoolean("animOn", it).apply() }
                            Text("Effects", color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                            SettingToggle("Edge glow", "The soft light around the screen edge.", glowOn) {
                                glowOn = it; prefs.edit().putBoolean("glowOn", it).apply() }
                            SettingToggle("Film grain", "Crunchy texture over the background.", grainOn) {
                                grainOn = it; prefs.edit().putBoolean("grainOn", it).apply() }
                            Text("Export", color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                            SettingToggle("Export alerts", "Notify when an export finishes.", notifOn) {
                                notifOn = it; prefs.edit().putBoolean("notifOn", it).apply() }
                            Spacer(Modifier.height(16.dp))
                            Text("Permissions", color = t.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                            Text("Turning one off opens Android system settings — apps can't switch their own permissions off.",
                                color = t.inkSoft, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            @Composable fun PermSetting(icon: ImageVector, title: String, reason: String,
                                                        granted: Boolean, onAllow: () -> Unit) {
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                                    .background(t.surface)
                                    .border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                    .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(48.dp).clip(CircleShape).background(t.panel), Alignment.Center) {
                                        Icon(icon, title, tint = t.accent, modifier = Modifier.size(24.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(title, color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        Text(if (granted) "Allowed. $reason" else "Not allowed. $reason",
                                            color = t.inkSoft, fontSize = 14.sp)
                                    }
                                    if (granted) {
                                        OutlinedButton(onClick = {
                                            val i = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", ctx.packageName, null))
                                            runCatching { ctx.startActivity(i) }
                                        }, Modifier.height(48.dp), shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = t.accent)) {
                                            Text("Turn off", fontSize = 13.sp)
                                        }
                                    } else {
                                        Button(onClick = onAllow, Modifier.height(48.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                                            Text("Allow", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                            PermSetting(Icons.Outlined.PhotoCamera, "Camera",
                                "For Smart Scan capture.", camGranted) { askPerms(Manifest.permission.CAMERA) }
                            PermSetting(Icons.Outlined.Notifications, "Notifications",
                                "For export-done alerts.", notifGranted) {
                                if (Build.VERSION.SDK_INT >= 33) askPerms(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("No account needed. Your files stay on this phone.", color = t.inkSoft, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(120.dp))
                }
            }
            // Document view: preview + pages/metadata + actions
            selectedDoc?.let { f ->
                val preview = remember(f.absolutePath) {
                    if (f.extension.lowercase() in listOf("jpg", "jpeg", "png"))
                        runCatching { Core.scaleDown(android.graphics.BitmapFactory.decodeFile(f.absolutePath), 900) }.getOrNull()
                    else null
                }
                val pageCount = remember(f.absolutePath) {
                    if (f.extension.equals("pdf", true)) runCatching {
                        android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                            android.graphics.pdf.PdfRenderer(fd).use { it.pageCount } }
                    }.getOrNull() else null
                }
                var pdfPage by remember(f.absolutePath) { mutableIntStateOf(0) }
                val pdfPreview = remember(f.absolutePath, pdfPage) {
                    if (f.extension.equals("pdf", true)) runCatching {
                        android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                            android.graphics.pdf.PdfRenderer(fd).use { r ->
                                val p = r.openPage(pdfPage.coerceIn(0, r.pageCount - 1))
                                val bmpOut = Bitmap.createBitmap(720, (720f * p.height / p.width).toInt().coerceIn(200, 1200), Bitmap.Config.ARGB_8888)
                                bmpOut.eraseColor(android.graphics.Color.WHITE)
                                p.render(bmpOut, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                p.close(); bmpOut } }
                    }.getOrNull() else null
                }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(t.surface)
                    .border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(f.name, color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, modifier = Modifier.weight(1f))
                        Box(Modifier.size(48.dp).clickable { selectedDoc = null }, Alignment.Center) {
                            Icon(Icons.Outlined.Close, "Close", tint = t.inkSoft, modifier = Modifier.size(22.dp))
                        }
                    }
                    if (pdfPreview != null) {
                        Image(pdfPreview.asImageBitmap(), f.name,
                            Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit)
                        if ((pageCount ?: 1) > 1) Row(Modifier.fillMaxWidth(),
                            Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            TextButton(onClick = { pdfPage = (pdfPage - 1).coerceAtLeast(0) },
                                enabled = pdfPage > 0) { Text("Previous page", color = t.accent) }
                            Text("Page ${pdfPage + 1} of $pageCount", color = t.inkSoft, fontSize = 13.sp)
                            TextButton(onClick = { pdfPage = (pdfPage + 1).coerceAtMost((pageCount ?: 1) - 1) },
                                enabled = pdfPage < (pageCount ?: 1) - 1) { Text("Next page", color = t.accent) }
                        } else Text("Page 1 of 1", color = t.inkSoft, fontSize = 13.sp)
                    }
                    else if (preview != null) Image(preview.asImageBitmap(), f.name,
                        Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit)
                    else Box(Modifier.fillMaxWidth().height(120.dp), Alignment.Center) {
                        Icon(Icons.Outlined.PictureAsPdf, f.name, tint = t.accent, modifier = Modifier.size(48.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(listOfNotNull("${f.length() / 1024} KB",
                        pageCount?.let { "$it page(s)" },
                        java.text.SimpleDateFormat("dd MMM yyyy HH:mm", java.util.Locale.US)
                            .format(java.util.Date(f.lastModified()))).joinToString("  ·  "),
                        color = t.inkSoft, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (preview != null) Button(onClick = {
                            bmp = preview; selectedDoc = null; screen = "editor"
                        }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                            Text("Open in editor", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(onClick = {
                            runCatching { shareFile(ctx, f) }.onFailure { status = "Sharing did not work. Try again." }
                        }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = t.accent)) {
                            Text("Share")
                        }
                        OutlinedButton(onClick = { f.delete(); docsTick++; selectedDoc = null; status = "Deleted" },
                            Modifier.height(52.dp), shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = t.danger)) {
                            Text("Delete")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            // Camera FAB bottom-right above nav (CamScanner 1:1), no outline
            if (tab == "Files" || tab == "Home") {
                Box(Modifier.fillMaxWidth().padding(end = 16.dp, bottom = 12.dp),
                    Alignment.CenterEnd) {
                    val fabInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val fabPressed by fabInteraction.collectIsPressedAsState()
                    val fabSquash by animateFloatAsState(if (fabPressed && !reducedMotion) 0.88f else 1f,
                        if (reducedMotion) tween(0) else spring(dampingRatio = 0.45f, stiffness = 600f), label = "fabSquash")
                    Row(Modifier.height(56.dp)
                        .graphicsLayer { scaleX = 2f - fabSquash; scaleY = fabSquash }
                        .clip(RoundedCornerShape(999.dp)).background(t.accentFill)
                        .semantics { contentDescription = "Camera Scan" }
                        .clickable(interactionSource = fabInteraction, indication = null) {
                            tool = "Scan"; screen = "camera" }
                        .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.PhotoCamera, "Camera Scan", tint = t.onAccentFill,
                            modifier = Modifier.size(26.dp))
                        Text("Scan", color = t.onAccentFill, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            // Collapsible bottom bar (Sir 04:40): hides on scroll down,
            // returns on scroll up; collapsed = slim handle, tap to expand.
            // No outline/ring around the centre camera button.
            AnimatedVisibility(!barVisible,
                enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(200)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it },
                exit = fadeOut(tween(if (reducedMotion) 0 else 140))) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 6.dp), Alignment.Center) {
                    Box(Modifier.width(56.dp).height(24.dp).clip(RoundedCornerShape(999.dp))
                        .background(t.surface).border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                        .semantics { contentDescription = "Show bottom bar" }
                        .clickable { barOverride = true; barScope.launch { contentScroll.animateScrollTo(0) } }, Alignment.Center) {
                        Box(Modifier.width(28.dp).height(4.dp).clip(RoundedCornerShape(999.dp)).background(t.inkSoft))
                    }
                }
            }
            AnimatedVisibility(barVisible,
                enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(200)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it },
                exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(160)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it }) {
            // Bottom nav: Home / Files / Tools / Me. navigationBarsPadding
            // keeps it cleanly above the system gesture/button bar (Sir device
            // shot 04:37: black system bar overlapped app nav).
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(t.surface.copy(alpha = 0.92f)).border(1.dp, t.hairline.copy(alpha = 0.35f), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .navigationBarsPadding().padding(vertical = 6.dp), Arrangement.SpaceAround, Alignment.CenterVertically) {
                listOf("Home", "Files", "Tools", "Me").forEach { name ->

                    val selected = tab == name
                    val navScale by animateFloatAsState(if (selected && !reducedMotion) 1.14f else 1f,
                        if (reducedMotion) tween(0) else spring(dampingRatio = 0.6f, stiffness = 550f), label = "navScale")
                    val navColor = if (selected) t.accent else t.inkSoft
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(72.dp).clip(RoundedCornerShape(20.dp))
                            .clickable { tab = name }.padding(vertical = 6.dp)) {
                        Icon(when (name) { "Home" -> Icons.Outlined.Home; "Files" -> Icons.Outlined.Folder;
                            "Tools" -> Icons.Outlined.Apps; else -> Icons.Outlined.Person }, name,
                            tint = navColor,
                            modifier = Modifier.size(24.dp).graphicsLayer { scaleX = navScale; scaleY = navScale })
                        Text(name, color = navColor, fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                        AnimatedVisibility(selected,
                            enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.4f),
                            exit = fadeOut(tween(if (reducedMotion) 0 else 120))) {
                            Box(Modifier.padding(top = 3.dp).size(5.dp).clip(CircleShape).background(t.accentFill))
                        }
                    }
                }
            }
            }
        }
        }
        }
    }
}
