package app.scanner
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.scanner.editor.v2.*
class MainActivity : ComponentActivity() {
 override fun onCreate(b: Bundle?) { super.onCreate(b); setContent { App() } }
}
@Composable fun App() {
 var themeId by remember { mutableStateOf(EditorThemeId.CARBON_LIME) }
 var screen by remember { mutableStateOf("home") }
 var window by remember { mutableStateOf(EditorWindow.CROP) }
 if (screen == "editor") {
  EditorShell("Document 1", false, window, themeId, { window = it }, { themeId = it }, { screen = "home" }, { screen = "home" }) { w ->
   EditorTheme(themeId) { val t = theme()
    Column(Modifier.fillMaxSize().background(t.desk).padding(16.dp)) {
     Text(w.label, color = t.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
     Spacer(Modifier.height(8.dp))
     Text("Editor window wired. Core engine integration in progress.", color = t.inkSoft)
    } } }
  return
 }
 EditorTheme(themeId) { val t = theme()
  Column(Modifier.fillMaxSize().background(t.desk).padding(16.dp)) {
   Text("Scanner", color = t.ink, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
   Text("Documents", color = t.inkSoft)
   Spacer(Modifier.height(16.dp))
   Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    EditorThemeId.entries.forEach { id ->
     Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (id==themeId) t.accent else t.panel)
      .clickable { themeId = id }.padding(horizontal = 12.dp, vertical = 8.dp)) {
      Text(id.label, color = if (id==themeId) t.onAccent else t.ink, fontSize = 12.sp) } } }
   Spacer(Modifier.height(16.dp))
   val tools = listOf("Scan","ID Cards","Extract Text","ID Photo","Formula","Translate","Book","Slides","Whiteboard","Import","Merge PDF","Split PDF","Excel","PPT","Long Image","QR Code","Sign","Watermark","Erase","Restore","Print","Lock","Stamp","Widgets")
   LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    items(tools) { name ->
     Box(Modifier.height(72.dp).clip(RoundedCornerShape(12.dp)).background(t.panel)
      .clickable { screen = "editor" }.padding(12.dp)) {
      Text(name, color = t.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp) } } } } }
}
// Real core: image import -> crop/filter -> PDF; PDF -> image. Wired in v0.2 iteration.
