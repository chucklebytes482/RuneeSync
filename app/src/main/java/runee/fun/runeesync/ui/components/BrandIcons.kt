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
 * Custom geometric brand icons for Google Drive (3-ribbon triangle) and GitHub (Octocat mark).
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

    val GitHub: ImageVector by lazy {
        ImageVector.Builder(
            name = "GitHubBrand",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                strokeLineCap = StrokeCap.Butt,
                strokeLineJoin = StrokeJoin.Miter,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(12.0f, 1.8f)
                curveTo(6.364f, 1.8f, 1.8f, 6.364f, 1.8f, 12.0f)
                curveTo(1.8f, 16.513f, 4.72f, 20.326f, 8.774f, 21.677f)
                curveTo(9.284f, 21.767f, 9.476f, 21.46f, 9.476f, 21.193f)
                curveTo(9.476f, 20.951f, 9.463f, 20.147f, 9.463f, 19.293f)
                curveTo(6.9f, 19.765f, 6.237f, 18.668f, 6.033f, 18.095f)
                curveTo(5.918f, 17.801f, 5.421f, 16.896f, 4.987f, 16.654f)
                curveTo(4.63f, 16.462f, 4.12f, 15.991f, 4.975f, 15.978f)
                curveTo(5.778f, 15.965f, 6.352f, 16.718f, 6.543f, 17.023f)
                curveTo(7.461f, 18.566f, 8.927f, 18.133f, 9.514f, 17.865f)
                curveTo(9.603f, 17.202f, 9.871f, 16.756f, 10.164f, 16.501f)
                curveTo(7.894f, 16.246f, 5.523f, 15.366f, 5.523f, 11.464f)
                curveTo(5.523f, 10.355f, 5.918f, 9.437f, 6.569f, 8.723f)
                curveTo(6.466f, 8.468f, 6.109f, 7.423f, 6.67f, 6.02f)
                curveTo(6.67f, 6.02f, 7.525f, 5.753f, 9.476f, 7.066f)
                curveTo(10.292f, 6.836f, 11.159f, 6.721f, 12.025f, 6.721f)
                curveTo(12.893f, 6.721f, 13.76f, 6.836f, 14.575f, 7.066f)
                curveTo(16.526f, 5.74f, 17.38f, 6.02f, 17.38f, 6.02f)
                curveTo(17.941f, 7.423f, 17.584f, 8.468f, 17.482f, 8.723f)
                curveTo(18.133f, 9.437f, 18.528f, 10.343f, 18.528f, 11.464f)
                curveTo(18.528f, 15.379f, 16.144f, 16.246f, 13.874f, 16.501f)
                curveTo(14.244f, 16.82f, 14.563f, 17.431f, 14.563f, 18.388f)
                curveTo(14.563f, 19.752f, 14.55f, 20.849f, 14.55f, 21.193f)
                curveTo(14.55f, 21.46f, 14.741f, 21.779f, 15.251f, 21.677f)
                curveTo(19.391f, 20.289f, 22.2f, 16.39f, 22.2f, 12.0f)
                curveTo(22.2f, 6.364f, 17.635f, 1.8f, 12.0f, 1.8f)
                close()
            }
        }.build()
    }
}
