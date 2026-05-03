package com.filman.player.app.ui.deviceauth

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import com.filman.player.core.i18n.t
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.filman.player.core.presentation.theme.FilmanPrimary
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun QrScannerCard(
    modifier: Modifier = Modifier,
    onDeviceCodeScanned: (String) -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White.copy(alpha = 0.04f),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Skaner QR",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Nakieruj aparat na kod z ekranu telewizora.",
                color = Color(0xFFB8B8B8)
            )
            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (hasPermission) {
                    CameraScannerPreview(onDeviceCodeScanned = onDeviceCodeScanned)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF151515), RoundedCornerShape(24.dp))
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Do skanowania potrzebny jest dostep do kamery.",
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(containerColor = FilmanPrimary)
                        ) {
                            Text(t("device_auth.qr.camera_action"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraScannerPreview(
    onDeviceCodeScanned: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .size(160.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF090909), RoundedCornerShape(24.dp))
    ) {
        CameraPreviewContent(
            modifier = Modifier.fillMaxSize(),
            onDeviceCodeScanned = onDeviceCodeScanned
        )
        ScannerOverlay(modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun CameraPreviewContent(
    modifier: Modifier = Modifier,
    onDeviceCodeScanned: (String) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
    }
    var scanLocked by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            scanner.close()
            cameraExecutor.shutdown()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val previewView = PreviewView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
                outlineProvider = ViewOutlineProvider.BACKGROUND
                clipToOutline = true
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = 24.dp.value * context.resources.displayMetrics.density
                }
            }

            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener(
                {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { analysis ->
                            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                processQrFrame(
                                    scanner = scanner,
                                    imageProxy = imageProxy,
                                    onDetected = { rawValue ->
                                        if (scanLocked) {
                                            return@processQrFrame
                                        }
                                        val deviceCode = parseDeviceCodeFromQr(rawValue) ?: return@processQrFrame
                                        scanLocked = true
                                        onDeviceCodeScanned(deviceCode)
                                    }
                                )
                            }
                        }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis
                    )
                },
                ContextCompat.getMainExecutor(context)
            )

            previewView
        }
    )
}

@Composable
private fun ScannerOverlay(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val inset = 28.dp.toPx()
            val corner = 34.dp.toPx()
            val stroke = 4.dp.toPx()
            val accent = FilmanPrimary
            val neutral = Color.White.copy(alpha = 0.9f)

            drawLine(accent, Offset(inset, inset + corner), Offset(inset, inset), stroke)
            drawLine(accent, Offset(inset, inset), Offset(inset + corner, inset), stroke)

            drawLine(neutral, Offset(size.width - inset - corner, inset), Offset(size.width - inset, inset), stroke)
            drawLine(neutral, Offset(size.width - inset, inset), Offset(size.width - inset, inset + corner), stroke)

            drawLine(neutral, Offset(inset, size.height - inset - corner), Offset(inset, size.height - inset), stroke)
            drawLine(neutral, Offset(inset, size.height - inset), Offset(inset + corner, size.height - inset), stroke)

            drawLine(accent, Offset(size.width - inset - corner, size.height - inset), Offset(size.width - inset, size.height - inset), stroke)
            drawLine(accent, Offset(size.width - inset, size.height - inset - corner), Offset(size.width - inset, size.height - inset), stroke)
        }
    }
}

@SuppressLint("UnsafeOptInUsageError")
private fun processQrFrame(
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    imageProxy: ImageProxy,
    onDetected: (String) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }

    val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    scanner.process(image)
        .addOnSuccessListener { barcodes ->
            barcodes.firstNotNullOfOrNull { it.rawValue }?.let(onDetected)
        }
        .addOnCompleteListener {
            imageProxy.close()
        }
}

private fun parseDeviceCodeFromQr(rawValue: String): String? {
    val trimmed = rawValue.trim()
    if (trimmed.isEmpty()) {
        return null
    }

    return runCatching {
        val uri = Uri.parse(trimmed)
        val pathSegments = uri.pathSegments.orEmpty()
        val isSupportedDeepLink =
            uri.scheme == "filman" &&
                uri.host == "auth" &&
                pathSegments == listOf("device", "confirm")

        if (isSupportedDeepLink) {
            uri.getQueryParameter(DEVICE_AUTHORIZATION_DEVICE_CODE_ARG)
                ?.takeIf { it.isNotBlank() }
        } else {
            null
        }
    }.getOrNull()
}
