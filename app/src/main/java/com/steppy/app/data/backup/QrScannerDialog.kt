package com.steppy.app.platform.backup

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Larger pictures are shrunk before reading, so a 12-megapixel photo can't run out of memory. */
private const val MAX_PICTURE_SIDE_PX = 2048

@Composable
fun QrScannerDialog(
    onQrDetected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }
    var handled by remember { mutableStateOf(false) }

    val mainExecutor: Executor = remember { ContextCompat.getMainExecutor(context) }
    val cameraExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
    var cameraProvider: ProcessCameraProvider? by remember { mutableStateOf(null) }

    DisposableEffect(Unit) {
        onDispose {
            // The camera is bound to the Activity: without this it stays on after the dialog closes
            cameraProvider?.unbindAll()
            cameraExecutor.shutdown()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Allows picking a QR screenshot from gallery (ideal for emulator & live demo)
    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null || handled) return@rememberLauncherForActivityResult
        scope.launch {
            // Reading a large picture takes a moment: off the main thread
            val raw: String? = withContext(Dispatchers.Default) {
                try {
                    decodeQrFromPicture(context, uri)
                } catch (e: Exception) {
                    null
                }
            }
            if (!handled) {
                handled = true
                // "" makes the ViewModel show "No QR code found. Nothing was changed."
                onQrDetected(raw ?: "")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scan session QR", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hasCameraPermission) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                // The dialog was closed before the camera was ready: don't turn it on
                                if (cameraExecutor.isShutdown) return@addListener

                                val provider: ProcessCameraProvider = cameraProviderFuture.get()
                                cameraProvider = provider
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                    .also { imageAnalysis ->
                                        imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                            try {
                                                if (!handled) {
                                                    val raw: String? = decodeQrFromFrame(imageProxy)
                                                    if (raw != null) {
                                                        mainExecutor.execute {
                                                            if (!handled) {
                                                                handled = true
                                                                onQrDetected(raw)
                                                            }
                                                        }
                                                    }
                                                }
                                            } finally {
                                                imageProxy.close()
                                            }
                                        }
                                    }
                                try {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        analysis
                                    )
                                } catch (_: Exception) {
                                    // Emulator without virtual camera: gallery import below still works
                                }
                            }, mainExecutor)
                            previewView
                        }
                    )
                } else {
                    Text("Camera permission is off. You can still import a QR image from your device.")
                }

                OutlinedButton(
                    onClick = { imagePickerLauncher.launch("image/*") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Import QR from image")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

/** Reads a QR code from one camera frame, or returns null. Only the brightness plane (Y) is used. */
private fun decodeQrFromFrame(imageProxy: ImageProxy): String? {
    val yPlane: ImageProxy.PlaneProxy = imageProxy.planes[0]
    val buffer: ByteBuffer = yPlane.buffer
    val luminance = ByteArray(buffer.remaining())
    buffer.get(luminance)
    return QrImageDecoder.decodeLuminance(
        luminance = luminance,
        rowStride = yPlane.rowStride,
        width = imageProxy.width,
        height = imageProxy.height
    )
}

/** Reads a QR code from a picture the user picked, or returns null. */
private fun decodeQrFromPicture(context: Context, uri: Uri): String? {
    // First only the size, to choose how much to shrink the picture
    val sizeOnly = BitmapFactory.Options()
    sizeOnly.inJustDecodeBounds = true
    context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, sizeOnly)
    }
    if (sizeOnly.outWidth <= 0 || sizeOnly.outHeight <= 0) {
        return null
    }

    var sampleSize = 1
    while (maxOf(sizeOnly.outWidth, sizeOnly.outHeight) / sampleSize > MAX_PICTURE_SIDE_PX) {
        sampleSize = sampleSize * 2
    }
    val options = BitmapFactory.Options()
    options.inSampleSize = sampleSize

    val bitmap: Bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, options)
    } ?: return null

    val width: Int = bitmap.width
    val height: Int = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    bitmap.recycle()
    return QrImageDecoder.decodePixels(pixels, width, height)
}
