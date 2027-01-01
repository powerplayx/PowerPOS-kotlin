package com.powerpos.mobile.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.powerpos.mobile.domain.BarcodeDecoder
import com.powerpos.mobile.domain.ProductCode
import com.powerpos.mobile.ui.i18n.Text
import com.powerpos.mobile.ui.theme.Brand
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Full-screen camera scanner for product barcodes and QR codes. The camera
 * stream stays local and decoding runs on-device with ZXing through
 * [BarcodeDecoder]; every result is passed back as plain product-code text.
 * Manual entry stays available when camera permission is denied or no camera
 * can be started.
 */
@Composable
fun BarcodeScannerScreen(
    onCodeScanned: (String) -> Unit,
    onEnterManually: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val delivered = remember { AtomicBoolean(false) }
    val active = remember { AtomicBoolean(true) }
    val providerRef = remember { AtomicReference<ProcessCameraProvider?>(null) }
    val cameraState = remember { mutableStateOf<Camera?>(null) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            keepScreenOn = true
        }
    }
    var hasPermission by remember { mutableStateOf(hasCameraPermission(context)) }
    var cameraStarted by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var torchAvailable by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = hasCameraPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            active.set(false)
            cameraState.value?.cameraControl?.enableTorch(false)
            providerRef.get()?.unbindAll()
            analysisExecutor.shutdownNow()
            previewView.keepScreenOn = false
        }
    }

    LaunchedEffect(hasPermission, lifecycleOwner) {
        if (!hasPermission) {
            providerRef.get()?.unbindAll()
            cameraState.value = null
            cameraStarted = false
            torchAvailable = false
            torchOn = false
            return@LaunchedEffect
        }

        cameraStarted = false
        cameraError = null
        try {
            val provider = awaitCameraProvider(context)
            providerRef.set(provider)
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                            ),
                        )
                        .build(),
                )
                .build()
            val analyzer = BarcodeAnalyzer(
                mainExecutor = mainExecutor,
                onCode = { code ->
                    if (active.get() && delivered.compareAndSet(false, true)) onCodeScanned(code)
                },
            )
            analysis.setAnalyzer(analysisExecutor, analyzer)
            provider.unbindAll()
            val boundCamera = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                analysis,
            )
            cameraState.value = boundCamera
            torchAvailable = boundCamera.cameraInfo.hasFlashUnit()
            torchOn = false
            cameraStarted = true
            boundCamera.cameraControl.enableTorch(false)
        } catch (_: Exception) {
            cameraState.value = null
            torchAvailable = false
            cameraStarted = false
            cameraError = "The camera could not be started."
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasPermission && cameraError == null) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)))
        }

        // Honor/HarmonyOS dialogs can report no navigation-bar inset in
        // edge-to-edge mode. Reserve a fixed footer inset, as the other
        // full-screen dialogs do, so manual entry stays reachable.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close camera scanner", tint = Color.White)
                }
                Text(
                    "Scan barcode or QR",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (cameraStarted && torchAvailable) {
                    IconButton(
                        onClick = {
                            val camera = cameraState.value ?: return@IconButton
                            val next = !torchOn
                            torchOn = next
                            camera.cameraControl.enableTorch(next)
                        },
                    ) {
                        Icon(
                            if (torchOn) Icons.Outlined.FlashOff else Icons.Outlined.FlashOn,
                            contentDescription = if (torchOn) "Turn flashlight off" else "Turn flashlight on",
                            tint = Color.White,
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    !hasPermission -> CameraPermissionPanel(
                        onAllow = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        onOpenSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}"),
                            )
                            runCatching { context.startActivity(intent) }
                        },
                    )
                    cameraError != null -> CameraMessagePanel(message = cameraError.orEmpty())
                    !cameraStarted -> StartingCameraPanel()
                    else -> ScanGuide()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 56.dp),
                contentAlignment = Alignment.Center,
            ) {
                Button(
                    onClick = onEnterManually,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Brand,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.height(48.dp).widthIn(min = 200.dp, max = 360.dp),
                ) {
                    Text("Enter code manually")
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionPanel(
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Outlined.CameraAlt,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(52.dp),
            )
            Text(
                "Camera permission is needed to scan barcodes.",
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onAllow,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Brand,
                    contentColor = Color.White,
                ),
            ) {
                Text("Allow camera")
            }
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            ) {
                Text("Open settings")
            }
        }
    }
}

@Composable
private fun CameraMessagePanel(message: String) {
    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
        Text(
            message,
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StartingCameraPanel() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Brand, modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
            Spacer(Modifier.height(12.dp))
            Text("Starting camera…", color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ScanGuide() {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val frameWidth = minOf(maxWidth * 0.78f, maxHeight * 0.58f * 1.45f, 560.dp)
        val frameHeight = frameWidth / 1.45f
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ScanReticle(modifier = Modifier.size(frameWidth, frameHeight))
            Spacer(Modifier.height(14.dp))
            Text(
                "Point the camera at the product barcode or QR code.",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ScanReticle(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val corner = minOf(size.width, size.height) * 0.16f
        val strokeWidth = 4.dp.toPx()
        val radius = 20.dp.toPx()
        drawRoundRect(
            color = Color.White.copy(alpha = 0.35f),
            cornerRadius = CornerRadius(radius),
            style = Stroke(width = 1.dp.toPx()),
        )
        drawLine(Brand, Offset(0f, corner), Offset(0f, 0f), strokeWidth, StrokeCap.Round)
        drawLine(Brand, Offset(0f, 0f), Offset(corner, 0f), strokeWidth, StrokeCap.Round)
        drawLine(Brand, Offset(size.width - corner, 0f), Offset(size.width, 0f), strokeWidth, StrokeCap.Round)
        drawLine(Brand, Offset(size.width, 0f), Offset(size.width, corner), strokeWidth, StrokeCap.Round)
        drawLine(Brand, Offset(0f, size.height - corner), Offset(0f, size.height), strokeWidth, StrokeCap.Round)
        drawLine(Brand, Offset(0f, size.height), Offset(corner, size.height), strokeWidth, StrokeCap.Round)
        drawLine(Brand, Offset(size.width - corner, size.height), Offset(size.width, size.height), strokeWidth, StrokeCap.Round)
        drawLine(Brand, Offset(size.width, size.height - corner), Offset(size.width, size.height), strokeWidth, StrokeCap.Round)
    }
}

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private suspend fun awaitCameraProvider(context: Context): ProcessCameraProvider =
    suspendCancellableCoroutine { continuation ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { if (continuation.isActive) continuation.resume(it) }
                    .onFailure { if (continuation.isActive) continuation.resumeWithException(it) }
            },
            ContextCompat.getMainExecutor(context),
        )
        continuation.invokeOnCancellation { future.cancel(true) }
    }

/**
 * Reads only the luminance plane from CameraX frames, then decodes off the
 * main thread. Frames are closed on every path so CameraX can keep producing
 * preview frames.
 */
private class BarcodeAnalyzer(
    private val mainExecutor: Executor,
    private val onCode: (String) -> Unit,
    private val decoder: BarcodeDecoder = BarcodeDecoder(),
) : ImageAnalysis.Analyzer {
    private val delivered = AtomicBoolean(false)
    private var lastDecodeAt = 0L

    override fun analyze(image: ImageProxy) {
        try {
            if (delivered.get()) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastDecodeAt < DECODE_INTERVAL_MS) return
            lastDecodeAt = now
            val plane = image.planes.firstOrNull() ?: return
            val luminance = plane.toLuminance(image.width, image.height)
            val code = decoder.decode(
                luminance = luminance,
                width = image.width,
                height = image.height,
                rotationDegrees = image.imageInfo.rotationDegrees,
            )
            if (!code.isNullOrBlank() && delivered.compareAndSet(false, true)) {
                val normalized = ProductCode.normalize(code)
                if (normalized.isEmpty()) {
                    delivered.set(false)
                } else {
                    mainExecutor.execute { onCode(normalized) }
                }
            }
        } catch (_: Exception) {
            // Ignore malformed frames and keep the preview and scanner alive.
        } finally {
            image.close()
        }
    }

    private companion object {
        const val DECODE_INTERVAL_MS = 180L
    }
}

private fun ImageProxy.PlaneProxy.toLuminance(width: Int, height: Int): ByteArray {
    val output = ByteArray(width * height)
    val source = buffer.duplicate()
    val stride = rowStride
    val step = pixelStride
    if (step == 1) {
        for (row in 0 until height) {
            source.position(row * stride)
            source.get(output, row * width, width)
        }
    } else {
        for (row in 0 until height) {
            for (column in 0 until width) {
                output[row * width + column] = source.get(row * stride + column * step)
            }
        }
    }
    return output
}
