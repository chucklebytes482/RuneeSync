package runee.`fun`.runeesync.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom geometric brand icon for Google Drive (3-ribbon triangle). GitHub memakai ikon Material Symbols `code` dari pustaka/ikon.
 */
object BrandIcons {

    val GoogleDrive: ImageVector by lazy {
        ImageVector.Builder(
            name = "GoogleDriveBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Left slanted ribbon
            path(
                fill = SolidColor(Color.Black),
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(8.35f, 3.2f)
                lineTo(1.85f, 14.45f)
                lineTo(5.15f, 20.15f)
                lineTo(11.65f, 8.9f)
                close()
            }
            // Right slanted ribbon
            path(
                fill = SolidColor(Color.Black),
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(15.65f, 3.2f)
                lineTo(9.15f, 3.2f)
                lineTo(15.65f, 14.45f)
                lineTo(22.15f, 14.45f)
                close()
            }
            // Bottom horizontal ribbon
            path(
                fill = SolidColor(Color.Black),
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(8.85f, 15.2f)
                lineTo(5.85f, 20.4f)
                lineTo(18.85f, 20.4f)
                lineTo(21.85f, 15.2f)
                close()
            }
        }.build()
    }
}
