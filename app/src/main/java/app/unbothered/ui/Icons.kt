package app.unbothered.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** A handful of line icons, drawn here so the app needs no icon library. Tint them with Icon(tint=). */
object Ic {
    private fun line(vararg paths: String, width: Float = 2f): ImageVector =
        ImageVector.Builder(
            defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
        ).apply {
            for (p in paths) {
                addPath(
                    pathData = addPathNodes(p),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Home = line("M4 11L12 4L20 11V20H15V14H9V20H4Z")
    val List = line("M4 6H20", "M4 12H20", "M4 18H14")
    val Settings = line(
        "M12 8.8a3.2 3.2 0 1 0 0 6.4a3.2 3.2 0 1 0 0 -6.4Z",
        "M12 3V6", "M12 18V21", "M3 12H6", "M18 12H21",
        "M5.6 5.6L7.7 7.7", "M16.3 16.3L18.4 18.4", "M5.6 18.4L7.7 16.3", "M16.3 7.7L18.4 5.6",
    )
    val Voicemail = line("M2 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0Z", "M14 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0Z", "M6 16H18", width = 2.2f)
    val Phone = line("M5 4H9L11 9L8.5 10.5A11 11 0 0 0 13.5 15.5L15 13L20 15V19A2 2 0 0 1 18 21A16 16 0 0 1 3 6A2 2 0 0 1 5 4Z")
    val Check = line("M5 12.5L9.5 17L19 7.5", width = 3.2f)
    val Chevron = line("M9 6L15 12L9 18")
    val Back = line("M15 6L9 12L15 18", width = 2.2f)
    val Close = line("M7 7L17 17", "M17 7L7 17", width = 2.2f)
    val Box = line("M4 8L12 4L20 8V16L12 20L4 16Z", "M4 8L12 12L20 8", "M12 12V20")
    val Refresh = line("M20 12a8 8 0 1 1 -2.3 -5.6", "M20 4V8H16")
    val Plus = line("M12 5V19", "M5 12H19", width = 2.4f)
}
