package com.lumi.app.presentation.auth

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.lumi.app.R
import com.lumi.app.core.config.AppiumTestOverrides
import com.lumi.app.presentation.theme.LumiBackground
import com.lumi.app.presentation.theme.LumiOnSurface
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun ClientLoginQrScanner(
    onCode: (String) -> Unit,
    onDismiss: () -> Unit,
    onFailure: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val appiumConfig by AppiumTestOverrides.config.collectAsState()
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasCameraPermission = granted
            if (!granted) onFailure(context.getString(R.string.qr_camera_permission_denied))
        },
    )

    LaunchedEffect(appiumConfig.qrInjectionEnabled) {
        if (!appiumConfig.qrInjectionEnabled && !hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumiBackground)
            .semantics { contentDescription = "login_qr_scanner_sheet" },
    ) {
        if (appiumConfig.qrInjectionEnabled) {
            AppiumQrInjectionView(
                initialPayload = appiumConfig.qrPayload.orEmpty(),
                onCode = onCode,
            )
        } else if (hasCameraPermission) {
            val scanner = remember { BarcodeScanning.getClient() }
            val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
            val handled = remember { AtomicBoolean(false) }
            var boundCameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

            DisposableEffect(Unit) {
                onDispose {
                    boundCameraProvider?.unbindAll()
                    scanner.close()
                    analysisExecutor.shutdown()
                }
            }

            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = "login_qr_scan_frame" },
                factory = { viewContext ->
                    val previewView = PreviewView(viewContext)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(viewContext)
                    cameraProviderFuture.addListener(
                        {
                            val cameraProvider = cameraProviderFuture.get()
                            boundCameraProvider = cameraProvider
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also {
                                    it.setAnalyzer(analysisExecutor) { imageProxy ->
                                        analyzeQrFrame(
                                            imageProxy = imageProxy,
                                            scanner = scanner,
                                            handled = handled,
                                            onCode = onCode,
                                            onFailure = onFailure,
                                        )
                                    }
                                }

                            try {
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis,
                                )
                            } catch (e: Exception) {
                                onFailure(e.message ?: viewContext.getString(R.string.qr_scan_failed))
                            }
                        },
                        ContextCompat.getMainExecutor(viewContext),
                    )
                    previewView
                },
            )
        } else {
            Text(
                text = stringResource(R.string.qr_camera_permission_required),
                color = LumiOnSurface,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .semantics { contentDescription = "login_qr_scanner_close" },
        ) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cancel), tint = Color.White)
        }
    }
}

@Composable
private fun AppiumQrInjectionView(
    initialPayload: String,
    onCode: (String) -> Unit,
) {
    var payload by remember(initialPayload) { mutableStateOf(initialPayload) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp)
            .semantics { contentDescription = "login_qr_injection_view" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.appium_qr_injection_title),
            color = LumiOnSurface,
            modifier = Modifier.semantics { contentDescription = "login_qr_injection_title" },
        )
        OutlinedTextField(
            value = payload,
            onValueChange = { payload = it },
            label = { Text(stringResource(R.string.appium_qr_payload)) },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(top = 16.dp)
                .semantics { contentDescription = "login_qr_injection_input" },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
        Button(
            onClick = { onCode(payload.trim()) },
            enabled = payload.trim().isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(top = 16.dp)
                .semantics { contentDescription = "login_qr_injection_submit" },
        ) {
            Text(stringResource(R.string.appium_qr_inject))
        }
    }
}

private fun analyzeQrFrame(
    imageProxy: ImageProxy,
    scanner: BarcodeScanner,
    handled: AtomicBoolean,
    onCode: (String) -> Unit,
    onFailure: (String) -> Unit,
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }

    val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    scanner.process(image)
        .addOnSuccessListener { barcodes ->
            val rawValue = barcodes
                .firstOrNull { it.format == Barcode.FORMAT_QR_CODE && !it.rawValue.isNullOrBlank() }
                ?.rawValue
            if (rawValue != null && handled.compareAndSet(false, true)) {
                onCode(rawValue)
            }
        }
        .addOnFailureListener { error ->
            if (handled.compareAndSet(false, true)) {
                onFailure(error.message ?: "QR scan failed")
            }
        }
        .addOnCompleteListener {
            imageProxy.close()
        }
}
