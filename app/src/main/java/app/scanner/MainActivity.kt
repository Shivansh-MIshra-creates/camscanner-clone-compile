package app.scanner
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.scanner.editor.v2.*
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
 override fun onCreate(b: Bundle?) { super.onCreate(b); setContent { App() } }
}

fun share(ctx: android.content.Context, f: File) {
 val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
 val type = when (f.extension.lowercase()) { "pdf" -> "application/pdf"; "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png";
  "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
  "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"; else -> "*/*" }
 ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
  this.type = type; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Share ${f.name}"))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun App() {
 val ctx = LocalContext.current
 var themeId by remember { mutableStateOf(EditorThemeId.CARBON_LIME) }
 var screen by remember { mutableStateOf("home") }
 var window by remember { mutableStateOf(EditorWindow.CROP) }
 var pages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
 var pageIdx by remember { mutableIntStateOf(0) }
 var status by remember { mutableStateOf("Ready. Scan, import an image or PDF.") }
 var ocrText by remember { mutableStateOf("") }
 var quad by remember { mutableStateOf(CropQuad.WHOLE) }
 var mode by remember { mutableStateOf(EnhanceMode.ORIGINAL) }
 var adj by remember { mutableStateOf(Adjustments()) }
 var watermark by remember { mutableStateOf("") }
 var strokes by remember { mutableStateOf<List<List<Pair<Float, Float>>>>(emptyList()) }
 var signStrokes by remember { mutableStateOf<List<List<Pair<Float, Float>>>>(emptyList()) }
 var pendingTool by remember { mutableStateOf("Scan") }
 var refresh by remember { mutableIntStateOf(0) }
 val docs = remember(refresh) { Core.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList() }

 fun toast(s: String) { status = s; Toast.makeText(ctx, s, Toast.LENGTH_LONG).show() }
 fun bg(label: String, work: () -> String) { status = "$label…"; thread { try { val r = work(); (ctx as ComponentActivity).runOnUiThread { refresh++; toast(r) } }
   catch (e: Exception) { (ctx as ComponentActivity).runOnUiThread { toast("$label failed: ${e.message}") } } } }
 fun current(): Bitmap? = pages.getOrNull(pageIdx)
 fun processed(): Bitmap? { val b = current() ?: return null
   var out = Core.cropQuad(b, quad.tl.x, quad.tl.y, quad.br.x, quad.br.y)
   out = Core.filter(out, when (mode) { EnhanceMode.ORIGINAL -> "Original"; EnhanceMode.LIGHTEN -> "Lighten"; EnhanceMode.MAGIC_COLOR -> "Magic"; EnhanceMode.BW -> "B/W"; EnhanceMode.GRAYSCALE -> "Grayscale" }, adj.brightness, adj.contrast)
   out = Core.drawStrokes(out, strokes); out = Core.drawStrokes(out, signStrokes, android.graphics.Color.BLUE, 0.008f)
   return Core.watermark(out, watermark) }
 fun runOcr(done: (String) -> Unit) { val b = processed(); if (b == null) { toast("Import or scan a page first"); return }
   status = "Extracting text (on-device OCR)…"
   TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromBitmap(b, 0))
    .addOnSuccessListener { ocrText = it.text; done(it.text) }
    .addOnFailureListener { toast("OCR failed: ${it.message}") } }

 val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
   if (uri != null) bg("Importing image") { val b = Core.load(ctx, uri); (ctx as ComponentActivity).runOnUiThread {
     pages = pages + b; pageIdx = pages.lastIndex; screen = "editor"; quad = CropQuad.WHOLE }; "Image imported as page ${pages.size + 1}. Crop, filter, then Save PDF." } }
 val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
   if (uri != null) bg("Importing PDF") { val f = Core.copyUriToFile(ctx, uri, "Import-${Core.stamp()}.pdf")
     when (pendingTool) {
       "PDF to Image" -> "Saved ${Core.pdfToImages(ctx, f).size} page images to Documents."
       "Split PDF" -> "Split into ${Core.splitPdf(ctx, f).size} PDFs in Documents."
       "Long Image" -> "Long image saved: ${Core.longImage(ctx, Core.pdfPageBitmaps(f)).name}"
       else -> { val bmps = Core.pdfPageBitmaps(f); (ctx as ComponentActivity).runOnUiThread { pages = bmps; pageIdx = 0; screen = "editor" }; "PDF opened: ${bmps.size} pages. Edit, then Save PDF / Excel / PPT." }
     } } }
 val pickMerge = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
   if (uris.isNotEmpty()) bg("Merging PDFs") { val files = uris.mapIndexed { i, u -> Core.copyUriToFile(ctx, u, "merge-src-$i-${Core.stamp()}.pdf") }
     "Merged ${files.size} PDFs: ${Core.mergePdfs(ctx, files).name}" } }
 val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
   if (bmp != null) { pages = pages + Core.scaleDown(bmp, 2400); pageIdx = pages.lastIndex; screen = "editor"; quad = CropQuad.WHOLE; toast("Captured. Crop the corners, pick a filter, Save PDF.") } }

 fun tool(name: String) { pendingTool = name; when (name) {
   "Scan", "ID Cards", "Whiteboard", "Slides", "Book", "Formula", "ID Photo" -> camera.launch(null)
   "Import Image", "Extract Text", "Excel", "PPT", "QR Code", "Translate", "Sign", "Watermark", "Erase", "Restore" ->
     if (pages.isEmpty()) pickImage.launch("image/*") else { screen = "editor"; window = when (name) { "Sign" -> EditorWindow.SIGN; "Watermark" -> EditorWindow.WATERMARK; else -> EditorWindow.FILTERS }
       if (name == "Extract Text" || name == "Translate") runOcr { toast(if (it.isBlank()) "No text found" else "Text extracted — see OCR panel in editor") }
       if (name == "Excel") runOcr { t -> bg("Making Excel") { "Excel saved: ${Core.writeXlsx(ctx, t.lines().ifEmpty { listOf("") }.map { it.split(Regex("\\s{2,}|\\t")).map { c -> c.trim() } }).name}" } }
       if (name == "PPT") runOcr { t -> bg("Making PPT") { "PPT saved: ${Core.writePptx(ctx, "Scanned slide", t.lines(), processed()).name}" } }
       if (name == "QR Code") { val b = processed(); if (b != null) BarcodeScanning.getClient().process(InputImage.fromBitmap(b, 0))
         .addOnSuccessListener { r -> toast(if (r.isEmpty()) "No QR/barcode found" else r.joinToString { it.rawValue ?: "" }) }
         .addOnFailureListener { toast("QR failed: ${it.message}") } }
     }
   "Import PDF", "PDF to Image", "Split PDF", "Long Image" -> pickPdf.launch("application/pdf")
   "Merge PDF" -> pickMerge.launch("application/pdf")
   "Print" -> { val f = docs.firstOrNull { it.extension == "pdf" }; if (f == null) toast("Save a PDF first, then Print shares it to a printer app") else share(ctx, f) }
   "Lock", "Stamp", "Widgets" -> toast("$name: use Watermark for stamps; PDF password lock is not in this build (named stub). Widget: long-press launcher is OS-side.")
   else -> pickImage.launch("image/*") } }

 if (screen == "editor") {
  EditorShell("Document (${pages.size} pages)", true, window, themeId, { window = it }, { themeId = it }, { screen = "home" },
   { bg("Saving PDF") { val p = processed() ?: throw IllegalStateException("No page"); "PDF saved: ${Core.imagesToPdf(ctx, listOf(p)).name}" } }) { w ->
   EditorTheme(themeId) { val t = theme()
    Column(Modifier.fillMaxSize().background(t.desk).verticalScroll(rememberScrollState()).padding(12.dp)) {
     Text(status, color = t.inkSoft, fontSize = 13.sp); Spacer(Modifier.height(8.dp))
     // page strip
     Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
       pages.forEachIndexed { i, b -> Box(Modifier.size(56.dp, 72.dp).clip(RoundedCornerShape(8.dp))
         .border(if (i == pageIdx) 3.dp else 1.dp, if (i == pageIdx) t.accent else t.hairline, RoundedCornerShape(8.dp))
         .clickable { pageIdx = i }) { Image(b.asImageBitmap(), "Page ${i + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
       OutlinedButton(onClick = { camera.launch(null) }) { Text("+ Scan") }
       OutlinedButton(onClick = { pickImage.launch("image/*") }) { Text("+ Image") }
       if (pages.size > 1) OutlinedButton(onClick = { pages = pages.filterIndexed { i, _ -> i != pageIdx }; pageIdx = 0 }) { Text("Remove page") }
     }
     Spacer(Modifier.height(10.dp))
     val shown = processed()
     if (shown == null) Text("No page yet — tap + Scan or + Image.", color = t.ink)
     else {
       var scale by remember(pageIdx) { mutableFloatStateOf(1f) }; var off by remember(pageIdx) { mutableStateOf(Offset.Zero) }
       Box(Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(12.dp)).background(t.page)
         .pointerInput(pageIdx) { detectTransformGestures { _, pan, zoom, _ -> scale = (scale * zoom).coerceIn(1f, 5f); off += pan } }) {
         Image(shown.asImageBitmap(), "Page preview. Pinch to zoom, drag to pan.", Modifier.fillMaxSize()
           .graphicsLayer(scaleX = scale, scaleY = scale, translationX = off.x, translationY = off.y), contentScale = ContentScale.Fit)
       }
       Text("Pinch to zoom · drag to pan · page ${pageIdx + 1}/${pages.size}", color = t.inkSoft, fontSize = 12.sp)
     }
     Spacer(Modifier.height(10.dp))
     when (w) {
       EditorWindow.CROP -> {
         Text("Crop — drag sliders to trim edges, or use a preset", color = t.ink, fontWeight = FontWeight.Bold)
         listOf("Full page" to 0f, "Trim 5%" to 0.05f, "Trim 10%" to 0.10f, "ID card" to 0.18f).forEach { (label, v) ->
           OutlinedButton(onClick = { quad = CropQuad(NormalizedPoint(v, v), NormalizedPoint(1 - v, v), NormalizedPoint(1 - v, 1 - v), NormalizedPoint(v, 1 - v), true) },
             modifier = Modifier.fillMaxWidth()) { Text(label) } }
         Text("Left ${(quad.tl.x * 100).toInt()}%", color = t.inkSoft)
         Slider(quad.tl.x, { v -> quad = quad.copy(tl = NormalizedPoint(v.coerceIn(0f, 0.45f), quad.tl.y), bl = NormalizedPoint(v.coerceIn(0f, 0.45f), quad.bl.y)) })
         Text("Right ${(quad.br.x * 100).toInt()}%", color = t.inkSoft)
         Slider(quad.br.x, { v -> quad = quad.copy(br = NormalizedPoint(v.coerceIn(0.55f, 1f), quad.br.y), tr = NormalizedPoint(v.coerceIn(0.55f, 1f), quad.tr.y)) })
         Text("Top ${(quad.tl.y * 100).toInt()}%", color = t.inkSoft)
         Slider(quad.tl.y, { v -> quad = quad.copy(tl = NormalizedPoint(quad.tl.x, v.coerceIn(0f, 0.45f)), tr = NormalizedPoint(quad.tr.x, v.coerceIn(0f, 0.45f))) })
         Text("Bottom ${(quad.br.y * 100).toInt()}%", color = t.inkSoft)
         Slider(quad.br.y, { v -> quad = quad.copy(br = NormalizedPoint(quad.br.x, v.coerceIn(0.55f, 1f)), bl = NormalizedPoint(quad.bl.x, v.coerceIn(0.55f, 1f))) })
         Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
           OutlinedButton(onClick = { current()?.let { pages = pages.mapIndexed { i, b -> if (i == pageIdx) Core.rotate(b, -90f) else b } } }) { Text("Rotate left") }
           OutlinedButton(onClick = { current()?.let { pages = pages.mapIndexed { i, b -> if (i == pageIdx) Core.rotate(b, 90f) else b } } }) { Text("Rotate right") }
         }
       }
       EditorWindow.FILTERS -> {
         Text("Filters", color = t.ink, fontWeight = FontWeight.Bold)
         EnhanceMode.entries.forEach { m -> OutlinedButton(onClick = { mode = m }, modifier = Modifier.fillMaxWidth()) {
           Text((if (m == mode) "✓ " else "") + m.name.replace('_', ' ')) } }
         Text("Brightness ${(adj.brightness * 100).toInt()}", color = t.inkSoft); Slider(adj.brightness, { adj = adj.copy(brightness = it) }, valueRange = -1f..1f)
         Text("Contrast ${(adj.contrast * 100).toInt()}", color = t.inkSoft); Slider(adj.contrast, { adj = adj.copy(contrast = it) }, valueRange = -1f..1f)
       }
       EditorWindow.SIGN -> {
         Text("Sign — draw with your finger", color = t.ink, fontWeight = FontWeight.Bold)
         DrawPad(t) { signStrokes = it }
         OutlinedButton(onClick = { signStrokes = emptyList() }) { Text("Clear signature") }
       }
       EditorWindow.WATERMARK -> {
         Text("Watermark / stamp text", color = t.ink, fontWeight = FontWeight.Bold)
         OutlinedTextField(watermark, { watermark = it }, label = { Text("e.g. CONFIDENTIAL") }, modifier = Modifier.fillMaxWidth())
       }
       EditorWindow.ANNOTATE -> {
         Text("Annotate — draw on the pad, it is flattened onto the page", color = t.ink, fontWeight = FontWeight.Bold)
         DrawPad(t) { strokes = it }
         OutlinedButton(onClick = { strokes = emptyList() }) { Text("Clear annotations") }
       }
       EditorWindow.PAGES -> {
         Text("Pages: ${pages.size}. Tap a thumbnail above to switch.", color = t.ink)
         if (pages.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
           OutlinedButton(onClick = { if (pageIdx > 0) { pages = FeatureLogic.movePage(pages, pageIdx, pageIdx - 1); pageIdx-- } }) { Text("Move earlier") }
           OutlinedButton(onClick = { if (pageIdx < pages.lastIndex) { pages = FeatureLogic.movePage(pages, pageIdx, pageIdx + 1); pageIdx++ } }) { Text("Move later") }
         }
       }
     }
     Spacer(Modifier.height(14.dp)); Text("Export", color = t.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
     val exports = listOf("Save PDF (all pages)", "Save JPG", "Extract Text (OCR)", "Excel (.xlsx)", "PPT (.pptx)", "ID Photo", "Long Image", "QR / Barcode")
     exports.forEach { name -> Button(onClick = {
       when (name) {
         "Save PDF (all pages)" -> bg("Saving PDF") { val all = pages.mapIndexed { i, b -> if (i == pageIdx) processed()!! else b }
           "PDF saved (${all.size} pages): ${Core.imagesToPdf(ctx, all).name}" }
         "Save JPG" -> bg("Saving JPG") { "JPG saved: ${Core.saveJpg(ctx, processed() ?: throw IllegalStateException("No page")).name}" }
         "Extract Text (OCR)" -> runOcr { toast(if (it.isBlank()) "No text found" else "Text extracted below") }
         "Excel (.xlsx)" -> runOcr { txt -> bg("Making Excel") { "Excel saved: ${Core.writeXlsx(ctx, txt.lines().ifEmpty { listOf("") }.map { it.split(Regex("\\s{2,}|\\t")).map { c -> c.trim() } }).name}" } }
         "PPT (.pptx)" -> runOcr { txt -> bg("Making PPT") { "PPT saved: ${Core.writePptx(ctx, "Scanned slide", txt.lines(), processed()).name}" } }
         "ID Photo" -> bg("Making ID photo") { "ID photo + print sheet saved: ${Core.idPhoto(ctx, processed() ?: throw IllegalStateException("No page"), 35f, 45f).name}" }
         "Long Image" -> bg("Making long image") { "Long image saved: ${Core.longImage(ctx, pages).name}" }
         "QR / Barcode" -> { val b = processed(); if (b != null) BarcodeScanning.getClient().process(InputImage.fromBitmap(b, 0))
           .addOnSuccessListener { r -> toast(if (r.isEmpty()) "No QR/barcode found" else r.joinToString { it.rawValue ?: "" }) }
           .addOnFailureListener { toast("QR failed: ${it.message}") } }
       } }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Text(name) } }
     if (ocrText.isNotBlank()) { Spacer(Modifier.height(10.dp)); Text("Extracted text", color = t.ink, fontWeight = FontWeight.Bold)
       OutlinedTextField(ocrText, { ocrText = it }, modifier = Modifier.fillMaxWidth().height(180.dp)) }
    } } }
  return
 }

 EditorTheme(themeId) { val t = theme()
  Column(Modifier.fillMaxSize().background(t.desk).padding(16.dp)) {
   Text("Scanner", color = t.ink, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
   Text(status, color = t.inkSoft, fontSize = 13.sp); Spacer(Modifier.height(10.dp))
   Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
     EditorThemeId.entries.forEach { id -> FilterChip(id == themeId, { themeId = id }, label = { Text(id.label) }) } }
   Spacer(Modifier.height(12.dp)); Text("Tools", color = t.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
   val tools = listOf("Scan", "ID Cards", "Extract Text", "ID Photo", "Formula", "Translate", "Book", "Slides", "Whiteboard",
     "Import Image", "Import PDF", "PDF to Image", "Merge PDF", "Split PDF", "Excel", "PPT", "Long Image", "QR Code",
     "Sign", "Watermark", "Erase", "Restore", "Print", "Lock")
   LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
     modifier = Modifier.height(300.dp)) { items(tools) { name ->
       Box(Modifier.height(64.dp).clip(RoundedCornerShape(12.dp)).background(t.panel).clickable { tool(name) }.padding(10.dp)) {
         Text(name, color = t.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp) } } }
   Spacer(Modifier.height(12.dp)); Text("Documents (${docs.size}) — tap to share, long-press deletes", color = t.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
   if (docs.isEmpty()) Text("No documents yet. Scan or import to create your first PDF.", color = t.inkSoft)
   LazyColumn(Modifier.weight(1f)) { items(docs) { f ->
     Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(t.panel)
       .combinedClickable(onClick = { share(ctx, f) }, onLongClick = { f.delete(); refresh++; toast("Deleted ${f.name}") }).padding(12.dp),
       verticalAlignment = Alignment.CenterVertically) {
       Column(Modifier.weight(1f)) { Text(f.name, color = t.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
         Text("${f.extension.uppercase()} · ${f.length() / 1024} KB", color = t.inkSoft, fontSize = 12.sp) }
       Text("Share", color = t.accent, fontWeight = FontWeight.Bold) } } }
   Button(onClick = { camera.launch(null) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Scan document", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
  } }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun DrawPad(t: EditorTokens, onChange: (List<List<Pair<Float, Float>>>) -> Unit) {
 var strokes by remember { mutableStateOf<List<List<Pair<Float, Float>>>>(emptyList()) }
 var cur by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
 Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)).background(t.page)
   .pointerInput(Unit) { detectDragGestures(
     onDragStart = { o -> cur = listOf(o.x / size.width to o.y / size.height) },
     onDrag = { change, _ -> cur = cur + (change.position.x / size.width to change.position.y / size.height) },
     onDragEnd = { if (cur.size > 1) { strokes = strokes + listOf(cur); onChange(strokes) }; cur = emptyList() }) }) {
   Canvas(Modifier.fillMaxSize()) { (strokes + listOf(cur)).forEach { s -> for (i in 1 until s.size)
     drawLine(Color(0xFF2F6FED), Offset(s[i - 1].first * size.width, s[i - 1].second * size.height),
       Offset(s[i].first * size.width, s[i].second * size.height), strokeWidth = 5f) } }
 }
}
