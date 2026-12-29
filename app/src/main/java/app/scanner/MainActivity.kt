package app.scanner

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
        setContent { App() }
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
        if (uri != null) bg({ val b = Core.load(ctx, uri); mainHandler.post { bmp = b; screen = "editor" }; "Imported ${b.width}x${b.height}" }) { status = it }
    }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) bg({
            val f = Core.copyUriToFile(ctx, uri, "Import-${Core.stamp()}.pdf")
            mainHandler.post { lastPdf = f; lastFile = f; docsTick++ }
            "PDF imported: ${f.name} (${f.length()} bytes). Use PDF to Image / Split / Merge."
        }) { status = it }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b ->
        if (b != null) { bmp = Core.scaleDown(b, 2400); status = "Captured ${bmp!!.width}x${bmp!!.height}"; screen = "editor" }
    }

    EditorTheme(themeId) {
        val t = theme()
        val headlineFont = FontFamily(Font(R.font.oswald_bold, FontWeight.Bold))
        Box(Modifier.fillMaxSize()) {
        // Sir: gradient background (not solid) + grain + glow, all 3 themes.
        // Each theme mixes ALL THREE of its palette colours into the
        // background gradient + glows (blended dark enough for text contrast):
        //  Aubergine: Ice Silver #DDE3E8 + Deep Aubergine #3A0F34 + Marigold #EAAA00
        //  Mocha:     Mocha #5B4632 + Champagne #F4D9A0 + Burnt Amber #C8792C
        //  Charcoal:  Charcoal #171717 + Forest #06110C + Crimson #A31C1B
        // Subtle, never overpowering; behind content, intercepts no touches.
        fun mix(a: Color, b: Color, f: Float) = androidx.compose.ui.graphics.lerp(a, b, f)
        val (palA, palB, palC) = when (themeId) {
            EditorThemeId.CARBON_LIME -> Triple(Color(0xFF3A0F34), Color(0xFFEAAA00), Color(0xFFDDE3E8))
            EditorThemeId.CHARCOAL_AMBER -> Triple(Color(0xFF5B4632), Color(0xFFC8792C), Color(0xFFF4D9A0))
            EditorThemeId.CABERNET -> Triple(Color(0xFF171717), Color(0xFFA31C1B), Color(0xFF06110C))
        }
        val bgStops = arrayOf(
            0.00f to mix(palA, Color.Black, 0.50f),
            0.36f to mix(palA, Color.Black, 0.12f),
            0.64f to mix(mix(palA, Color.Black, 0.10f), palB, 0.26f),
            0.86f to mix(palA, palC, when (themeId) {
                EditorThemeId.CABERNET -> 0.55f
                EditorThemeId.CHARCOAL_AMBER -> 0.12f
                else -> 0.16f }),
            1.00f to mix(palA, Color.Black, 0.38f))
        val grain = remember {
            var seed = 0x2F6E2B1L
            fun rnd(): Float { seed = seed * 6364136223846793005L + 1442695040888963407L
                return ((seed ushr 33) and 0xFFFFFF) / 16777216f }
            List(2200) { Triple(rnd(), rnd(), rnd()) }
        }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.linearGradient(
                colorStops = bgStops,
                start = Offset(0f, 0f), end = Offset(size.width, size.height)))
            // Glow 1: palette colour B (Marigold / Burnt Amber / Crimson)
            drawRect(Brush.radialGradient(
                colors = listOf(palB.copy(alpha = 0.20f), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.06f),
                radius = size.width * 0.95f))
            // Glow 2: palette colour C (Ice Silver / Champagne / Forest)
            drawRect(Brush.radialGradient(
                colors = listOf(palC.copy(alpha = if (themeId == EditorThemeId.CABERNET) 0.30f else 0.10f), Color.Transparent),
                center = Offset(size.width * 0.05f, size.height * 0.96f),
                radius = size.width * 0.85f))
            drawRect(Brush.radialGradient(
                colors = listOf(palB.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.30f),
                radius = size.width * 0.70f))
            grain.forEachIndexed { i, (gx, gy, gr) ->
                drawCircle(
                    color = if (i % 3 == 0) Color.Black.copy(alpha = 0.05f + gr * 0.05f)
                            else Color.White.copy(alpha = 0.03f + gr * 0.06f),
                    radius = 0.8f + gr * 1.1f,
                    center = Offset(gx * size.width, gy * size.height))
            }
        }
        if (!onboarded) {
            Box(Modifier.fillMaxSize().border(3.dp, Brush.linearGradient(
                listOf(palB.copy(alpha = 0.65f), palC.copy(alpha = 0.35f), palB.copy(alpha = 0.45f))),
                androidx.compose.ui.graphics.RectangleShape))
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            if (!onboarded) {
                // Smooth onboarding: one screen, no permissions, skip = start.
                Spacer(Modifier.height(48.dp))
                Box(Modifier.size(112.dp).clip(CircleShape).background(t.accent.copy(alpha = 0.18f)), Alignment.Center) { Image(painterResource(R.drawable.logo), "Scanner logo", modifier = Modifier.size(88.dp)) }
                Spacer(Modifier.height(24.dp))
                Text("Scanner", color = t.ink, fontSize = 42.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
                Spacer(Modifier.height(8.dp))
                Text("Scan a page, tidy it up, save it as a PDF. It all stays on your phone. No account, nothing sent anywhere.",
                    color = t.inkSoft, fontSize = 16.sp)
                Spacer(Modifier.height(24.dp))
                Text("Scan  ·  Crop  ·  PDF", color = t.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Button(onClick = { finishOnboarding() }, Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
                    Text("Get started", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { finishOnboarding() }, Modifier.fillMaxWidth()) {
                    Text("Skip", color = t.inkSoft)
                }
                return@Column
            }

            if (screen == "editor") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { screen = "home" }, modifier = Modifier.height(48.dp)) { Icon(Icons.Outlined.ArrowBack, "Home", tint = t.accent, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(4.dp)); Text("Home", color = t.accent) }
                    Text(tool, color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    Box(Modifier.clip(RoundedCornerShape(999.dp)).background(t.accent)
                        .height(48.dp).clickable { screen = "home" }.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Text("Done", color = t.onAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                Text(status, color = t.inkSoft, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val b = bmp
                    if (b == null) {
                        Text("Add a page first, with the camera or from your files. It stays on your phone.", color = t.inkSoft)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { camera.launch(null) }, shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) { Text("Camera Scan") }
                            OutlinedButton(onClick = { pickImage.launch("image/*") }, shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = t.accent)) { Text("Import Image") }
                        }
                    } else {
                        Box(Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(20.dp))
                            .background(t.panel).onSizeChanged { previewSize = it }
                            .pointerInput(drawing) {
                                if (drawing) detectDragGestures(
                                    onDragStart = { o -> strokes = strokes + listOf(listOf(o.x / size.width to o.y / size.height)) },
                                    onDrag = { change, _ ->
                                        val p = change.position.x / size.width to change.position.y / size.height
                                        if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) + listOf(strokes.last() + p)
                                    })
                            }) {
                            Image(edited()!!.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            if (drawing) Text("Draw to sign / annotate, then Apply drawing",
                                color = t.accent, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Original", "Lighten", "Magic", "B/W", "Grayscale").forEach { f ->
                                Box(Modifier.clip(RoundedCornerShape(999.dp))
                                    .background(if (f == filter) t.accent else t.panel)
                                    .height(48.dp).clickable { filter = f }.padding(horizontal = 16.dp, vertical = 14.dp)) {
                                    Text(f, color = if (f == filter) t.onAccent else t.ink, fontSize = 13.sp)
                                }
                            }
                        }
                        Text("Crop edges ${(cropInset * 100).toInt()}%", color = t.inkSoft, fontSize = 12.sp)
                        Slider(cropInset, { cropInset = it }, valueRange = 0f .. 0.3f)
                        Text("Brightness ${(bright * 100).toInt()}", color = t.inkSoft, fontSize = 12.sp)
                        Slider(bright, { bright = it }, valueRange = -0.5f .. 0.5f)
                        OutlinedTextField(watermark, { watermark = it }, label = { Text("Watermark text (optional)") },
                            modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Spacer(Modifier.height(12.dp))
                        @Composable fun act(label: String, run: () -> Unit) {
                            OutlinedButton(onClick = run, shape = RoundedCornerShape(20.dp), modifier = Modifier.height(48.dp)) { Text(label, fontSize = 13.sp) }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            act("Rotate") { bmp = Core.rotate(b, 90f); status = "Rotated" }
                            act(if (drawing) "Apply drawing" else "Sign / Annotate") {
                                if (drawing) { bmp = Core.drawStrokes(b, strokes); strokes = emptyList(); drawing = false; status = "Drawing applied" }
                                else drawing = true
                            }
                            act("Save JPG") { bg({ val f = Core.saveJpg(ctx, edited()!!); mainHandler.post { lastFile = f; docsTick++ }; "Saved ${f.name} (${f.length()} bytes)" }) { status = it } }
                            act("Image to PDF") { bg({ val f = Core.imagesToPdf(ctx, listOf(edited()!!)); mainHandler.post { lastFile = f; lastPdf = f; docsTick++ }; "PDF saved ${f.name} (${f.length()} bytes)" }) { status = it } }
                            act("PDF to Image") {
                                val pdf = lastPdf
                                if (pdf == null) status = "Import a PDF or make one first (Home > Import PDF)."
                                else bg({ val fs = Core.pdfToImages(ctx, pdf); mainHandler.post { lastFile = fs.firstOrNull(); docsTick++ }; "PDF to image: ${fs.size} page(s) saved" }) { status = it }
                            }
                            act("Extract Text") {
                                status = "Reading text..."
                                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                                    .process(InputImage.fromBitmap(edited()!!, 0))
                                    .addOnSuccessListener { r -> ocrText = r.text; status = if (r.text.isBlank()) "No text found on this page." else "Text extracted (${r.text.length} chars)" }
                                    .addOnFailureListener { e -> status = "OCR failed: ${e.message}" }
                            }
                            act("Excel") {
                                val rows = ocrText.lines().filter { it.isNotBlank() }.map { it.split(Regex("\\s{2,}|\\t")).map { c -> c.trim() } }
                                if (rows.isEmpty()) status = "Extract Text first, then Excel."
                                else bg({ val f = Core.writeXlsx(ctx, rows); mainHandler.post { lastFile = f; docsTick++ }; "Excel saved ${f.name}" }) { status = it }
                            }
                            act("PPT") {
                                bg({ val f = Core.writePptx(ctx, "Scan", ocrText.lines().filter { it.isNotBlank() }, edited()); mainHandler.post { lastFile = f; docsTick++ }; "Slides saved ${f.name}" }) { status = it }
                            }
                            act("Long Image") { bg({ val f = Core.longImage(ctx, listOf(edited()!!)); mainHandler.post { lastFile = f; docsTick++ }; "Long image saved ${f.name}" }) { status = it } }
                            act("ID Photo") { bg({ val f = Core.idPhoto(ctx, edited()!!, 35f, 45f); mainHandler.post { lastFile = f; docsTick++ }; "ID photo + 4x6 sheet saved (${f.name})" }) { status = it } }
                            act("Watermark") {
                                if (watermark.isBlank()) status = "Type watermark text above first."
                                else { bmp = Core.watermark(b, watermark); status = "Watermark applied" }
                            }
                            act("QR / Barcode") {
                                status = "Scanning code..."
                                BarcodeScanning.getClient().process(InputImage.fromBitmap(b, 0))
                                    .addOnSuccessListener { codes -> status = codes.firstOrNull()?.rawValue?.let { "Code: $it" } ?: "No QR/barcode found on this page." }
                                    .addOnFailureListener { e -> status = "Code scan failed: ${e.message}" }
                            }
                            act("Split PDF") {
                                val pdf = lastPdf
                                if (pdf == null) status = "Import a PDF first (Home > Import PDF)."
                                else bg({ val fs = Core.splitPdf(ctx, pdf); mainHandler.post { docsTick++ }; "Split into ${fs.size} PDF(s)" }) { status = it }
                            }
                            act("Share last file") {
                                val f = lastFile
                                if (f == null) status = "Save something first, then share."
                                else runCatching { shareFile(ctx, f) }.onFailure { status = "Share failed: ${it.message}" }
                            }
                        }
                        if (ocrText.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text("Extracted text", color = t.ink, fontWeight = FontWeight.Bold)
                            Text(ocrText, color = t.inkSoft, fontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(t.panel).padding(16.dp))
                        }
                        Spacer(Modifier.height(24.dp))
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
                    "Scan", "ID Cards", "Book", "Whiteboard" -> camera.launch(null)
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
                        Row(Modifier.align(Alignment.TopEnd).padding(top = 48.dp)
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
            fun toolColor(name: String): Color = when (name) {
                "Smart Scan", "Scan", "Extract Text", "QR Code" -> Color(0xFFB7E332)
                "PDF Tools", "Merge PDF", "Split PDF", "Import PDF", "Lock PDF" -> Color(0xFFFF7A59)
                "Import Images", "Import", "Long Image", "ID Photo" -> Color(0xFF5EA8FF)
                "Import Files", "Book", "Slides", "PPT" -> Color(0xFFFFB020)
                "ID Cards", "Sign", "Stamp" -> Color(0xFF2FD4C4)
                "Excel" -> Color(0xFF4ADE80)
                "Watermark", "Erase", "Restore", "Whiteboard" -> Color(0xFFC8A97E)
                "Formula", "Translate", "Widgets", "All Tools" -> Color(0xFFB79CFF)
                else -> Color(0xFFB7E332)
            }
            @Composable fun Quick(label: String, onClick: () -> Unit) {
                val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val squash by androidx.compose.animation.core.animateFloatAsState(
                    if (pressed) 0.88f else 1f,
                    androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 600f), label = "squash")
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(80.dp).clip(RoundedCornerShape(20.dp))
                        .clickable(interactionSource = interaction, indication = null) { onClick() }
                        .padding(vertical = 4.dp)) {
                    Box(Modifier.size(52.dp).graphicsLayer { scaleX = 2f - squash; scaleY = squash }.clip(CircleShape).background(toolColor(label).copy(alpha = 0.30f)), Alignment.Center) {
                        Icon(toolIcon(label), label, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(label, color = t.ink, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(t.accent.copy(alpha = 0.18f)), Alignment.Center) { Image(painterResource(R.drawable.logo), "Scanner logo", modifier = Modifier.size(34.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Text("Scanner", color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = headlineFont,
                            modifier = Modifier.weight(1f))
                        AppearanceBox()
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(query, { query = it }, placeholder = { Text("Search tools") },
                        singleLine = true, shape = RoundedCornerShape(999.dp), modifier = Modifier.fillMaxWidth(), leadingIcon = { Icon(Icons.Outlined.Search, "Search", tint = t.inkSoft) }, colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = t.ink, unfocusedTextColor = t.ink, focusedPlaceholderColor = t.inkSoft, unfocusedPlaceholderColor = t.inkSoft, focusedBorderColor = t.hairline, unfocusedBorderColor = t.hairline))
                    if (status.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(status, color = t.inkSoft, fontSize = 12.sp)
                    }
                    when (tab) {
                        "Home" -> {
                            Spacer(Modifier.height(16.dp))
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Quick("Smart Scan") { tool = "Scan"; camera.launch(null) }
                                Quick("PDF Tools") { tab = "Tools" }
                                Quick("Import Images") { tool = "Import"; pickImage.launch("image/*") }
                                Quick("Import Files") { pickPdf.launch("application/pdf") }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Quick("ID Cards") { openTool("ID Cards") }
                                Quick("Extract Text") { openTool("Extract Text") }
                                Quick("ID Photo") { openTool("ID Photo") }
                                Quick("All Tools") { tab = "Tools" }
                            }
                            Spacer(Modifier.height(20.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Recents", color = t.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f))
                                TextButton(onClick = { tab = "Files" }) { Text("View All >", color = t.inkSoft, fontSize = 13.sp) }
                            }
                            val docs = remember(docsTick) {
                                Core.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() }?.take(5) ?: emptyList()
                            }
                            if (docs.isEmpty()) {
                                Spacer(Modifier.height(32.dp))
                                Text("Nothing scanned yet", color = t.inkSoft, fontSize = 15.sp,
                                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                                Spacer(Modifier.height(16.dp))
                                Row(Modifier.fillMaxWidth(), Arrangement.Center) {
                                    OutlinedButton(onClick = { tool = "Scan"; camera.launch(null) },
                                        shape = RoundedCornerShape(20.dp), modifier = Modifier.height(48.dp)) {
                                        Text("Scan new docs", color = t.accent, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else docs.forEach { f ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${f.name}  (${f.length() / 1024} KB)", color = t.ink, fontSize = 14.sp,
                                        modifier = Modifier.weight(1f).clickable {
                                            runCatching { shareFile(ctx, f) }.onFailure { status = "Share failed: ${it.message}" }
                                        })
                                    TextButton(onClick = { f.delete(); docsTick++; status = "Deleted ${f.name}" }) {
                                        Text("Delete", color = t.danger, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        "Tools" -> {
                            Spacer(Modifier.height(16.dp))
                            Text("Tools", color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            val shown = allTools.filter { query.isBlank() || it.contains(query, true) }
                            shown.chunked(4).forEach { row ->
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    row.forEach { name -> Quick(name) { openTool(name) } }
                                    repeat(4 - row.size) { Spacer(Modifier.width(80.dp)) }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                            // Keep primary actions reachable for walk + users.
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { tool = "Scan"; camera.launch(null) }, Modifier.weight(1f).height(52.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = t.accent, contentColor = t.onAccent)) {
                                    Text("Camera Scan", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = { tool = "Import"; pickImage.launch("image/*") },
                                    Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(20.dp)) {
                                    Text("Import Image")
                                }
                            }
                        }
                        "Files" -> {
                            Spacer(Modifier.height(16.dp))
                            Text("Files", color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            val docs = remember(docsTick) {
                                Core.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
                            }
                            if (docs.isEmpty()) Text("Nothing here yet. Scan a page or add a file.", color = t.inkSoft,
                                modifier = Modifier.padding(top = 24.dp))
                            docs.forEach { f ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${f.name}  (${f.length() / 1024} KB)", color = t.ink, fontSize = 14.sp,
                                        modifier = Modifier.weight(1f).clickable {
                                            runCatching { shareFile(ctx, f) }.onFailure { status = "Share failed: ${it.message}" }
                                        })
                                    TextButton(onClick = { f.delete(); docsTick++; status = "Deleted ${f.name}" }) {
                                        Text("Delete", color = t.danger, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        else -> {
                            Spacer(Modifier.height(16.dp))
                            Text("Me", color = t.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(16.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Appearance", color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Text(themeId.label, color = t.inkSoft, fontSize = 13.sp)
                                }
                                AppearanceBox()
                            }
                            Spacer(Modifier.height(20.dp))
                            Text("No account needed. Your files stay on this phone.", color = t.inkSoft, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
            // Bottom nav: Home / Files / Tools / Me
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceAround, Alignment.CenterVertically) {
                listOf("Home", "Files", "Scan", "Tools", "Me").forEach { name ->
                    if (name == "Scan") {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(t.accent)
                            .border(4.dp, t.desk, CircleShape)
                            .semantics { contentDescription = "Camera Scan" }
                            .clickable { tool = "Scan"; camera.launch(null) }, Alignment.Center) {
                            Icon(Icons.Outlined.PhotoCamera, "Camera Scan", tint = t.onAccent, modifier = Modifier.size(28.dp))
                        }
                    } else
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(72.dp).clip(RoundedCornerShape(20.dp))
                            .clickable { tab = name }.padding(vertical = 6.dp)) {
                        Icon(when (name) { "Home" -> Icons.Outlined.Home; "Files" -> Icons.Outlined.Folder;
                            "Tools" -> Icons.Outlined.Apps; else -> Icons.Outlined.Person }, name,
                            tint = if (tab == name) t.accent else t.inkSoft, modifier = Modifier.size(24.dp))
                        Text(name, color = if (tab == name) t.accent else t.inkSoft, fontSize = 12.sp,
                            fontWeight = if (tab == name) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
        }
    }
}
