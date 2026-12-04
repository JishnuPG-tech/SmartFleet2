package com.example.ui.components

import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.LocalVahanColors
import java.io.File

/**
 * Embedded CameraX dockside capture writing strictly to app-private cache/pod_captures
 * (zero broad storage permissions required).
 */
@Composable
fun PodCameraCaptureBox(
    capturedPhotoPath: String?,
    onPhotoCaptured: (String) -> Unit,
    onRetake: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current

    var captureError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (capturedPhotoPath != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(2.dp, colors.statusSuccess, RoundedCornerShape(16.dp)),
            ) {
                AsyncImage(
                    model = Uri.fromFile(File(capturedPhotoPath)),
                    contentDescription = strings.capturePhotoAction,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            VahanButton(
                text = strings.retakePhotoAction,
                icon = Icons.Filled.Refresh,
                style = VahanButtonStyle.OUTLINE,
                onClick = onRetake,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pod_retake_photo_button"),
            )
        } else {
            val previewView = remember { PreviewView(context) }
            DisposableEffect(lifecycleOwner) {
                val providerFuture = ProcessCameraProvider.getInstance(context)
                val executor = ContextCompat.getMainExecutor(context)
                val listener = Runnable {
                    runCatching {
                        val cameraProvider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageCapture,
                        )
                    }.onFailure { err ->
                        captureError = err.localizedMessage ?: "Camera hardware unavailable on this device."
                    }
                }
                providerFuture.addListener(listener, executor)
                onDispose {
                    runCatching { providerFuture.get().unbindAll() }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0B192C))
                    .border(1.5.dp, colors.borderStrong, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            }

            if (captureError != null) {
                VahanErrorBanner(message = captureError!!)
            }

            VahanButton(
                text = strings.capturePhotoAction,
                icon = Icons.Filled.CameraAlt,
                enabled = !isCapturing,
                onClick = {
                    isCapturing = true
                    captureError = null
                    val podDir = File(context.cacheDir, "pod_captures").apply { mkdirs() }
                    val outFile = File(podDir, "pod_${System.currentTimeMillis()}.jpg")
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
                    imageCapture.takePicture(
                        outputOptions,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                isCapturing = false
                                onPhotoCaptured(outFile.absolutePath)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                isCapturing = false
                                captureError = exception.localizedMessage ?: "Photo capture failed."
                            }
                        },
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pod_capture_photo_button"),
            )
        }
    }
}

/**
 * Interactive vector signature canvas serializing consignee strokes into portable SVG path data.
 */
@Composable
fun ConsigneeSignaturePad(
    onSignatureChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current
    val padDesc = stringResource(R.string.content_desc_signature_pad)
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    fun serializeSvg(allStrokes: List<List<Offset>>): String {
        if (allStrokes.isEmpty()) return ""
        return allStrokes.joinToString(" ") { pts ->
            pts.mapIndexed { idx, pt ->
                val cmd = if (idx == 0) "M" else "L"
                "$cmd${pt.x.toInt()},${pt.y.toInt()}"
            }.joinToString(" ")
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFFFFFFF),
            border = BorderStroke(2.dp, colors.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .semantics { contentDescription = padDesc }
                .testTag("pod_signature_canvas")
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            activeStroke = listOf(offset)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            activeStroke = activeStroke + change.position
                        },
                        onDragEnd = {
                            if (activeStroke.size >= 2) {
                                strokes.add(activeStroke)
                                onSignatureChanged(serializeSvg(strokes))
                            }
                            activeStroke = emptyList()
                        },
                        onDragCancel = {
                            activeStroke = emptyList()
                        },
                    )
                },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baselineY = size.height * 0.78f
                    drawLine(
                        color = Color(0xFFCBD5E1),
                        start = Offset(24f, baselineY),
                        end = Offset(size.width - 24f, baselineY),
                        strokeWidth = 2f,
                    )

                    val strokeStyle = Stroke(
                        width = 6f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    )

                    (strokes + listOf(activeStroke)).forEach { pts ->
                        if (pts.size >= 2) {
                            val path = Path().apply {
                                moveTo(pts.first().x, pts.first().y)
                                pts.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(path = path, color = Color(0xFF0B192C), style = strokeStyle)
                        }
                    }
                }

                if (strokes.isEmpty() && activeStroke.isEmpty()) {
                    Text(
                        text = "Sign here · ഇവിടെ ഒപ്പിടുക",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF64748B),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(
                onClick = {
                    strokes.clear()
                    activeStroke = emptyList()
                    onSignatureChanged("")
                },
                modifier = Modifier.testTag("pod_clear_signature_button"),
            ) {
                Icon(Icons.Filled.Clear, contentDescription = null)
                Text(strings.clearSignatureAction)
            }
        }
    }
}
