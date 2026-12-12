package runee.`fun`.runeesync.ui.screens

import runee.`fun`.runeesync.R

import androidx.compose.ui.res.stringResource

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.compose.ui.viewinterop.AndroidView
import android.webkit.WebView
import android.webkit.WebSettings
import android.graphics.Color as AndroidColor
import runee.`fun`.runeesync.remote.RemoteEntry
import runee.`fun`.runeesync.ui.ImagePreview
import runee.`fun`.runeesync.ui.RemoteViewModel

/** Pratinjau gambar GitHub dengan cubit untuk memperbesar. Unduh lewat [onDownload] yang sama dengan daftar. */
@Composable
internal fun ImagePreviewScreen(
    modifier: Modifier,
    preview: ImagePreview,
    busy: Boolean,
    viewModel: RemoteViewModel,
    onDownload: (RemoteEntry) -> Unit
) {
    BackHandler { viewModel.closeImage() }
    var scale by remember(preview.item.ref) { mutableStateOf(1f) }
    var offset by remember(preview.item.ref) { mutableStateOf(Offset.Zero) }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = viewModel::closeImage) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
            }
            Text(preview.item.name, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = { onDownload(preview.item) }, enabled = !busy,
                modifier = Modifier.testTag("image_download")) {
                Icon(Icons.Default.Download, "Unduh ${preview.item.name}")
            }
        }
        val bitmap = preview.bitmap
        when {
            preview.error != null -> Text(preview.error, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            preview.svgBase64 != null -> {
                val svg = preview.svgBase64
                AndroidView(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("svg_preview"),
                    factory = { context ->
                        WebView(context).apply {
                            setBackgroundColor(AndroidColor.TRANSPARENT)
                            settings.apply {
                                javaScriptEnabled = false
                                allowFileAccess = false
                                allowContentAccess = false
                                builtInZoomControls = true
                                displayZoomControls = false
                                setSupportZoom(true)
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                cacheMode = WebSettings.LOAD_NO_CACHE
                            }
                        }
                    },
                    update = { view ->
                        val html = "<html><head><meta name='viewport' content='width=device-width, initial-scale=1'></head>" +
                            "<body style='margin:0;background:transparent'>" +
                            "<img src='data:image/svg+xml;base64,$svg' style='max-width:100%;height:auto'></body></html>"
                        view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    }
                )
            }
            bitmap == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.testTag("image_loading"))
            }
            else -> {
                val image = remember(bitmap) { bitmap.asImageBitmap() }
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()
                    .pointerInput(preview.item.ref) {
                        // Cubit mengubah zoom. Geser horizontal saat belum diperbesar pindah ke gambar sebelah/berikutnya.
                        val swipeThreshold = 96.dp.toPx()
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var dragX = 0f
                            var multiTouch = false
                            var zoomedDuring = false
                            do {
                                val event = awaitPointerEvent()
                                val pointers = event.changes.count { it.pressed }
                                if (pointers > 1) multiTouch = true
                                if (pointers > 1 || scale > 1f) {
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    scale = (scale * zoom).coerceIn(1f, 5f)
                                    offset = if (scale > 1f) offset + pan else Offset.Zero
                                    if (scale > 1f) zoomedDuring = true
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else {
                                    dragX += event.calculatePan().x
                                }
                            } while (event.changes.any { it.pressed })
                            if (!multiTouch && !zoomedDuring && scale == 1f && abs(dragX) > swipeThreshold) {
                                viewModel.openNeighborImage(if (dragX < 0f) 1 else -1)
                            }
                        }
                    }, contentAlignment = Alignment.Center) {
                    Image(
                        bitmap = image,
                        contentDescription = preview.item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                    )
                }
            }
        }
    }
}
