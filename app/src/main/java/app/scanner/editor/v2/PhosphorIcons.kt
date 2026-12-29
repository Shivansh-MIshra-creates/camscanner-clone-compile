package app.scanner.editor.v2
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
/** Phosphor only (#188). Names are Phosphor regular-weight glyphs; host lane supplies
 *  painters from the Phosphor pack via LocalPhosphorPainter. No other icon set, no emoji. */
enum class PhosphorIcon(val glyph:String){ CROP("crop"), SLIDERS("sliders-horizontal"), SIGNATURE("signature"), DROP("drop"), NOTE_PENCIL("note-pencil"), STACK("stack"), ARROW_LEFT("arrow-left"), ARROW_RIGHT("arrow-right"), CHECK("check"), X("x"), PLUS("plus"), TRASH("trash"), ARROW_COUNTER("arrow-counter-clockwise"), ARROW_CLOCKWISE("arrow-clockwise"), ROTATE_LEFT("arrow-arc-left"), ROTATE_RIGHT("arrow-arc-right"), ERASER("eraser"), TEXT_T("text-t"), PAINT_BRUSH("paint-brush"), IMAGE("image"), DOTS_THREE("dots-three"), CARET_DOWN("caret-down"), WARNING("warning-circle"), CAMERA("camera"), COPY("copy"),
    LIGHTNING("lightning"), IMAGE_SQUARE("image-square"), SCAN("scan"),
    MAGIC_WAND("magic-wand"), ID_CARD("identification-card"), FUNCTION("function"),
    PRESENTATION("presentation"), PRESENTATION_CHART("presentation-chart"),
    BOOK_OPEN("book-open"), BOOKS("books"), CHALKBOARD("chalkboard"),
    SPARKLE("sparkle"), ARROWS_OUT("arrows-out"), FLOPPY("floppy-disk") }
val LocalPhosphorPainter=staticCompositionLocalOf<(PhosphorIcon)->Painter?>{ {null} }
@Composable fun Phosphor(icon:PhosphorIcon,label:String,tint:Color){val t=theme();val p=LocalPhosphorPainter.current(icon); if(p!=null) Icon(p,contentDescription=label,tint=tint,modifier=Modifier.size(t.space6)) }
