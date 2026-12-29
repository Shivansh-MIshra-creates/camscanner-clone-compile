
package app.scanner
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.scanner.editor.v2.*
import java.io.File
import java.io.FileOutputStream
class MainActivity : ComponentActivity() {
 override fun onCreate(b: Bundle?) { super.onCreate(b); setContent { App() } }
}
fun savePdf(ctx: android.content.Context, bmp: Bitmap): File {
 val doc = PdfDocument(); val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
 val dst = android.graphics.RectF(24f, 24f, 571f, 818f); page.canvas.drawBitmap(bmp, null, dst, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
 doc.finishPage(page); val f = File(ctx.getExternalFilesDir(null), "scan.pdf")
 FileOutputStream(f).use { doc.writeTo(it) }; doc.close(); return f
}
fun pdfToImage(ctx: android.content.Context, pdf: File): File {
 val fd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
 val r = PdfRenderer(fd); val p = r.openPage(0)
 val bmp = Bitmap.createBitmap(p.width * 2, p.height * 2, Bitmap.Config.ARGB_8888)
 bmp.eraseColor(android.graphics.Color.WHITE); p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
 p.close(); r.close(); fd.close()
 val f = File(ctx.getExternalFilesDir(null), "pdf-page.png")
 FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }; return f
}
@Composable fun App() {
 val ctx = LocalContext.current
 var themeId by remember { mutableStateOf(EditorThemeId.CARBON_LIME) }
 var screen by remember { mutableStateOf("home") }
 var window by remember { mutableStateOf(EditorWindow.CROP) }
 var bmp by remember { mutableStateOf<Bitmap?>(null) }
 var status by remember { mutableStateOf("Ready") }
 var bright by remember { mutableFloatStateOf(0f) }
 var crop by remember { mutableFloatStateOf(0.9f) }
 val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
  if (uri != null) { bmp = MediaStore.Images.Media.getBitmap(ctx.contentResolver, uri); status = "Imported ${bmp!!.width}x${bmp!!.height}"; screen = "editor" } }
 val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b ->
  if (b != null) { bmp = b; status = "Camera captured"; screen = "editor" } }
 if (screen == "editor") {
  EditorShell("Document 1", false, window, themeId, { window = it }, { themeId = it }, { screen = "home" }, { screen = "home" }) { w ->
   EditorTheme(themeId) { val t = theme()
    Column(Modifier.fillMaxSize().background(t.desk).padding(16.dp).verticalScroll(rememberScrollState())) {
     Text(w.label, color = t.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
     Text(status, color = t.accent)
     bmp?.let { b ->
      val m = androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(1f,0f,0f,0f,bright, 0f,1f,0f,0f,bright, 0f,0f,1f,0f,bright, 0f,0f,0f,1f,0f))
      Image(b.asImageBitmap(), null, Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(12.dp))
       .pointerInput(Unit) { detectDragGestures { _, d -> crop = (crop + d.x / 2000f).coerceIn(0.5f, 1f) } },
       contentScale = ContentScale.Crop, colorFilter = ColorFilter.colorMatrix(m))
      Text("Crop ${(crop*100).toInt()}%  Brightness ${bright.toInt()}", color = t.inkSoft)
      Slider(crop, { crop = it }, valueRange = 0.5f..1f)
      Slider(bright, { bright = it }, valueRange = -80f..80f)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
       Button(onClick = {
        val cw = (b.width * crop).toInt(); val ch = (b.height * crop).toInt()
        val cropped = Bitmap.createBitmap(b, (b.width-cw)/2, (b.height-ch)/2, cw, ch)
        val f = savePdf(ctx, cropped); status = "PDF saved ${f.length()} bytes"
       }) { Text("Image to PDF") }
       Button(onClick = {
        val pdf = File(ctx.getExternalFilesDir(null), "scan.pdf")
        if (pdf.exists()) { val f = pdfToImage(ctx, pdf); status = "PDF to image ${f.length()} bytes" }
        else status = "Create PDF first"
       }) { Text("PDF to Image") }
      }
     } ?: Text("Import or capture a document first.", color = t.inkSoft)
    } } }
  return
 }
 EditorTheme(themeId) { val t = theme()
  Column(Modifier.fillMaxSize().background(t.desk).padding(16.dp)) {
   Text("Scanner", color = t.ink, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
   Text(status, color = t.inkSoft)
   Spacer(Modifier.height(12.dp))
   Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    EditorThemeId.entries.forEach { id ->
     Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (id==themeId) t.accent else t.panel)
      .clickable { themeId = id }.padding(horizontal = 12.dp, vertical = 8.dp)) {
      Text(id.label, color = if (id==themeId) t.onAccent else t.ink, fontSize = 12.sp) } } }
   Spacer(Modifier.height(12.dp))
   Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(onClick = { camera.launch(null) }) { Text("Camera Scan") }
    Button(onClick = { pick.launch("image/*") }) { Text("Import Image") }
   }
   Spacer(Modifier.height(12.dp))
   val tools = listOf("Scan","ID Cards","Extract Text","ID Photo","Formula","Translate","Book","Slides","Whiteboard","Import","Merge PDF","Split PDF","Excel","PPT","Long Image","QR Code","Sign","Watermark","Erase","Restore","Print","Lock","Stamp","Widgets")
   LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items(tools) { name ->
     Box(Modifier.height(72.dp).clip(RoundedCornerShape(12.dp)).background(t.panel)
      .clickable { status = name; screen = "editor" }.padding(12.dp)) {
      Text(name, color = t.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp) } } } } }
}
