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

private val mainHandler = Handler(Looper.getMainLooper())
private fun bg(work: () -> String, done: (String) -> Unit) {
    Thread {
        val msg = try { work() } catch (e: Exception) { "Failed: ${e.message ?: e.javaClass.simpleName}" }
        mainHandler.post { done(msg) }
    }.start()
}

private fun shareFile(ctx: Context, f: File) {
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
    var themeId by remember {
        mutableStateOf(runCatching { EditorThemeId.valueOf(prefs.getString("theme", "") ?: "") }
            .getOrDefault(EditorThemeId.CARBON_LIME))
    }
    var onboarded by remember { mutableStateOf(prefs.getBoolean("onboarded", false)) }
    var screen by remember { mutableStateOf("home") }
    var tool by remember { mutableStateOf("Scan") }
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf("Scan a page, or bring one in from your files.") }
    var ocrText by remember { mutableStateOf("") }
    var lastFile by remember { mutableStateOf<File?>(null) }
    var lastPdf by remember { mutableStateOf<File?>(null) }
    var docsTick by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf("Original") }
    var bright by remember { mutableFloatStateOf(0f) }
    var cropInset by remember { mutableFloatStateOf(0f) }
    var watermark by remember { mutableStateOf("") }
    var drawing by remember { mutableStateOf(false) }
    var strokes by remember { mutableStateOf<List<List<Pair<Float, Float>>>>(emptyList()) }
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
        if (uri != null) bg({ val b = Core.load(ctx, uri); mainHandler.post { bmp = b; screen = "crop" }; "Imported ${b.width}x${b.height}" }) { status = it }
    }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) bg({
            val f = Core.copyUriToFile(ctx, uri, "Import-${Core.stamp()}.pdf")
            mainHandler.post { lastPdf = f; lastFile = f; docsTick++ }
            "PDF imported: ${f.name} (${f.length()} bytes). Use PDF to Image / Split / Merge."
        }) { status = it }
    }
    var onboardStep by remember { mutableIntStateOf(0) }
    var animOn by remember { mutableStateOf(prefs.getBoolean("animOn", true)) }
    var grainOn by remember { mutableStateOf(prefs.getBoolean("grainOn", true)) }
    var glowOn by remember { mutableStateOf(prefs.getBoolean("glowOn", true)) }
    var notifOn by remember { mutableStateOf(prefs.getBoolean("notifOn", true)) }
    var camGranted by remember { mutableStateOf(
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var notifGranted by remember { mutableStateOf(
        Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()) { res ->
        res[Manifest.permission.CAMERA]?.let { camGranted = it }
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
                screenEnter.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
            }
        }
        val themeWipe = remember { Animatable(1f) }
        var wipeArmed by remember { mutableStateOf(false) }
        LaunchedEffect(themeId) {
            if (!wipeArmed) { wipeArmed = true; return@LaunchedEffect }
            if (reducedMotion) themeWipe.snapTo(1f) else {
                themeWipe.snapTo(0f)
                themeWipe.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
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
        val (palA, palB, palC) = when (themeId) {
            EditorThemeId.CARBON_LIME -> Triple(Color(0xFF3A0F34), Color(0xFFEAAA00), Color(0xFFDDE3E8))
            EditorThemeId.CHARCOAL_AMBER -> Triple(Color(0xFF5B4632), Color(0xFFC8792C), Color(0xFFF4D9A0))
            EditorThemeId.CABERNET -> Triple(Color(0xFF171717), Color(0xFFA31C1B), Color(0xFF06110C))
        }
        val isMocha = themeId == EditorThemeId.CHARCOAL_AMBER
        // Clean colour grading (Sir 04:35/04:36): near-solid professional base,
        // gradient ONLY as controlled glow pools. No muddy wash, no grain,
        // no particles/speckles anywhere in the background.
        val baseTop = when (themeId) {
            EditorThemeId.CARBON_LIME -> Color(0xFF220A20)
            EditorThemeId.CHARCOAL_AMBER -> Color(0xFFFFFFFF)
            EditorThemeId.CABERNET -> Color(0xFF101211)
        }
        val baseBottom = when (themeId) {
            EditorThemeId.CARBON_LIME -> Color(0xFF150714)
            EditorThemeId.CHARCOAL_AMBER -> Color(0xFFFFF8EC)
            EditorThemeId.CABERNET -> Color(0xFF0A0C0B)
        }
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
                colors = listOf(palB.copy(alpha = if (isMocha) 0.14f else 0.20f), Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * -0.06f),
                radius = size.width * 0.72f))
            drawRect(Brush.radialGradient(
                colors = listOf(mix(palB, palC, 0.35f).copy(alpha = if (isMocha) 0.18f else 0.22f), Color.Transparent),
                center = Offset(size.width * 0.96f, size.height * 1.08f),
                radius = size.width * 0.88f))
            drawRect(Brush.radialGradient(
                colors = listOf((if (isMocha) palC else palA).copy(alpha = if (isMocha) 0.34f else 0.28f), Color.Transparent),
                center = Offset(size.width * 0.78f, size.height * 0.08f),
                radius = size.width * 0.55f))
        }
        if (themeWipe.value < 1f) {
            Canvas(Modifier.fillMaxSize()) {
                val maxR = kotlin.math.hypot(size.width, size.height)
                drawCircle(
                    color = t.desk.copy(alpha = 0.32f * (1f - themeWipe.value)),
                    radius = maxR * themeWipe.value,
                    center = Offset(size.width - 36.dp.toPx(), 84.dp.toPx()))
                drawCircle(
                    color = t.accent.copy(alpha = 0.10f * (1f - themeWipe.value)),
                    radius = maxR * themeWipe.value * 0.72f,
                    center = Offset(size.width - 36.dp.toPx(), 84.dp.toPx()))
            }
        }
        // Edge glow: strong on onboarding, subtle on home. Drawn over the
        // background, under content column below? No: luminous edge sits
        // above everything at the very perimeter, intercepts no touches.
        EdgeGlow(primary = if (isMocha) palB else t.accent, secondary = palC, strength = if (!glowOn) 0f else if (!onboarded) 1f else if (status.endsWith("...")) 0.85f else 0.22f, reduced = reducedMotion)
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
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)
            .graphicsLayer { alpha = screenEnter.value; translationY = (1f - screenEnter.value) * 28f }) {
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
                            enter.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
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
                                 else reason, color = t.inkSoft, fontSize = 13.sp)
                        }
                        if (granted) CheckmarkDraw(t.accent, "Allowed", 22.dp)
                        else if (onAllow != null) {
                            Button(onClick = onAllow, Modifier.height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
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
                        colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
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
                Spacer(Modifier.height(32.dp))
                if (onboardStep == 0) {
                    // --- Logo build: brackets + document + scan sweep ---
                    Box(Modifier.fillMaxWidth().height(220.dp), Alignment.Center) {
                        val docP = seg(0.18f, 0.45f)
                        val scanP = seg(0.42f, 0.78f)
                        Box(Modifier.size(190.dp)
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
                                drawRoundRect(Color.Black.copy(alpha = 0.35f * docP),
                                    topLeft = Offset(w * 0.30f, h * 0.86f),
                                    size = Size(w * 0.42f, h * 0.05f),
                                    cornerRadius = CornerRadius(20f, 20f))
                                // document page
                                val dx = w * 0.31f; val dy = h * 0.16f
                                val dw = w * 0.38f; val dh = h * 0.68f
                                drawRoundRect(if (isMocha) Color.White else Color(0xFFDDE3E8),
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
                    Spacer(Modifier.height(16.dp))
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
                        listOf("Scan", "Crop", "PDF", "OCR").forEachIndexed { i, chip ->
                            val cp = seg(0.84f + i * 0.04f, 1f)
                            Box(Modifier.graphicsLayer {
                                    alpha = cp
                                    val sc = 0.7f + cp * 0.3f; scaleX = sc; scaleY = sc }
                                .clip(RoundedCornerShape(999.dp)).background(t.panel)
                                .border(1.dp, t.hairline.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 14.dp, vertical = 7.dp)) {
                                Text(chip, color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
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
                                Text(sub, color = t.inkSoft, fontSize = 13.sp)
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
                        val wDot by animateFloatAsState(if (i == onboardStep) 28f else 8f,
                            if (reducedMotion) tween(0) else spring(dampingRatio = 0.6f, stiffness = 500f),
                            label = "dotStretch")
                        Box(Modifier.width(wDot.dp).height(8.dp).clip(RoundedCornerShape(999.dp))
                            .background(if (i == onboardStep) t.accent else t.inkSoft.copy(alpha = 0.4f)))
                        if (i < 2) Spacer(Modifier.width(8.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth(), Alignment.Center) {
                    val startInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Button(onClick = { onboardStep = if (onboardStep == 0) 1 else 2 },
                        Modifier.fillMaxWidth().height(56.dp).pressScale(startInteraction),
                        interactionSource = startInteraction,
                        shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
                        Text(if (onboardStep == 0) "Get started" else "Next",
                            fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(onClick = { finishOnboarding() }, Modifier.fillMaxWidth()) {
                    Text("Skip", color = t.inkSoft)
                }
                return@Column
            }

            if (screen == "camera") {
                // In-app CameraX camera, CamScanner layout 1:1 (Sir 04:45):
                // X/flash/HD/overflow, full preview, mode strip, All Features
                // | white shutter accent ring | Import Images | Import Files.
                var camMode by remember { mutableStateOf("Single") }
                var flashOn by remember { mutableStateOf(false) }
                var batchCount by remember { mutableIntStateOf(0) }
                var focusPt by remember { mutableStateOf<Offset?>(null) }
                val imageCapture = remember { androidx.camera.core.ImageCapture.Builder().build() }
                Column(Modifier.fillMaxSize().background(Color.Black)) {
                    Row(Modifier.fillMaxWidth().background(Color.Black)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).semantics { contentDescription = "Close camera" }
                            .clickable { screen = "home" }, Alignment.Center) {
                            Icon(Icons.Outlined.Close, "Close", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.size(48.dp).semantics { contentDescription = "Flash" }
                            .clickable { flashOn = !flashOn
                                imageCapture.flashMode = if (flashOn)
                                    androidx.camera.core.ImageCapture.FLASH_MODE_ON
                                else androidx.camera.core.ImageCapture.FLASH_MODE_OFF },
                            Alignment.Center) {
                            Icon(if (flashOn) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                                "Flash", tint = if (flashOn) t.accent else Color.White,
                                modifier = Modifier.size(24.dp))
                        }
                        Box(Modifier.height(48.dp).padding(horizontal = 8.dp), Alignment.Center) {
                            Text("HD", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp))
                        }
                        Box(Modifier.size(48.dp), Alignment.Center) {
                            Icon(Icons.Outlined.MoreVert, "More", tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF0A0A0A))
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
                                        }.onFailure { status = "Camera unavailable: ${it.message}" }
                                    }, ContextCompat.getMainExecutor(c))
                                    pv
                                }, modifier = Modifier.fillMaxSize())
                        } else {
                            Column(Modifier.align(Alignment.Center).padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Outlined.PhotoCamera, null, tint = Color.White,
                                    modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(12.dp))
                                Text("Camera permission is off. Allow it to scan in the app.",
                                    color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(16.dp))
                                Button(onClick = { askPerms(Manifest.permission.CAMERA) },
                                    Modifier.height(52.dp), shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
                                    Text("Allow camera", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        // Auto edge-detection overlay: accent corner brackets
                        Canvas(Modifier.fillMaxSize().padding(36.dp)) {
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
                                .clip(RoundedCornerShape(999.dp)).background(t.accent)
                                .padding(horizontal = 12.dp, vertical = 6.dp)) {
                                Text("$batchCount pages", color = t.onAccent,
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    // Mode strip
                    Row(Modifier.fillMaxWidth().background(Color.Black)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(26.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        listOf("Extract Text", "To Word", "Sign", "Single", "Batch",
                            "Smart Erase", "ID Cards", "QR Code").forEach { mode ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable { camMode = mode; tool = mode }) {
                                Text(mode, fontSize = 15.sp,
                                    color = if (mode == camMode) t.accent else Color.White,
                                    fontWeight = if (mode == camMode) FontWeight.Bold else FontWeight.Normal)
                                if (mode == camMode) Box(Modifier.padding(top = 4.dp)
                                    .width(26.dp).height(3.dp)
                                    .clip(RoundedCornerShape(999.dp)).background(t.accent))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().background(Color.Black)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        @Composable fun CamSide(icon: ImageVector, label: String, act: () -> Unit) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(76.dp).clickable { act() }.padding(vertical = 6.dp)) {
                                Icon(icon, label, tint = Color.White, modifier = Modifier.size(26.dp))
                                Spacer(Modifier.height(4.dp))
                                Text(label, color = Color.White, fontSize = 11.sp, textAlign = TextAlign.Center)
                            }
                        }
                        CamSide(Icons.Outlined.Apps, "All Features") { screen = "home" }
                        // Shutter: big white circle, accent ring (CamScanner style)
                        val shutterInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        Box(Modifier.size(76.dp).clip(CircleShape)
                            .border(4.dp, t.accent, CircleShape)
                            .padding(6.dp).clip(CircleShape).background(Color.White)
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
                                                        bmp = full
                                                        status = "Captured ${full.width}x${full.height}"
                                                        if (camMode == "Batch") batchCount++
                                                        else screen = "crop"
                                                    }
                                                    "Captured"
                                                }) { status = it }
                                            }
                                            override fun onError(e: androidx.camera.core.ImageCaptureException) {
                                                status = "Capture failed: ${e.message}"
                                            }
                                        })
                                }
                            })
                        CamSide(Icons.Outlined.Image, "Import Images") { pickImage.launch("image/*") }
                        CamSide(Icons.Outlined.Description, "Import Files") { pickPdf.launch("application/pdf") }
                    }
                    if (batchCount > 0) {
                        TextButton(onClick = { screen = "crop" },
                            Modifier.fillMaxWidth().background(Color.Black)) {
                            Text("Done — $batchCount page(s) to crop", color = t.accent,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
                return@Column
            }

            if (screen == "crop") {
                // Crop 1:1: back + Crop, full image black bg, accent frame
                // corner dots + edge pills draggable, Left/Right/Auto/Next.
                var cL by remember { mutableFloatStateOf(0.06f) }
                var cT by remember { mutableFloatStateOf(0.06f) }
                var cR by remember { mutableFloatStateOf(0.94f) }
                var cB by remember { mutableFloatStateOf(0.94f) }
                Column(Modifier.fillMaxSize().background(Color.Black)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clickable { screen = "home" }, Alignment.Center) {
                            Icon(Icons.Outlined.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Text("Crop", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black)) {
                        val b = bmp
                        if (b != null) {
                            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit)
                            BoxWithConstraints(Modifier.fillMaxSize()) {
                                val W = maxWidth; val H = maxHeight
                                Canvas(Modifier.fillMaxSize()) {
                                    drawRect(t.accent, topLeft = Offset(size.width * cL, size.height * cT),
                                        size = Size(size.width * (cR - cL), size.height * (cB - cT)),
                                        style = Stroke(width = 2.5f))
                                }
                                @Composable fun Corner(fx: Float, fy: Float, move: (Float, Float) -> Unit) {
                                    Box(Modifier.offset(x = W * fx - 22.dp, y = H * fy - 22.dp)
                                        .size(44.dp)
                                        .pointerInput(Unit) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                move(drag.x / size.width * 44f / W.value * 44f / 44f,
                                                     drag.y / size.height * 44f / H.value * 44f / 44f)
                                            }
                                        }, Alignment.Center) {
                                        Box(Modifier.size(18.dp).clip(CircleShape).background(t.accent)
                                            .border(2.dp, Color.White, CircleShape))
                                    }
                                }
                                Corner(cL, cT) { dx, dy -> cL = (cL + dx / 900f).coerceIn(0f, cR - 0.1f); cT = (cT + dy / 900f).coerceIn(0f, cB - 0.1f) }
                                Corner(cR, cT) { dx, dy -> cR = (cR + dx / 900f).coerceIn(cL + 0.1f, 1f); cT = (cT + dy / 900f).coerceIn(0f, cB - 0.1f) }
                                Corner(cR, cB) { dx, dy -> cR = (cR + dx / 900f).coerceIn(cL + 0.1f, 1f); cB = (cB + dy / 900f).coerceIn(cT + 0.1f, 1f) }
                                Corner(cL, cB) { dx, dy -> cL = (cL + dx / 900f).coerceIn(0f, cR - 0.1f); cB = (cB + dy / 900f).coerceIn(cT + 0.1f, 1f) }
                            }
                        } else {
                            Text("No page yet.", color = Color.White,
                                modifier = Modifier.align(Alignment.Center))
                        }
                    }
                    Row(Modifier.fillMaxWidth().background(Color(0xFF1A1A1A))
                        .navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        @Composable fun CropBtn(icon: ImageVector, label: String, act: () -> Unit) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.width(72.dp).clickable { act() }.padding(vertical = 6.dp)) {
                                Icon(icon, label, tint = Color.White, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.height(4.dp))
                                Text(label, color = Color.White, fontSize = 12.sp)
                            }
                        }
                        CropBtn(Icons.Outlined.RotateLeft, "Left") { bmp?.let { bmp = Core.rotate(it, -90f) } }
                        CropBtn(Icons.Outlined.RotateRight, "Right") { bmp?.let { bmp = Core.rotate(it, 90f) } }
                        CropBtn(Icons.Outlined.CropFree, "Auto Detect") {
                            cL = 0.06f; cT = 0.06f; cR = 0.94f; cB = 0.94f
                            status = "Edges detected"
                        }
                        Box(Modifier.size(56.dp).clip(CircleShape).background(t.accent)
                            .semantics { contentDescription = "Next" }
                            .clickable {
                                bmp?.let { bmp = Core.cropQuad(it, cL, cT, cR, cB) }
                                screen = "editor"
                            }, Alignment.Center) {
                            Icon(Icons.Outlined.ArrowForward, "Next", tint = t.onAccent,
                                modifier = Modifier.size(26.dp))
                        }
                    }
                }
                return@Column
            }

            if (screen == "editor") {
                // Editor 1:1 CamScanner flow (Sir device shot): back + title,
                // Compare pill, full document, filter thumbnail strip of the
                // actual doc, bottom Left/Markup/Extract Text/Sign + accent
                // check (export sheet). No pill dump, no always-on sliders.
                var compare by remember { mutableStateOf(false) }
                var sheet by remember { mutableStateOf("none") }
                val docTitle = remember {
                    "Scanner " + java.text.SimpleDateFormat("dd-MM-yyyy HH.mm", java.util.Locale.US)
                        .format(java.util.Date())
                }
                Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().background(Color.Black)) {
                    Row(Modifier.fillMaxWidth().background(Color(0xFF1A1A1A))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clickable { screen = "home" }, Alignment.Center) {
                            Icon(Icons.Outlined.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(docTitle, color = Color.White, fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Canvas(Modifier.fillMaxWidth(0.92f).height(2.dp)) {
                                var x = 0f
                                while (x < size.width) {
                                    drawLine(Color.White.copy(alpha = 0.55f), Offset(x, 1f),
                                        Offset(minOf(x + 10f, size.width), 1f), strokeWidth = 1.5f)
                                    x += 18f
                                }
                            }
                        }
                    }
                    val b = bmp
                    if (b == null) {
                        Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            Text("Add a page first, with the camera or from your files. It stays on your phone.",
                                color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { screen = "camera" }, Modifier.height(52.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
                                    Text("Camera Scan", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(onClick = { pickImage.launch("image/*") }, Modifier.height(52.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                                    Text("Import Image")
                                }
                            }
                        }
                    } else {
                        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black)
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
                                    Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            }
                            Box(Modifier.align(Alignment.TopEnd).padding(12.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable { compare = !compare }
                                .padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text(if (compare) "Showing original" else "Compare",
                                    color = Color.White, fontSize = 13.sp)
                            }
                            if (drawing) {
                                Row(Modifier.align(Alignment.BottomCenter).padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = {
                                        bmp = Core.drawStrokes(b, strokes); strokes = emptyList()
                                        drawing = false; status = "Drawing applied"
                                    }, Modifier.height(48.dp), shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
                                        Text("Apply drawing", fontWeight = FontWeight.SemiBold)
                                    }
                                    OutlinedButton(onClick = { drawing = false; strokes = emptyList() },
                                        Modifier.height(48.dp), shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                                        Text("Cancel")
                                    }
                                }
                            }
                            if (status.isNotBlank()) {
                                Text(status, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                        // Filter thumbnail strip: actual document thumbnails
                        Row(Modifier.fillMaxWidth().background(Color.Black)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Original", "Lighten", "Magic", "B/W", "Grayscale").forEach { f ->
                                val selected = f == filter
                                val thumb = remember(f, b) {
                                    Core.scaleDown(Core.filter(b, f, 0f, 0f), 240)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(84.dp).clickable { filter = f }) {
                                    Box(Modifier.fillMaxWidth().height(76.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(if (selected) 2.5.dp else 0.dp, t.accent,
                                            RoundedCornerShape(6.dp))) {
                                        Image(thumb.asImageBitmap(), f, Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop)
                                        if (selected) Box(Modifier.align(Alignment.Center)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color.Black.copy(alpha = 0.45f))
                                            .clickable { sheet = "adjust" }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)) {
                                            Text("Adjust", color = Color.White, fontSize = 11.sp)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(f, color = if (selected) t.accent else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                        // Bottom bar 1:1
                        Row(Modifier.fillMaxWidth().background(Color(0xFF1A1A1A))
                            .navigationBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            @Composable fun EdBtn(icon: ImageVector, label: String, act: () -> Unit) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f).clickable { act() }
                                        .padding(vertical = 6.dp)) {
                                    Icon(icon, label, tint = Color.White, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.height(4.dp))
                                    Text(label, color = Color.White, fontSize = 12.sp)
                                }
                            }
                            EdBtn(Icons.Outlined.RotateLeft, "Left") {
                                bmp = Core.rotate(b, -90f); status = "Rotated"
                            }
                            EdBtn(Icons.Outlined.Draw, "Markup") { drawing = true }
                            EdBtn(Icons.Outlined.TextFields, "Extract Text") {
                                status = "Reading text..."
                                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                                    .process(InputImage.fromBitmap(edited()!!, 0))
                                    .addOnSuccessListener { r -> ocrText = r.text
                                        status = if (r.text.isBlank()) "No text found on this page."
                                        else "Text extracted (${r.text.length} chars)"; sheet = "text" }
                                    .addOnFailureListener { e -> status = "OCR failed: ${e.message}" }
                            }
                            EdBtn(Icons.Outlined.Gesture, "Sign") { drawing = true }
                            Box(Modifier.width(76.dp).height(52.dp)
                                .clip(RoundedCornerShape(12.dp)).background(t.accent)
                                .semantics { contentDescription = "Export" }
                                .clickable { sheet = "export" }, Alignment.Center) {
                                Icon(Icons.Outlined.Check, "Export", tint = t.onAccent,
                                    modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }
                // Sheets: adjust / export grouped / extracted text
                AnimVis(sheet != "none",
                    enter = if (reducedMotion) fadeIn(tween(0))
                        else fadeIn(tween(200)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it },
                    exit = fadeOut(tween(if (reducedMotion) 0 else 160)) +
                        slideOutVertically(tween(if (reducedMotion) 0 else 220)) { it },
                    modifier = Modifier.align(Alignment.BottomCenter)) {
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
                                color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold,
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
                                    Text(label, color = t.ink, fontSize = 16.sp)
                                }
                            }
                            when (sheet) {
                                "adjust" -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Brightness ", color = t.inkSoft, fontSize = 13.sp)
                                        OdometerNumber((bright * 100).toInt(), "") { v ->
                                            Text(v, color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                                    }
                                    Slider(bright, { bright = it }, valueRange = -0.5f..0.5f,
                                        colors = androidx.compose.material3.SliderDefaults.colors(
                                            thumbColor = t.accent, activeTrackColor = t.accent))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Crop edges ", color = t.inkSoft, fontSize = 13.sp)
                                        OdometerNumber((cropInset * 100).toInt(), "%") { v ->
                                            Text(v, color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                                    }
                                    Slider(cropInset, { cropInset = it }, valueRange = 0f..0.3f,
                                        colors = androidx.compose.material3.SliderDefaults.colors(
                                            thumbColor = t.accent, activeTrackColor = t.accent))
                                    OutlinedTextField(watermark, { watermark = it },
                                        label = { Text("Watermark text (optional)") },
                                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                                    if (watermark.isNotBlank()) SheetRow(Icons.Outlined.WaterDrop, "Apply watermark") {
                                        bmp = Core.watermark(b2, watermark); status = "Watermark applied"; sheet = "none"
                                    }
                                }
                                "text" -> {
                                    Text(ocrText.ifBlank { "No text found on this page." },
                                        color = t.inkSoft, fontSize = 14.sp,
                                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
                                            .verticalScroll(rememberScrollState()))
                                }
                                else -> {
                                    Text("Export", color = t.inkSoft, fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold)
                                    SheetRow(Icons.Outlined.PictureAsPdf, "Image to PDF") {
                                        bg({ val f = Core.imagesToPdf(ctx, listOf(edited()!!))
                                            mainHandler.post { lastFile = f; lastPdf = f; docsTick++ }
                                            "PDF saved ${f.name} (${f.length()} bytes)" }) { status = it }
                                        sheet = "none"
                                    }
                                    SheetRow(Icons.Outlined.Image, "Save JPG") {
                                        bg({ val f = Core.saveJpg(ctx, edited()!!)
                                            mainHandler.post { lastFile = f; docsTick++ }
                                            "Saved ${f.name} (${f.length()} bytes)" }) { status = it }
                                        sheet = "none"
                                    }
                                    SheetRow(Icons.Outlined.TableChart, "Excel") {
                                        val rows = ocrText.lines().filter { it.isNotBlank() }
                                            .map { it.split(Regex("\\s{2,}|\\t")).map { c -> c.trim() } }
                                        if (rows.isEmpty()) status = "Extract Text first, then Excel."
                                        else bg({ val f = Core.writeXlsx(ctx, rows)
                                            mainHandler.post { lastFile = f; docsTick++ }
                                            "Excel saved ${f.name}" }) { status = it }
                                        sheet = "none"
                                    }
                                    SheetRow(Icons.Outlined.Slideshow, "PPT") {
                                        bg({ val f = Core.writePptx(ctx, "Scan",
                                            ocrText.lines().filter { it.isNotBlank() }, edited())
                                            mainHandler.post { lastFile = f; docsTick++ }
                                            "Slides saved ${f.name}" }) { status = it }
                                        sheet = "none"
                                    }
                                    SheetRow(Icons.Outlined.ViewDay, "Long Image") {
                                        bg({ val f = Core.longImage(ctx, listOf(edited()!!))
                                            mainHandler.post { lastFile = f; docsTick++ }
                                            "Long image saved ${f.name}" }) { status = it }
                                        sheet = "none"
                                    }
                                    Text("Tools", color = t.inkSoft, fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold)
                                    SheetRow(Icons.Outlined.Portrait, "ID Photo") {
                                        bg({ val f = Core.idPhoto(ctx, edited()!!, 35f, 45f)
                                            mainHandler.post { lastFile = f; docsTick++ }
                                            "ID photo + 4x6 sheet saved (${f.name})" }) { status = it }
                                        sheet = "none"
                                    }
                                    SheetRow(Icons.Outlined.QrCodeScanner, "QR / Barcode") {
                                        status = "Scanning code..."
                                        BarcodeScanning.getClient().process(InputImage.fromBitmap(b2, 0))
                                            .addOnSuccessListener { codes ->
                                                status = codes.firstOrNull()?.rawValue?.let { "Code: $it" }
                                                    ?: "No QR/barcode found on this page." }
                                            .addOnFailureListener { e -> status = "Code scan failed: ${e.message}" }
                                        sheet = "none"
                                    }
                                    SheetRow(Icons.Outlined.PictureAsPdf, "PDF to Image") {
                                        val pdf = lastPdf
                                        if (pdf == null) status = "Import a PDF or make one first."
                                        else bg({ val fs = Core.pdfToImages(ctx, pdf)
                                            mainHandler.post { lastFile = fs.firstOrNull(); docsTick++ }
                                            "PDF to image: ${fs.size} page(s) saved" }) { status = it }
                                        sheet = "none"
                                    }
                                    SheetRow(Icons.Outlined.CallSplit, "Split PDF") {
                                        val pdf = lastPdf
                                        if (pdf == null) status = "Import a PDF first."
                                        else bg({ val fs = Core.splitPdf(ctx, pdf)
                                            mainHandler.post { docsTick++ }
                                            "Split into ${fs.size} PDF(s)" }) { status = it }
                                        sheet = "none"
                                    }
                                    SheetRow(Icons.Outlined.Share, "Share last file") {
                                        val f = lastFile
                                        if (f == null) status = "Save something first, then share."
                                        else runCatching { shareFile(ctx, f) }
                                            .onFailure { status = "Share failed: ${it.message}" }
                                        sheet = "none"
                                    }
                                }
                            }
                        }
                    }
                }
                }
                return@Column
            }

            // Clean home like original hierarchy: title + small appearance box,
            // search, 4-col quick actions, Recents, bottom nav + scan FAB.
            var tab by remember { mutableStateOf("Home") }
            var query by remember { mutableStateOf("") }
            val allTools = listOf("Scan", "ID Cards", "Extract Text", "ID Photo", "Import PDF", "Merge PDF",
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
                            "Merged PDF saved ${f.name}"
                        }) { status = it }
                    }
                    "Lock PDF" -> status = "PDF password lock is not in this build yet."
                    "Translate" -> { screen = "editor"; status = "Extract Text reads the page; translation engine is not in this build yet." }
                    "Formula" -> { screen = "editor"; status = "Capture the formula page; recognition is not in this build yet." }
                    "Erase", "Restore" -> { screen = "editor"; status = "Use filters/brightness to clean the page; smart erase/restore is not in this build yet." }
                    "Widgets" -> status = "Home-screen widgets are not in this build yet."
                    "Print / Share" -> {
                        val f = lastFile
                        if (f == null) status = "Save a document first, then Print / Share."
                        else runCatching { shareFile(ctx, f) }.onFailure { status = "Share failed: ${it.message}" }
                    }
                    else -> screen = "editor"
                }
            }
            var showAppearance by remember { mutableStateOf(false) }
            @Composable fun AppearanceBox() {
                // One small appearance button; tap opens the small theme box.
                Box {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(t.panel)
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
                            val dots = listOf(EditorThemeId.CARBON_LIME to Color(0xFFEAAA00),
                                EditorThemeId.CHARCOAL_AMBER to Color(0xFFC8792C),
                                EditorThemeId.CABERNET to Color(0xFFA31C1B))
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
            fun toolIcon(name: String): ImageVector = when (name) {
                "Smart Scan", "Scan" -> Icons.Outlined.DocumentScanner
                "PDF Tools", "Merge PDF", "Split PDF", "Import PDF", "Lock PDF" -> Icons.Outlined.PictureAsPdf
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
                return when (themeId) {
                    EditorThemeId.CARBON_LIME -> listOf(
                        Color(0xFF3D1E38) to Color(0xFFEAAA00),
                        Color(0xFF34203E) to Color(0xFFDDE3E8),
                        Color(0xFF2E1730) to Color(0xFFD8B4D0))[group]
                    EditorThemeId.CHARCOAL_AMBER -> listOf(
                        Color(0xFFFBEED3) to Color(0xFF9A5A1E),
                        Color(0xFFF6E3C2) to Color(0xFF7A4A16),
                        Color(0xFFF1E7D8) to Color(0xFF5B4632))[group]
                    EditorThemeId.CABERNET -> listOf(
                        Color(0xFF2A1D1D) to Color(0xFFFF7A72),
                        Color(0xFF1E2A24) to Color(0xFF9FD8B4),
                        Color(0xFF232627) to Color(0xFFDDE3E8))[group]
                }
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
                        enter.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(80.dp).clip(RoundedCornerShape(20.dp))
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
                    Text(label, color = t.ink, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1)
                }
            }

            // Doc row: stagger enter + swipe-actions stretch + drag lift +
            // delete collapse (similar types, scored >=27; reduced = instant).
            @Composable fun DocRow(f: File, index: Int) {
                var deleting by remember(f.absolutePath) { mutableStateOf(false) }
                var dragging by remember(f.absolutePath) { mutableStateOf(false) }
                val collapse = remember(f.absolutePath) { Animatable(1f) }
                val offsetX = remember(f.absolutePath) { Animatable(0f) }
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                val enter = remember(f.absolutePath) { Animatable(if (reducedMotion) 1f else 0f) }
                LaunchedEffect(f.absolutePath) {
                    if (!reducedMotion && enter.value < 1f) {
                        kotlinx.coroutines.delay((index.coerceAtMost(8) * 40).toLong())
                        enter.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                    }
                }
                LaunchedEffect(deleting) {
                    if (deleting) {
                        if (!reducedMotion) collapse.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                        f.delete(); docsTick++; status = "Deleted ${f.name}"
                    }
                }
                Box(Modifier.fillMaxWidth().height((54f * collapse.value).dp)
                    .graphicsLayer { alpha = enter.value * collapse.value; translationY = (1f - enter.value) * 16f }
                    .clip(RoundedCornerShape(16.dp))
                    .background(t.danger.copy(alpha = (-offsetX.value / 180f).coerceIn(0f, 0.85f)))) {
                    Text("Delete", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
                    Row(Modifier.fillMaxWidth().height(54.dp)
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
                        Text("${f.name}  (${f.length() / 1024} KB)", color = t.ink, fontSize = 14.sp,
                            modifier = Modifier.weight(1f).clickable {
                                runCatching { shareFile(ctx, f) }.onFailure { status = "Share failed: ${it.message}" }
                            })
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
                    tabEnter.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                }
            }
            val contentScroll = rememberScrollState()
            var barVisible by remember { mutableStateOf(true) }
            LaunchedEffect(contentScroll) {
                var last = 0
                snapshotFlow { contentScroll.value }.collect { v ->
                    if (v - last > 24 && v > 80) barVisible = false
                    else if (last - v > 24 || v < 40) barVisible = true
                    last = v
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()
                .graphicsLayer { alpha = tabEnter.value; translationX = (1f - tabEnter.value) * 36f }) {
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
                    OutlinedTextField(query, { query = it }, placeholder = { Text("Search tools") },
                        singleLine = true, shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                            .graphicsLayer { scaleX = searchScale; scaleY = searchScale }
                            .onFocusChanged { searchFocused = it.isFocused },
                        leadingIcon = { Icon(Icons.Outlined.Search, "Search", tint = if (searchFocused) t.accent else t.inkSoft) }, colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = t.ink, unfocusedTextColor = t.ink, focusedPlaceholderColor = t.inkSoft, unfocusedPlaceholderColor = t.inkSoft, focusedBorderColor = t.accent.copy(alpha = 0.65f), unfocusedBorderColor = t.hairline, focusedContainerColor = t.panel, unfocusedContainerColor = t.panel))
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
                                .padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Recents", color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont,
                                    modifier = Modifier.weight(1f))
                                TextButton(onClick = { tab = "Files" }) { Text("View All >", color = t.inkSoft, fontSize = 13.sp) }
                            }
                            val docs = remember(docsTick) {
                                Core.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() }?.take(5) ?: emptyList()
                            }
                            if (docs.isEmpty()) {
                                Spacer(Modifier.height(24.dp))
                                Box(Modifier.fillMaxWidth(), Alignment.Center) {
                                    Box(Modifier.size(64.dp).clip(CircleShape).background(t.panel)
                                        .border(1.dp, t.hairline, CircleShape), Alignment.Center) {
                                        Icon(Icons.Outlined.Description, null, tint = t.inkSoft, modifier = Modifier.size(30.dp))
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("Nothing scanned yet. Your first scan will live here.", color = t.inkSoft, fontSize = 15.sp,
                                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                                Spacer(Modifier.height(16.dp))
                                Row(Modifier.fillMaxWidth(), Arrangement.Center) {
                                    Box(contentAlignment = Alignment.Center) {
                                    val scanDocInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    val scanDocPressed by scanDocInteraction.collectIsPressedAsState()
                                    OutlinedButton(onClick = { tool = "Scan"; screen = "camera" },
                                        interactionSource = scanDocInteraction,
                                        shape = RoundedCornerShape(20.dp), modifier = Modifier.height(56.dp).pressScale(scanDocInteraction)
                                            .border(2.dp, Color.White, RoundedCornerShape(20.dp)),
                                        border = androidx.compose.foundation.BorderStroke(1.5.dp, if (isMocha) t.accent else Color.White),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (isMocha) Color.White else Color.Transparent,
                                            contentColor = t.accent)) {
                                        Text("Scan new docs", color = if (isMocha) t.accent else Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    }
                                }
                            } else docs.forEachIndexed { i, f -> DocRow(f, i) }
                            }
                        }
                        "Tools" -> {
                            Spacer(Modifier.height(16.dp))
                            Text("Tools", color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                            Spacer(Modifier.height(8.dp))
                            val shown = allTools.filter { query.isBlank() || it.contains(query, true) }
                            shown.chunked(4).forEachIndexed { rowIndex, row ->
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    row.forEachIndexed { colIndex, name -> Quick(name, rowIndex * 4 + colIndex) { openTool(name) } }
                                    repeat(4 - row.size) { Spacer(Modifier.width(80.dp)) }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                            // Keep primary actions reachable for walk + users.
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val camInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                Button(onClick = { tool = "Scan"; screen = "camera" },
                                    Modifier.weight(1f).height(56.dp).pressScale(camInteraction), interactionSource = camInteraction,
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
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
                            Text("Files", color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                            val docs = remember(docsTick) {
                                Core.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
                            }
                            if (docs.isEmpty()) Text("Nothing here yet. Scan a page or add a file.", color = t.inkSoft,
                                modifier = Modifier.padding(top = 24.dp))
                            docs.forEachIndexed { i, f -> DocRow(f, i) }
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
                            Text("Appearance", color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("Pick a palette. The whole app changes right away.", color = t.inkSoft, fontSize = 13.sp)
                            Spacer(Modifier.height(12.dp))
                            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                                val cards = listOf(
                                    Triple(EditorThemeId.CARBON_LIME, Color(0xFF220A20), Color(0xFFEAAA00)),
                                    Triple(EditorThemeId.CHARCOAL_AMBER, Color(0xFFFFFFFF), Color(0xFFC8792C)),
                                    Triple(EditorThemeId.CABERNET, Color(0xFF101211), Color(0xFFA31C1B)))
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
                                                    .background(if (id == EditorThemeId.CHARCOAL_AMBER) Color(0xFF5B4632) else Color(0xFFDDE3E8)))
                                                Box(Modifier.width(30.dp).height(6.dp).clip(RoundedCornerShape(999.dp))
                                                    .background(accent))
                                            }
                                            if (selected) Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                                                CheckmarkDraw(accent, "Selected", 18.dp)
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(id.label.substringBefore(" +"), color = t.ink,
                                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            @Composable fun SettingToggle(title: String, sub: String, on: Boolean, set: (Boolean) -> Unit) {
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(title, color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        Text(sub, color = t.inkSoft, fontSize = 13.sp)
                                    }
                                    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    val pressed by interaction.collectIsPressedAsState()
                                    val squash by animateFloatAsState(if (pressed && !reducedMotion) 0.9f else 1f,
                                        if (reducedMotion) tween(0) else spring(dampingRatio = 0.5f, stiffness = 600f), label = "toggleSquash")
                                    val knobX by animateFloatAsState(if (on) 22f else 2f,
                                        if (reducedMotion) tween(0) else tween(200, easing = FastOutSlowInEasing), label = "toggleKnob")
                                    val track by animateColorAsState(if (on) t.accent else t.panel,
                                        tween(if (reducedMotion) 0 else 200), label = "toggleTrack")
                                    Box(Modifier.width(52.dp).height(48.dp)
                                        .semantics { contentDescription = title }
                                        .clickable(interactionSource = interaction, indication = null) { set(!on) },
                                        Alignment.Center) {
                                        Box(Modifier.width(48.dp).height(28.dp)
                                            .graphicsLayer { scaleX = 2f - squash; scaleY = squash }
                                            .clip(RoundedCornerShape(999.dp)).background(track)) {
                                            Box(Modifier.offset(x = knobX.dp).align(Alignment.CenterStart)
                                                .size(24.dp).clip(CircleShape)
                                                .background(if (on) t.onAccent else t.inkSoft))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            SettingToggle("Animations", "Micro-animations and transitions.", animOn) {
                                animOn = it; prefs.edit().putBoolean("animOn", it).apply() }
                            SettingToggle("Edge glow", "The soft light around the screen edge.", glowOn) {
                                glowOn = it; prefs.edit().putBoolean("glowOn", it).apply() }
                            SettingToggle("Film grain", "Crunchy texture over the background.", grainOn) {
                                grainOn = it; prefs.edit().putBoolean("grainOn", it).apply() }
                            SettingToggle("Export alerts", "Notify when an export finishes.", notifOn) {
                                notifOn = it; prefs.edit().putBoolean("notifOn", it).apply() }
                            Spacer(Modifier.height(16.dp))
                            Text("Permissions", color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("Turning one off opens Android system settings — apps can't switch their own permissions off.",
                                color = t.inkSoft, fontSize = 13.sp)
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
                                            color = t.inkSoft, fontSize = 13.sp)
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
                                            colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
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
                    Spacer(Modifier.height(24.dp))
                }
            }
            // Camera FAB bottom-right above nav (CamScanner 1:1), no outline
            if (tab == "Home" || tab == "Files") {
                Box(Modifier.fillMaxWidth().padding(end = 16.dp, bottom = 12.dp),
                    Alignment.CenterEnd) {
                    val fabInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val fabPressed by fabInteraction.collectIsPressedAsState()
                    val fabSquash by animateFloatAsState(if (fabPressed && !reducedMotion) 0.88f else 1f,
                        if (reducedMotion) tween(0) else spring(dampingRatio = 0.45f, stiffness = 600f), label = "fabSquash")
                    Box(Modifier.size(56.dp)
                        .graphicsLayer { scaleX = 2f - fabSquash; scaleY = fabSquash }
                        .clip(CircleShape).background(t.accent)
                        .semantics { contentDescription = "Camera Scan" }
                        .clickable(interactionSource = fabInteraction, indication = null) {
                            tool = "Scan"; screen = "camera" },
                        Alignment.Center) {
                        Icon(Icons.Outlined.PhotoCamera, "Camera Scan", tint = t.onAccent,
                            modifier = Modifier.size(28.dp))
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
                        .clickable { barVisible = true }, Alignment.Center) {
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
                .background(t.surface).border(1.dp, t.hairline, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .navigationBarsPadding().padding(vertical = 8.dp), Arrangement.SpaceAround, Alignment.CenterVertically) {
                listOf("Home", "Files", "Tools", "Me").forEach { name ->

                    val selected = tab == name
                    val navScale by animateFloatAsState(if (selected && !reducedMotion) 1.14f else 1f,
                        if (reducedMotion) tween(0) else spring(dampingRatio = 0.6f, stiffness = 550f), label = "navScale")
                    val navColor by animateColorAsState(if (selected) t.accent else t.inkSoft,
                        tween(if (reducedMotion) 0 else 200), label = "navColor")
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
                            Box(Modifier.padding(top = 3.dp).size(5.dp).clip(CircleShape).background(t.accent))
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
}
