package app.scanner
import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min

object Core {
 fun dir(ctx: Context) = File(ctx.filesDir, "docs").apply { mkdirs() }
 fun safeName(name: String): String {
   val base = File(name).name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.')
   return base.ifBlank { "file" }.take(80)
 }
 fun safeFile(ctx: Context, name: String): File {
   val f = File(dir(ctx), safeName(name))
   require(f.canonicalPath.startsWith(dir(ctx).canonicalPath + File.separator)) { "Bad file name" }
   return f
 }
 fun stamp() = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
 fun load(ctx: Context, uri: Uri): Bitmap {
   val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
   (ctx.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")).use {
     BitmapFactory.decodeStream(it, null, bounds) }
   if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Not a readable image")
   var sample = 1
   while (bounds.outWidth / sample > 4800 || bounds.outHeight / sample > 4800) sample *= 2
   val opts = BitmapFactory.Options().apply { inSampleSize = sample }
   val bmp = (ctx.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file"))
     .use { BitmapFactory.decodeStream(it, null, opts) } ?: throw IOException("Not a readable image")
   return scaleDown(bmp, 2400)
 }
 fun scaleDown(b: Bitmap, maxDim: Int): Bitmap {
   val m = max(b.width, b.height); if (m <= maxDim) return b
   val s = maxDim.toFloat() / m
   return Bitmap.createScaledBitmap(b, (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1), true)
 }
 fun rotate(b: Bitmap, deg: Float): Bitmap {
   val m = Matrix().apply { postRotate(deg) }
   return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
 }
 fun cropInset(b: Bitmap, inset: Float): Bitmap {
   val x = (b.width * inset).toInt(); val y = (b.height * inset).toInt()
   val w = (b.width - 2 * x).coerceAtLeast(10); val h = (b.height - 2 * y).coerceAtLeast(10)
   return Bitmap.createBitmap(b, x.coerceAtMost(b.width - 10), y.coerceAtMost(b.height - 10), min(w, b.width - x), min(h, b.height - y))
 }
 fun cropQuad(b: Bitmap, tlx: Float, tly: Float, brx: Float, bry: Float): Bitmap {
   val x = (b.width * min(tlx, brx)).toInt().coerceIn(0, b.width - 10)
   val y = (b.height * min(tly, bry)).toInt().coerceIn(0, b.height - 10)
   val w = (b.width * kotlin.math.abs(brx - tlx)).toInt().coerceIn(10, b.width - x)
   val h = (b.height * kotlin.math.abs(bry - tly)).toInt().coerceIn(10, b.height - y)
   return Bitmap.createBitmap(b, x, y, w, h)
 }
 // Perspective warp: quad corners (fractions) -> rectangle, CamScanner Next.
 fun warpQuad(b: Bitmap, pts: List<Pair<Float, Float>>): Bitmap {
   val src = floatArrayOf(
     pts[0].first * b.width, pts[0].second * b.height,
     pts[1].first * b.width, pts[1].second * b.height,
     pts[2].first * b.width, pts[2].second * b.height,
     pts[3].first * b.width, pts[3].second * b.height)
   fun dist(a: Int, c: Int): Float {
     val dx = src[a * 2] - src[c * 2]; val dy = src[a * 2 + 1] - src[c * 2 + 1]
     return kotlin.math.hypot(dx, dy)
   }
   val w = max(dist(0, 1), dist(3, 2)).toInt().coerceIn(10, b.width)
   val h = max(dist(0, 3), dist(1, 2)).toInt().coerceIn(10, b.height)
   val dst = floatArrayOf(0f, 0f, w.toFloat(), 0f, w.toFloat(), h.toFloat(), 0f, h.toFloat())
   val m = Matrix(); m.setPolyToPoly(src, 0, dst, 0, 4)
   val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
   val canvas = android.graphics.Canvas(out)
   canvas.drawBitmap(b, m, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG))
   return out
 }
 fun filter(b: Bitmap, mode: String, brightness: Float = 0f, contrast: Float = 0f): Bitmap {
   val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
   val c = Canvas(out); val p = Paint()
   val cm = when (mode) {
     "Grayscale" -> ColorMatrix().apply { setSaturation(0f) }
     "Magic" -> ColorMatrix(floatArrayOf(1.25f,0f,0f,0f,10f, 0f,1.25f,0f,0f,10f, 0f,0f,1.25f,0f,10f, 0f,0f,0f,1f,0f))
     "Lighten" -> ColorMatrix(floatArrayOf(1.1f,0f,0f,0f,35f, 0f,1.1f,0f,0f,35f, 0f,0f,1.1f,0f,35f, 0f,0f,0f,1f,0f))
     else -> ColorMatrix()
   }
   if (brightness != 0f || contrast != 0f) {
     val s = 1f + contrast; val t = brightness * 80f + (1f - s) * 128f
     cm.postConcat(ColorMatrix(floatArrayOf(s,0f,0f,0f,t, 0f,s,0f,0f,t, 0f,0f,s,0f,t, 0f,0f,0f,1f,0f)))
   }
   p.colorFilter = ColorMatrixColorFilter(cm); c.drawBitmap(b, 0f, 0f, p)
   if (mode == "B/W") {
     val px = IntArray(out.width * out.height); out.getPixels(px, 0, out.width, 0, 0, out.width, out.height)
     for (i in px.indices) { val v = px[i]; val g = (Color.red(v) * 0.299 + Color.green(v) * 0.587 + Color.blue(v) * 0.114); px[i] = if (g > 160) Color.WHITE else Color.BLACK }
     out.setPixels(px, 0, out.width, 0, 0, out.width, out.height)
   }
   return out
 }
 fun watermark(b: Bitmap, text: String): Bitmap {
   if (text.isBlank()) return b
   val out = b.copy(Bitmap.Config.ARGB_8888, true); val c = Canvas(out)
   val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 200, 30, 30); textSize = max(28f, b.width / 14f); typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
   c.save(); c.rotate(-30f, b.width / 2f, b.height / 2f); c.drawText(text, b.width / 2f, b.height / 2f, p); c.restore(); return out
 }
 fun drawStrokes(b: Bitmap, strokes: List<List<Pair<Float, Float>>>, color: Int = Color.RED, widthFrac: Float = 0.006f): Bitmap {
   if (strokes.isEmpty()) return b
   val out = b.copy(Bitmap.Config.ARGB_8888, true); val c = Canvas(out)
   val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = max(3f, b.width * widthFrac); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
   for (s in strokes) { if (s.size < 2) continue; val path = Path(); path.moveTo(s[0].first * b.width, s[0].second * b.height); for (pt in s.drop(1)) path.lineTo(pt.first * b.width, pt.second * b.height); c.drawPath(path, p) }
   return out
 }
 fun saveJpg(ctx: Context, b: Bitmap, name: String = "Scan-${stamp()}.jpg"): File {
   val f = safeFile(ctx, name); FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; return f
 }
 fun savePng(ctx: Context, b: Bitmap, name: String): File {
   val f = safeFile(ctx, name); FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; return f
 }
 fun imagesToPdf(ctx: Context, pages: List<Bitmap>, name: String = "Scan-${stamp()}.pdf"): File {
   require(pages.isNotEmpty()) { "No pages" }
   val doc = PdfDocument()
   pages.forEachIndexed { i, b ->
     val pw = 595; val ph = max(200, (595f * b.height / b.width).toInt())
     val page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, i + 1).create())
     page.canvas.drawColor(Color.WHITE)
     page.canvas.drawBitmap(b, null, Rect(0, 0, pw, ph), Paint(Paint.FILTER_BITMAP_FLAG))
     doc.finishPage(page)
   }
   val f = safeFile(ctx, name); FileOutputStream(f).use { doc.writeTo(it) }; doc.close(); return f
 }
 fun pdfToImages(ctx: Context, pdf: File, dpi: Int = 180): List<File> {
   val fd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
   PdfRenderer(fd).use { r ->
     require(r.pageCount in 1..200) { "PDF must have 1-200 pages" }
     return (0 until r.pageCount).map { i ->
       r.openPage(i).use { page ->
         val w = max(100, page.width * dpi / 72); val h = max(100, page.height * dpi / 72)
         val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); bmp.eraseColor(Color.WHITE)
         page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
         saveJpg(ctx, bmp, "${pdf.nameWithoutExtension}-p${i + 1}.jpg")
       }
     }
   }
 }
 fun pdfPageBitmaps(pdf: File, dpi: Int = 150): List<Bitmap> {
   val fd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
   PdfRenderer(fd).use { r -> require(r.pageCount in 1..200) { "PDF must have 1-200 pages" }; return (0 until r.pageCount).map { i -> r.openPage(i).use { page ->
     val bmp = Bitmap.createBitmap(max(100, page.width * dpi / 72), max(100, page.height * dpi / 72), Bitmap.Config.ARGB_8888)
     bmp.eraseColor(Color.WHITE); page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); bmp } } }
 }
 fun mergePdfs(ctx: Context, pdfs: List<File>): File {
   val pages = pdfs.flatMap { pdfPageBitmaps(it) }; require(pages.isNotEmpty()) { "No pages to merge" }
   return imagesToPdf(ctx, pages, "Merged-${stamp()}.pdf")
 }
 fun splitPdf(ctx: Context, pdf: File): List<File> =
   pdfPageBitmaps(pdf).mapIndexed { i, b -> imagesToPdf(ctx, listOf(b), "${pdf.nameWithoutExtension}-part${i + 1}.pdf") }
 fun longImage(ctx: Context, pages: List<Bitmap>): File {
   require(pages.isNotEmpty()); val w = pages.maxOf { it.width }; val h = pages.sumOf { (it.height.toFloat() * w / it.width).toInt() }
   val out = Bitmap.createBitmap(w, h.coerceAtMost(30000), Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(Color.WHITE); var y = 0
   for (b in pages) { val nh = (b.height.toFloat() * w / b.width).toInt(); if (y + nh > out.height) break; c.drawBitmap(b, null, Rect(0, y, w, y + nh), Paint(Paint.FILTER_BITMAP_FLAG)); y += nh }
   return saveJpg(ctx, out, "LongImage-${stamp()}.jpg")
 }
 fun idPhoto(ctx: Context, b: Bitmap, wMm: Float, hMm: Float): File {
   val target = wMm / hMm; val cur = b.width.toFloat() / b.height
   val cropped = if (cur > target) { val w = (b.height * target).toInt(); Bitmap.createBitmap(b, (b.width - w) / 2, 0, w, b.height) }
     else { val h = (b.width / target).toInt(); Bitmap.createBitmap(b, 0, 0, b.width, h.coerceAtMost(b.height)) }
   val px = Bitmap.createScaledBitmap(cropped, (wMm / 25.4f * 300).toInt(), (hMm / 25.4f * 300).toInt(), true)
   // 4x6 sheet with copies
   val sheet = Bitmap.createBitmap(1800, 1200, Bitmap.Config.ARGB_8888); val c = Canvas(sheet); c.drawColor(Color.WHITE)
   var x = 40; var y = 40
   while (y + px.height < 1200) { while (x + px.width < 1800) { c.drawBitmap(px, x.toFloat(), y.toFloat(), null); x += px.width + 30 }; x = 40; y += px.height + 30 }
   saveJpg(ctx, sheet, "IDPhotoSheet-${stamp()}.jpg")
   return saveJpg(ctx, px, "IDPhoto-${stamp()}.jpg")
 }
 private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
 fun xlsxBytes(rows: List<List<String>>): ByteArray {
   val bos = ByteArrayOutputStream()
   ZipOutputStream(bos).use { z ->
     fun entry(n: String, body: String) { z.putNextEntry(ZipEntry(n)); z.write(body.toByteArray()); z.closeEntry() }
     entry("[Content_Types].xml", """<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""")
     entry("_rels/.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
     entry("xl/workbook.xml", """<?xml version="1.0"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Scan" sheetId="1" r:id="rId1"/></sheets></workbook>""")
     entry("xl/_rels/workbook.xml.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""")
     val sb = StringBuilder("""<?xml version="1.0"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
     rows.forEachIndexed { ri, row -> sb.append("<row r=\"${ri + 1}\">")
       row.forEachIndexed { ci, cell -> var n = ci; var col = ""; do { col = ('A' + n % 26).toString() + col; n = n / 26 - 1 } while (n >= 0); sb.append("<c r=\"$col${ri + 1}\" t=\"inlineStr\"><is><t>${esc(cell)}</t></is></c>") }
       sb.append("</row>") }
     sb.append("</sheetData></worksheet>"); entry("xl/worksheets/sheet1.xml", sb.toString())
   }; return bos.toByteArray()
 }
 fun writeXlsx(ctx: Context, rows: List<List<String>>, name: String = "Table-${stamp()}.xlsx"): File {
   val f = safeFile(ctx, name); f.writeBytes(xlsxBytes(rows)); return f
 }
 fun pptxBytes(title: String, lines: List<String>, imgBytes: ByteArray?): ByteArray {
   val bos = ByteArrayOutputStream()
   ZipOutputStream(bos).use { z ->
     fun entry(n: String, body: ByteArray) { z.putNextEntry(ZipEntry(n)); z.write(body); z.closeEntry() }
     fun entry(n: String, body: String) = entry(n, body.toByteArray())
     entry("[Content_Types].xml", """<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="jpg" ContentType="image/jpeg"/><Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/><Override PartName="/ppt/slides/slide1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/><Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/><Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/><Override PartName="/ppt/theme/theme1.xml" ContentType="application/vnd.openxmlformats-officedocument.theme+xml"/></Types>""")
     entry("_rels/.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/></Relationships>""")
     entry("ppt/presentation.xml", """<?xml version="1.0"?><p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst><p:sldIdLst><p:sldId id="256" r:id="rId2"/></p:sldIdLst><p:sldSz cx="9144000" cy="5143500"/></p:presentation>""")
     entry("ppt/_rels/presentation.xml.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide1.xml"/></Relationships>""")
     val paras = (listOf(title) + lines.take(18)).joinToString("") { "<a:p><a:r><a:t>${esc(it)}</a:t></a:r></a:p>" }
     val pic = if (imgBytes != null) """<p:pic><p:nvPicPr><p:cNvPr id="3" name="Scan"/><p:cNvPicPr/><p:nvPr/></p:nvPicPr><p:blipFill><a:blip r:embed="rId2"/><a:stretch><a:fillRect/></a:stretch></p:blipFill><p:spPr><a:xfrm><a:off x="4572000" y="457200"/><a:ext cx="4114800" cy="4114800"/></a:xfrm><a:prstGeom prst="rect"/></p:spPr></p:pic>""" else ""
     entry("ppt/slides/slide1.xml", """<?xml version="1.0"?><p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/><p:sp><p:nvSpPr><p:cNvPr id="2" name="Text"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr><p:spPr><a:xfrm><a:off x="457200" y="457200"/><a:ext cx="4114800" cy="4114800"/></a:xfrm><a:prstGeom prst="rect"/></p:spPr><p:txBody><a:bodyPr/><a:lstStyle/>$paras</p:txBody></p:sp>$pic</p:spTree></p:cSld></p:sld>""")
     entry("ppt/slides/_rels/slide1.xml.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>${if (imgBytes != null) "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"../media/image1.jpg\"/>" else ""}</Relationships>""")
     if (imgBytes != null) entry("ppt/media/image1.jpg", imgBytes)
     entry("ppt/slideLayouts/slideLayout1.xml", """<?xml version="1.0"?><p:sldLayout xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><p:cSld name="Blank"><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld></p:sldLayout>""")
     entry("ppt/slideLayouts/_rels/slideLayout1.xml.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/></Relationships>""")
     entry("ppt/slideMasters/slideMaster1.xml", """<?xml version="1.0"?><p:sldMaster xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld><p:clrMap bg1="lt1" tx1="dk1" bg2="lt2" tx2="dk2" accent1="accent1" accent2="accent2" accent3="accent3" accent4="accent4" accent5="accent5" accent6="accent6" hlink="hlink" folHlink="folHlink"/><p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst></p:sldMaster>""")
     entry("ppt/slideMasters/_rels/slideMaster1.xml.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/theme" Target="../theme/theme1.xml"/></Relationships>""")
     entry("ppt/theme/theme1.xml", """<?xml version="1.0"?><a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" name="Office"><a:themeElements><a:clrScheme name="Office"><a:dk1><a:sysClr val="windowText" lastClr="000000"/></a:dk1><a:lt1><a:sysClr val="window" lastClr="FFFFFF"/></a:lt1><a:dk2><a:srgbClr val="44546A"/></a:dk2><a:lt2><a:srgbClr val="E7E6E6"/></a:lt2><a:accent1><a:srgbClr val="4472C4"/></a:accent1><a:accent2><a:srgbClr val="ED7D31"/></a:accent2><a:accent3><a:srgbClr val="A5A5A5"/></a:accent3><a:accent4><a:srgbClr val="FFC000"/></a:accent4><a:accent5><a:srgbClr val="5B9BD5"/></a:accent5><a:accent6><a:srgbClr val="70AD47"/></a:accent6><a:hlink><a:srgbClr val="0563C1"/></a:hlink><a:folHlink><a:srgbClr val="954F72"/></a:folHlink></a:clrScheme><a:fontScheme name="Office"><a:majorFont><a:latin typeface="Calibri"/></a:majorFont><a:minorFont><a:latin typeface="Calibri"/></a:minorFont></a:fontScheme><a:fmtScheme name="Office"><a:fillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:fillStyleLst><a:lnStyleLst><a:ln><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:ln></a:lnStyleLst><a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst><a:bgFillStyleLst><a:solidFill><a:schemeClr val="phClr"/></a:solidFill></a:bgFillStyleLst></a:fmtScheme></a:themeElements></a:theme>""")
   }; return bos.toByteArray()
 }
 fun writePptx(ctx: Context, title: String, lines: List<String>, image: Bitmap?, name: String = "Slides-${stamp()}.pptx"): File {
   val f = safeFile(ctx, name)
   val imgBytes = image?.let { val o = ByteArrayOutputStream(); scaleDown(it, 1280).compress(Bitmap.CompressFormat.JPEG, 85, o); o.toByteArray() }
   f.writeBytes(pptxBytes(title, lines, imgBytes)); return f
 }
 fun copyUriToFile(ctx: Context, uri: Uri, name: String): File {
   val f = safeFile(ctx, name)
   val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")
   input.use { i -> FileOutputStream(f).use { o ->
     val buf = ByteArray(64 * 1024); var total = 0L
     while (true) { val n = i.read(buf); if (n < 0) break; total += n
       require(total <= 50L * 1024 * 1024) { "File over 50 MB limit" }; o.write(buf, 0, n) } } }
   return f
 }
}
