package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.EntryEventType
import com.example.data.RiskLevel
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CarbonNavyContainer
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TelemetryCyan
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

private const val CAM_TAG = "CameraPreview"

@Composable
fun StatusPill(
    text: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ConsoleCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ConsoleBorder,
    containerColor: Color = CarbonNavyContainer,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp,
        content = content
    )
}

@Composable
fun LicensePlateBadge(
    plate: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.5.dp, Color(0xFF0F172A))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .background(Color(0xFF1D4ED8))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "TR",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = formatPlateDisplay(plate),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
        }
    }
}

fun formatPlateDisplay(raw: String): String {
    val clean = raw.uppercase().replace(Regex("[^A-Z0-9]"), "")
    val match = Regex("^(\\d{2})([A-Z]{1,3})(\\d{2,4})$").matchEntire(clean)
    return if (match != null) {
        "${match.groupValues[1]} ${match.groupValues[2]} ${match.groupValues[3]}"
    } else {
        clean
    }
}

fun formatTimestampTr(timestamp: Timestamp?): String {
    if (timestamp == null) return "Şimdi"
    val fmt = SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("tr-TR"))
    return fmt.format(timestamp.toDate())
}

fun riskColors(risk: RiskLevel): Pair<Color, Color> = when (risk) {
    RiskLevel.LOW -> EmeraldSignal to EmeraldContainer
    RiskLevel.MEDIUM -> AmberWarning to AmberContainer
    RiskLevel.HIGH -> CrimsonAlert to CrimsonContainer
}

fun eventColors(event: EntryEventType): Pair<Color, Color> = when (event) {
    EntryEventType.AUTO_PLATE -> EmeraldSignal to EmeraldContainer
    EntryEventType.RESIDENT_APPROVED -> EmeraldSignal to EmeraldContainer
    EntryEventType.PIN_PASS -> TelemetryCyan to CyanContainer
    EntryEventType.DROP_AT_DOOR -> AmberWarning to AmberContainer
    EntryEventType.DENIED -> CrimsonAlert to CrimsonContainer
    EntryEventType.SUSPICIOUS_ALERT -> CrimsonAlert to CrimsonContainer
}

/**
 * Deterministic high-contrast visual QR matrix rendered on Compose Canvas for guest/courier passes.
 */
@Composable
fun GuestPassQrMatrix(
    token: String,
    contentDesc: String,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp
) {
    val gridCount = 21
    val matrix = remember(token) { buildDeterministicQrMatrix(token, gridCount) }
    Surface(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = contentDesc },
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(2.dp, TelemetryCyan.copy(alpha = 0.7f))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            val cellSize = this.size.minDimension / gridCount
            for (row in 0 until gridCount) {
                for (col in 0 until gridCount) {
                    if (matrix[row][col]) {
                        drawRect(
                            color = Color(0xFF090D12),
                            topLeft = Offset(col * cellSize, row * cellSize),
                            size = Size(cellSize + 0.5f, cellSize + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

private fun buildDeterministicQrMatrix(seedText: String, n: Int): Array<BooleanArray> {
    val grid = Array(n) { BooleanArray(n) }

    fun drawFinder(startRow: Int, startCol: Int) {
        for (r in 0..6) {
            for (c in 0..6) {
                val isBorder = r == 0 || r == 6 || c == 0 || c == 6
                val isCore = r in 2..4 && c in 2..4
                grid[startRow + r][startCol + c] = isBorder || isCore
            }
        }
    }

    drawFinder(0, 0)
    drawFinder(0, n - 7)
    drawFinder(n - 7, 0)

    // Timing patterns
    for (i in 8 until n - 8) {
        grid[6][i] = i % 2 == 0
        grid[i][6] = i % 2 == 0
    }

    var hash = 0x811C9DC5L
    for (ch in seedText) {
        hash = hash xor ch.code.toLong()
        hash = (hash * 0x01000193L) and 0xFFFFFFFFL
    }

    for (r in 0 until n) {
        for (c in 0 until n) {
            val inTopLeft = r <= 7 && c <= 7
            val inTopRight = r <= 7 && c >= n - 8
            val inBottomLeft = r >= n - 8 && c <= 7
            if (inTopLeft || inTopRight || inBottomLeft || r == 6 || c == 6) continue
            hash = ((hash * 1664525L + 1013904223L + r * 31L + c * 17L) and 0xFFFFFFFFL)
            grid[r][c] = (hash ushr 16) % 2L == 0L
        }
    }
    return grid
}

@Composable
fun CameraHudReticleOverlay(
    accentColor: Color,
    isScanning: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val cornerLen = size.minDimension * 0.13f
        val stroke = if (isScanning) 4.dp.toPx() else 2.5.dp.toPx()
        val inset = 16.dp.toPx()
        val w = size.width
        val h = size.height

        // Top-left
        drawLine(accentColor, Offset(inset, inset), Offset(inset + cornerLen, inset), stroke, StrokeCap.Round)
        drawLine(accentColor, Offset(inset, inset), Offset(inset, inset + cornerLen), stroke, StrokeCap.Round)
        // Top-right
        drawLine(accentColor, Offset(w - inset, inset), Offset(w - inset - cornerLen, inset), stroke, StrokeCap.Round)
        drawLine(accentColor, Offset(w - inset, inset), Offset(w - inset, inset + cornerLen), stroke, StrokeCap.Round)
        // Bottom-left
        drawLine(accentColor, Offset(inset, h - inset), Offset(inset + cornerLen, h - inset), stroke, StrokeCap.Round)
        drawLine(accentColor, Offset(inset, h - inset), Offset(inset, h - inset - cornerLen), stroke, StrokeCap.Round)
        // Bottom-right
        drawLine(accentColor, Offset(w - inset, h - inset), Offset(w - inset - cornerLen, h - inset), stroke, StrokeCap.Round)
        drawLine(accentColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - cornerLen), stroke, StrokeCap.Round)

        // Subtle scan line
        if (isScanning) {
            drawLine(
                color = accentColor.copy(alpha = 0.7f),
                start = Offset(inset * 1.5f, h * 0.5f),
                end = Offset(w - inset * 1.5f, h * 0.5f),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
fun LiveGateCameraPreview(
    imageCapture: ImageCapture,
    modifier: Modifier = Modifier,
    onCameraUnavailable: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, imageCapture) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var providerRef: ProcessCameraProvider? = null
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                providerRef = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = when {
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        onCameraUnavailable()
                        return@addListener
                    }
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            } catch (e: Exception) {
                Log.w(CAM_TAG, "Failed to bind CameraX preview", e)
                onCameraUnavailable()
            }
        }, executor)

        onDispose {
            try {
                providerRef?.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

fun captureCameraBitmap(
    context: Context,
    imageCapture: ImageCapture,
    onCaptured: (Bitmap) -> Unit,
    onError: (String) -> Unit
) {
    val executor = ContextCompat.getMainExecutor(context)
    imageCapture.takePicture(
        executor,
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                try {
                    val bitmap = imageProxyToBitmap(image)
                    image.close()
                    if (bitmap != null) {
                        onCaptured(bitmap)
                    } else {
                        onError("Kamera karesi dönüştürülemedi.")
                    }
                } catch (e: Exception) {
                    image.close()
                    onError(e.localizedMessage ?: "Kare yakalanamadı.")
                }
            }

            override fun onError(exception: ImageCaptureException) {
                onError(exception.localizedMessage ?: "Kamera karesi çekilemedi.")
            }
        }
    )
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    val buffer = image.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val rawBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) return rawBitmap
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
}

fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    } catch (e: Exception) {
        Log.e(CAM_TAG, "Failed to decode photo picker URI", e)
        null
    }
}
