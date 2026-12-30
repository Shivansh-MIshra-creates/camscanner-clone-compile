package app.scanner

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.scanner.editor.v2.EditorTokens
import app.scanner.editor.v2.EditorTypography
import app.scanner.editor.v2.HapticKind
import app.scanner.editor.v2.hapticPerformer
import java.io.File

// Tool + Batch screens extracted from App (Kotlin MethodTooLarge,
// CI 52742091135: MainActivityKt$App$4$3.invoke). Body moved verbatim
// from MainActivity.kt; behaviour/labels unchanged. State hoisted via
// explicit MutableState params (same pattern as CameraCropEditor);
// image pickers passed as callbacks.
@Composable
fun ToolBatchScreens(
    t: EditorTokens, headlineFont: FontFamily, ctx: Context,
    screenState: MutableState<String>,
    toolState: MutableState<String>,
    bmpState: MutableState<Bitmap?>,
    originalBmpState: MutableState<Bitmap?>,
    batchPagesState: MutableState<List<Bitmap>>,
    batchSelState: MutableIntState,
    batchReplaceState: MutableState<Boolean>,
    batchConfirmCancelState: MutableState<Boolean>,
    statusState: MutableState<String>,
    ocrTextState: MutableState<String>,
    lastFileState: MutableState<File?>,
    lastPdfState: MutableState<File?>,
    docsTickState: MutableIntState,
    pickBatchImage: () -> Unit,
    pickImage: () -> Unit
) {
    var screen by screenState
    val tool by toolState
    var bmp by bmpState
    val originalBmp by originalBmpState
    var batchPages by batchPagesState
    var batchSel by batchSelState
    var batchReplace by batchReplaceState
    var batchConfirmCancel by batchConfirmCancelState
    var status by statusState
    val ocrText by ocrTextState
    var lastFile by lastFileState
    var lastPdf by lastPdfState
    var docsTick by docsTickState
    val haptic = hapticPerformer()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).semantics { contentDescription = "Back" }
                .clickable { screen = "home" }, Alignment.Center) {
                Icon(Icons.Outlined.ArrowBack, "Back", tint = t.ink, modifier = Modifier.size(24.dp))
            }
            Text(if (screen == "batch") "Batch Scan" else tool, color = t.ink,
                fontSize = EditorTypography.headline, fontWeight = FontWeight.Bold, fontFamily = headlineFont)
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
            if (primary) Button(onClick = { haptic(HapticKind.ToolTap); act() }, Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = t.accentFill, contentColor = t.onAccentFill)) {
                Text(label, fontWeight = FontWeight.SemiBold)
            } else OutlinedButton(onClick = { haptic(HapticKind.ToolTap); act() }, Modifier.fillMaxWidth().height(52.dp),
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
                    Text(text, color = t.ink, fontSize = EditorTypography.body)
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        if (screen == "batch") {
            Text("Add pages in order, retake or remove any page, then export one PDF. " +
                "Pages are saved on this device as you go and recovered after a restart; " +
                "export order follows the page order below. Originals are retained.",
                color = t.inkSoft, fontSize = EditorTypography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Text("Batch: " + Engines.plural(batchPages.size, "page"), color = t.ink,
                fontSize = EditorTypography.bodyLarge, fontWeight = FontWeight.Bold)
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
                                fontSize = EditorTypography.label, fontWeight = FontWeight.Bold)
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
                        status = "Page removed. Batch: " + Engines.plural(batchPages.size, "page")
                    }) { Text("Remove page", color = t.danger, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(6.dp))
            }
            ToolBtn("Import page", false) { batchReplace = false; pickBatchImage() }
            if (batchPages.isNotEmpty()) {
                ToolBtn("Retake page ${batchSel + 1}", false) {
                    batchReplace = true; pickBatchImage()
                }
                ToolBtn("Export batch PDF") {
                    val pagesCopy = batchPages
                    bg({ val f = Core.imagesToPdf(ctx, pagesCopy, "Batch-${Core.stamp()}.pdf")
                        mainHandler.post { lastFile = f; lastPdf = f; docsTick++ }
                        "Batch PDF saved (" + Engines.plural(pagesCopy.size, "page") + ")" }) { haptic(HapticKind.ExportSuccess); status = it }
                }
                if (!batchConfirmCancel) {
                    ToolBtn("Cancel batch", false) { batchConfirmCancel = true }
                } else {
                    Text("Cancel this batch? " + Engines.plural(batchPages.size, "saved page") + " will be " +
                        "removed from this device. Originals you imported from are retained.",
                        color = t.inkSoft, fontSize = EditorTypography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    ToolBtn("Confirm cancel batch") {
                        haptic(HapticKind.DeleteConfirm)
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
                    else "Lock " + Engines.displayTitle(src.name) + " with a password. Reopening asks for it.",
                    color = t.inkSoft, fontSize = EditorTypography.bodySmall)
                Spacer(Modifier.height(12.dp))
                ToolField("PDF password", password) { password = it }
                ToolBtn("Lock this PDF") {
                    if (src == null) out = "No PDF yet."
                    else bg({ val f = Engines.lockPdf(ctx, src, password)
                        val enc = Engines.pdfIsEncrypted(ctx, f)
                        mainHandler.post { lastFile = f; docsTick++ }
                        "Locked PDF saved: " + Engines.displayTitle(f.name) + " (encrypted=$enc)" }) { out = it; status = it }
                }
                ToolBtn("Verify unlock") {
                    val locked = Core.dir(ctx).listFiles()
                        ?.filter { it.name.contains("-locked") }
                        ?.maxByOrNull { it.lastModified() }
                    if (locked == null) out = "Lock a PDF first."
                    else bg({ val n = Engines.verifyLockedPdf(ctx, locked, password)
                        "Unlock verified: " + Engines.displayTitle(locked.name) + " opens with password (" + Engines.plural(n, "page") + ")" }) {
                        out = if (it.startsWith("Unlock")) it
                            else "Unlock failed: wrong password."; status = out }
                }
                OutText(out)
            }
            "Translate" -> {
                var input by remember { mutableStateOf(
                    ocrText.ifBlank { "Hello world document page one" }) }
                var out by remember { mutableStateOf("") }
                Text("English to Hindi, offline word-by-word dictionary on this phone. " +
                    "Not sentence translation. " +
                    "Extract Text first to translate a scanned page.",
                    color = t.inkSoft, fontSize = EditorTypography.bodySmall)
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
                    color = t.inkSoft, fontSize = EditorTypography.bodySmall)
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
                var redoStack by remember { mutableStateOf<List<Bitmap?>>(emptyList()) }
                val cur = bmp
                if (cur == null) {
                    Text("Import a page first, then erase marks from it.",
                        color = t.inkSoft, fontSize = EditorTypography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    ToolBtn("Import page") { pickImage() }
                } else {
                    Text(if (tool == "Erase")
                        "Drag on the Before page to select the marks, adjust the region " +
                        "size, then erase. No selection erases the centre band. " +
                        "Text outside the region is kept."
                        else "Restore brings back the original page before edits.",
                        color = t.inkSoft, fontSize = EditorTypography.bodySmall)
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
                            color = t.inkSoft, fontSize = EditorTypography.labelLarge)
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
                            undoStack = undoStack + erased; redoStack = emptyList()
                            bg({ val e = Engines.smartErase(src, rect.fx, rect.fy, rect.fw, rect.fh)
                                mainHandler.post { erased = e }
                                "Marks erased" }) { out = it; status = it }
                        }
                        if (undoStack.isNotEmpty()) ToolBtn("Undo erase", false) {
                            redoStack = redoStack + erased
                            erased = undoStack.last()
                            undoStack = undoStack.dropLast(1)
                            out = "Erase undone"; status = out
                        }
                        if (redoStack.isNotEmpty()) ToolBtn("Redo erase", false) {
                            undoStack = undoStack + erased
                            erased = redoStack.last()
                            redoStack = redoStack.dropLast(1)
                            out = "Erase redone"; status = out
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
                    color = t.inkSoft, fontSize = EditorTypography.bodySmall)
                Spacer(Modifier.height(14.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(t.panel).border(2.dp, t.accent, RoundedCornerShape(20.dp))
                    .padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.PhotoCamera, "Scan document", tint = t.accent, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Scan document", color = t.ink, fontSize = EditorTypography.bodyLarge,
                            fontWeight = FontWeight.Bold)
                    }
                    Text("2x1 widget preview", color = t.inkSoft, fontSize = EditorTypography.label)
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(t.panel).border(2.dp, t.accent, RoundedCornerShape(20.dp))
                    .padding(16.dp)) {
                    Text("Scanner", color = t.ink, fontSize = EditorTypography.bodyLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceAround) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.PhotoCamera, "Scan", tint = t.accent, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(6.dp)); Text("Scan", color = t.ink) }; Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Folder, "Files", tint = t.accent, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(6.dp)); Text("Files", color = t.ink) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceAround) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Handyman, "Tools", tint = t.accent, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(6.dp)); Text("Tools", color = t.ink) }; Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Layers, "Batch", tint = t.accent, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(6.dp)); Text("Batch", color = t.ink) }
                    }
                    Text("2x2 widget preview", color = t.inkSoft, fontSize = EditorTypography.label)
                }
                Spacer(Modifier.height(14.dp))
                ToolBtn("Add widget") {
                    val mgr = android.appwidget.AppWidgetManager.getInstance(ctx)
                    val ok = if (mgr.isRequestPinAppWidgetSupported) {
                        mgr.requestPinAppWidget(
                            android.content.ComponentName(ctx, ScannerWidget2x2::class.java),
                            null, null)
                    } else false
                    out = if (ok) "Widget pin requested: confirm on your home screen."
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
