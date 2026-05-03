package com.filman.player.app.ui.deviceauth

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.filman.player.app.R
import com.filman.player.app.ui.common.SlotConflictDialog
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.deviceauth.DeviceAuthPhase
import com.filman.player.core.presentation.deviceauth.DeviceAuthUiState
import com.filman.player.core.presentation.deviceauth.DeviceAuthorizationConfirmViewModel
import com.filman.player.core.presentation.theme.FilmanPrimary
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceAuthorizationConfirmScreen(
    viewModel: DeviceAuthorizationConfirmViewModel,
    deviceCode: String?,
    prefilledUserCode: String?,
    isLoggedIn: Boolean,
    onBackClick: () -> Unit,
    onDeviceCodeScanned: (String) -> Unit,
    onRequireLogin: (String) -> Unit,
    onCloseFlow: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var userCodeInput by rememberSaveable { mutableStateOf(prefilledUserCode.orEmpty()) }

    LaunchedEffect(isLoggedIn) {
        if (!isLoggedIn) {
            onRequireLogin(buildDeviceAuthorizationRoute(deviceCode, prefilledUserCode))
        }
    }

    LaunchedEffect(deviceCode) {
        if (!deviceCode.isNullOrBlank() && isLoggedIn) {
            viewModel.resolveByDeviceCode(deviceCode)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t("profile.menu.connect_tv")) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = t("common.back")
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        containerColor = Color(0xFF0F0F0F)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            when (uiState.phase) {
                DeviceAuthPhase.Input -> {
                    InputPhaseContent(
                        userCodeInput = userCodeInput,
                        onUserCodeChange = { userCodeInput = it },
                        onSubmit = { viewModel.resolveByUserCode(userCodeInput) },
                        onDeviceCodeScanned = onDeviceCodeScanned
                    )
                }

                DeviceAuthPhase.Resolving,
                DeviceAuthPhase.Processing -> {
                    CircularProgressIndicator(color = FilmanPrimary)
                }

                DeviceAuthPhase.Confirmation -> {
                    ConfirmationPhaseContent(
                        uiState = uiState,
                        onApprove = { viewModel.approve() },
                        onReject = { viewModel.reject() }
                    )
                }

                DeviceAuthPhase.Success -> {
                    SuccessPhaseContent(onClose = onCloseFlow)
                }

                DeviceAuthPhase.Error -> {
                    ErrorPhaseContent(
                        errorMessage = resolveUiText(uiState.errorMessage) ?: t("device_auth.error.authorization_failed"),
                        onRetry = {
                            viewModel.reset()
                            if (!deviceCode.isNullOrBlank()) {
                                viewModel.resolveByDeviceCode(deviceCode)
                            } else {
                                userCodeInput = ""
                            }
                        },
                        onClose = onCloseFlow
                    )
                }
            }
        }
    }

    uiState.slotConflict?.let { conflict ->
        SlotConflictDialog(
            conflict = conflict,
            confirmLabel = t("slot_conflict.action.approve"),
            onConfirm = viewModel::confirmSlotTakeOver,
            onDismiss = viewModel::dismissSlotConflict
        )
    }
}

@Composable
private fun InputPhaseContent(
    userCodeInput: String,
    onUserCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDeviceCodeScanned: (String) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.Transparent,
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A1A1A), Color(0xFF0D0D0D))
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_connect_tv_qr),
                    contentDescription = null,
                    tint = FilmanPrimary,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = t("device_auth.input.title"),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = t("device_auth.input.subtitle"),
                    color = Color(0xFFB8B8B8),
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        QrScannerCard(
            onDeviceCodeScanned = onDeviceCodeScanned
        )

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White.copy(alpha = 0.04f),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = t("device_auth.input.manual_title"),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = t("device_auth.input.manual_subtitle"),
                    color = Color(0xFFB8B8B8)
                )
                Spacer(modifier = Modifier.height(18.dp))
                OutlinedTextField(
                    value = userCodeInput,
                    onValueChange = { onUserCodeChange(it.filter(Char::isDigit).take(6)) },
                    singleLine = true,
                    label = { Text(t("device_auth.input.code_label")) },
                    placeholder = { Text(t("device_auth.input.code_placeholder")) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = FilmanPrimary,
                        unfocusedBorderColor = Color.Gray,
                        focusedLabelColor = FilmanPrimary,
                        unfocusedLabelColor = Color.Gray,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onSubmit,
                    enabled = userCodeInput.length == 6,
                    colors = ButtonDefaults.buttonColors(containerColor = FilmanPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(t("device_auth.input.submit"), fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun QrScannerCard(onDeviceCodeScanned: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember(context) { ProcessCameraProvider.getInstance(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    var hasCameraPermission by remember {
        mutableStateOf(context.hasCameraPermission())
    }
    var scannerMessage by remember {
        mutableStateOf<String?>(null)
    }
    var previewView by remember {
        mutableStateOf<PreviewView?>(null)
    }
    val permissionRequiredMessage = t("device_auth.qr.permission_required")
    val scannerHintMessage = t("device_auth.qr.hint")
    val cameraUnavailableMessage = t("device_auth.qr.camera_unavailable")
    val invalidQrMessage = t("device_auth.qr.invalid")
    val scanFailedMessage = t("device_auth.qr.scan_failed")
    val cameraFailedMessage = t("device_auth.qr.camera_failed")

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        scannerMessage = if (granted) {
            null
        } else {
            permissionRequiredMessage
        }
    }

    DisposableEffect(cameraProviderFuture, analysisExecutor) {
        onDispose {
            analysisExecutor.shutdown()
            runCatching {
                cameraProviderFuture.get().unbindAll()
            }
        }
    }

    DisposableEffect(hasCameraPermission, previewView, lifecycleOwner, cameraProviderFuture) {
        if (hasCameraPermission && previewView != null) {
            bindQrScanner(
                context = context,
                lifecycleOwner = lifecycleOwner,
                previewView = previewView!!,
                cameraProviderFuture = cameraProviderFuture,
                analysisExecutor = analysisExecutor,
                onDeviceCodeScanned = onDeviceCodeScanned,
                onScannerMessage = { scannerMessage = it },
                invalidQrMessage = invalidQrMessage,
                scanFailedMessage = scanFailedMessage,
                cameraFailedMessage = cameraFailedMessage
            )
        }

        onDispose {
            runCatching {
                cameraProviderFuture.get().unbindAll()
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White.copy(alpha = 0.04f),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = t("device_auth.qr.title"),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = t("device_auth.qr.subtitle"),
                color = Color(0xFFB8B8B8)
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (hasCameraPermission) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black
                ) {
                    AndroidView(
                        factory = { viewContext ->
                            PreviewView(viewContext).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                previewView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    QrScannerOverlay(
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = scannerMessage ?: scannerHintMessage,
                    color = if (scannerMessage == null) Color(0xFFB8B8B8) else Color(0xFFFFB4AB),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Button(
                    onClick = {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FilmanPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(t("device_auth.qr.camera_action"), fontSize = 16.sp)
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = scannerMessage ?: cameraUnavailableMessage,
                    color = Color(0xFFB8B8B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun QrScannerOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val overlayColor = Color.Black.copy(alpha = 0.35f)
            val frameWidth = size.width * 0.68f
            val frameHeight = size.height * 0.68f
            val left = (size.width - frameWidth) / 2f
            val top = (size.height - frameHeight) / 2f
            val right = left + frameWidth
            val bottom = top + frameHeight
            val cornerLength = frameWidth.coerceAtMost(frameHeight) * 0.14f

            val overlayPath = androidx.compose.ui.graphics.Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        rect = androidx.compose.ui.geometry.Rect(left, top, right, bottom),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(28f, 28f)
                    )
                )
            }
            drawPath(
                path = overlayPath,
                color = overlayColor
            )

            val strokeWidth = 8f
            val cornerColor = FilmanPrimary

            drawLine(
                color = cornerColor,
                start = androidx.compose.ui.geometry.Offset(left, top + cornerLength),
                end = androidx.compose.ui.geometry.Offset(left, top),
                strokeWidth = strokeWidth
            )
            drawLine(
                color = cornerColor,
                start = androidx.compose.ui.geometry.Offset(left, top),
                end = androidx.compose.ui.geometry.Offset(left + cornerLength, top),
                strokeWidth = strokeWidth
            )

            drawLine(
                color = cornerColor,
                start = androidx.compose.ui.geometry.Offset(right - cornerLength, top),
                end = androidx.compose.ui.geometry.Offset(right, top),
                strokeWidth = strokeWidth
            )
            drawLine(
                color = cornerColor,
                start = androidx.compose.ui.geometry.Offset(right, top),
                end = androidx.compose.ui.geometry.Offset(right, top + cornerLength),
                strokeWidth = strokeWidth
            )

            drawLine(
                color = cornerColor,
                start = androidx.compose.ui.geometry.Offset(left, bottom - cornerLength),
                end = androidx.compose.ui.geometry.Offset(left, bottom),
                strokeWidth = strokeWidth
            )
            drawLine(
                color = cornerColor,
                start = androidx.compose.ui.geometry.Offset(left, bottom),
                end = androidx.compose.ui.geometry.Offset(left + cornerLength, bottom),
                strokeWidth = strokeWidth
            )

            drawLine(
                color = cornerColor,
                start = androidx.compose.ui.geometry.Offset(right - cornerLength, bottom),
                end = androidx.compose.ui.geometry.Offset(right, bottom),
                strokeWidth = strokeWidth
            )
            drawLine(
                color = cornerColor,
                start = androidx.compose.ui.geometry.Offset(right, bottom - cornerLength),
                end = androidx.compose.ui.geometry.Offset(right, bottom),
                strokeWidth = strokeWidth
            )
        }

        Surface(
            modifier = Modifier
                .width(110.dp)
                .height(2.dp),
            color = Color.White.copy(alpha = 0.85f),
            shape = RoundedCornerShape(999.dp)
        ) {}
    }
}

@Composable
private fun ConfirmationPhaseContent(
    uiState: DeviceAuthUiState,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val device = uiState.deviceView ?: return
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = FilmanPrimary,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = t("device_auth.confirmation.title"),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = t("device_auth.confirmation.subtitle"),
            color = Color.Gray,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))

        Surface(
            color = Color(0xFF1E1E1E),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                InfoRow(t("device_auth.confirmation.device_label"), device.deviceName)
                InfoRow(t("device_auth.confirmation.code_label"), device.userCode)
                device.expiresAt?.let {
                    InfoRow(t("device_auth.confirmation.expires_at_label"), formatEpochSeconds(it))
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onApprove,
            colors = ButtonDefaults.buttonColors(containerColor = FilmanPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(t("device_auth.confirmation.approve"), fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onReject,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            border = BorderStroke(1.dp, Color.Gray),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(t("common.cancel"), fontSize = 16.sp)
        }
    }
}

@Composable
private fun SuccessPhaseContent(onClose: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF4CAF50),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = t("device_auth.success.title"),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = t("device_auth.success.subtitle"),
            color = Color.Gray,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onClose,
            colors = ButtonDefaults.buttonColors(containerColor = FilmanPrimary),
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(50.dp)
        ) {
            Text(t("common.close"), fontSize = 16.sp)
        }
    }
}

@Composable
private fun ErrorPhaseContent(
    errorMessage: String,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = Color(0xFFE53935),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = t("device_auth.error.title"),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = errorMessage,
            color = Color.Gray,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = FilmanPrimary),
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(50.dp)
        ) {
            Text(t("common.retry"), fontSize = 16.sp)
        }
        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onClose) {
            Text(t("common.close"), color = Color.Gray)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.Gray)
        Text(
            text = value,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End
        )
    }
}

private fun bindQrScanner(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    previewView: PreviewView,
    cameraProviderFuture: com.google.common.util.concurrent.ListenableFuture<ProcessCameraProvider>,
    analysisExecutor: ExecutorService,
    onDeviceCodeScanned: (String) -> Unit,
    onScannerMessage: (String?) -> Unit,
    invalidQrMessage: String,
    scanFailedMessage: String,
    cameraFailedMessage: String
) {
    val mainExecutor = ContextCompat.getMainExecutor(context)
    cameraProviderFuture.addListener(
        {
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder()
                .build()
                .also { it.surfaceProvider = previewView.surfaceProvider }

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analysis ->
                    analysis.setAnalyzer(
                        analysisExecutor,
                        QrCodeAnalyzer(
                            onDeviceCodeScanned = onDeviceCodeScanned,
                            onScannerMessage = onScannerMessage,
                            invalidQrMessage = invalidQrMessage,
                            scanFailedMessage = scanFailedMessage
                        )
                    )
                }

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis
                )
                onScannerMessage(null)
            } catch (_: Exception) {
                onScannerMessage(cameraFailedMessage)
            }
        },
        mainExecutor
    )
}

private class QrCodeAnalyzer(
    private val onDeviceCodeScanned: (String) -> Unit,
    private val onScannerMessage: (String?) -> Unit,
    private val invalidQrMessage: String,
    private val scanFailedMessage: String
) : ImageAnalysis.Analyzer {
    private val scanner = BarcodeScanning.getClient()
    private val hasScanned = AtomicBoolean(false)

    @ExperimentalGetImage
    override fun analyze(imageProxy: ImageProxy) {
        if (hasScanned.get()) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                val scannedValue = barcodes
                    .firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf(String::isNotBlank) }

                val deviceCode = scannedValue?.let(::normalizeScannedDeviceCode)
                if (!deviceCode.isNullOrBlank() && hasScanned.compareAndSet(false, true)) {
                    onScannerMessage(null)
                    onDeviceCodeScanned(deviceCode)
                } else if (!scannedValue.isNullOrBlank()) {
                    onScannerMessage(invalidQrMessage)
                }
            }
            .addOnFailureListener {
                if (!hasScanned.get()) {
                    onScannerMessage(scanFailedMessage)
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }
}

private fun normalizeScannedDeviceCode(rawValue: String): String? {
    val trimmedValue = rawValue.trim()
    if (trimmedValue.isBlank()) {
        return null
    }

    val parsedUri = runCatching { Uri.parse(trimmedValue) }.getOrNull()
    val isSupportedDeepLink = parsedUri?.scheme == "filman" &&
        parsedUri.host == "auth" &&
        parsedUri.path == "/device/confirm"

    if (!isSupportedDeepLink) {
        return null
    }

    return parsedUri
        .getQueryParameter(DEVICE_AUTHORIZATION_DEVICE_CODE_ARG)
        ?.takeIf(String::isNotBlank)
}

private fun Context.hasCameraPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
}

private fun formatEpochSeconds(epochSeconds: Long): String {
    val formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")
    return formatter.format(
        Instant.ofEpochSecond(epochSeconds)
            .atZone(ZoneId.systemDefault())
    )
}
