package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ImageUtils
import com.example.data.BodyProfile
import com.example.data.ClothingSize
import com.example.data.GarmentItem
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val TAG = "ArMirrorScreen"

@Composable
fun ArMirrorScreen(
    garments: List<GarmentItem>,
    selectedGarment: GarmentItem?,
    bodyProfile: BodyProfile,
    onSelectGarment: (GarmentItem) -> Unit,
    onCaptureToTryOn: (Bitmap, GarmentItem?) -> Unit,
    modifier: Modifier = Modifier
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
    var useStudioBackdrop by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var showFitGrid by remember { mutableStateOf(true) }
    var showOpacityControl by remember { mutableStateOf(false) }
    var cameraErrorText by remember { mutableStateOf<String?>(null) }

    // AR Garment overlay transform state
    var overlayOffsetX by remember { mutableFloatStateOf(0f) }
    var overlayOffsetY by remember { mutableFloatStateOf(80f) }
    var overlayScale by remember { mutableFloatStateOf(1.0f) }
    var overlayRotation by remember { mutableFloatStateOf(0f) }
    var overlayOpacity by remember { mutableFloatStateOf(0.88f) }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var captureInProgress by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            cameraErrorText = "Camera permission was denied. You can still preview overlays using Studio Photo mode."
        } else {
            cameraErrorText = null
            useStudioBackdrop = false
        }
    }

    // Dynamic AR size estimation based on scale factor and body profile
    val estimatedSizeLabel = remember(overlayScale, bodyProfile) {
        val baseIdx = ClothingSize.entries.indexOf(bodyProfile.recommendedSize).coerceAtLeast(0)
        val delta = when {
            overlayScale < 0.82f -> -1
            overlayScale > 1.24f -> 1
            else -> 0
        }
        ClothingSize.entries[(baseIdx + delta).coerceIn(0, ClothingSize.entries.lastIndex)].code
    }

    val fitRatioPct = remember(overlayScale) {
        val pct = (100 - ((kotlin.math.abs(overlayScale - 1.0f) * 38f).roundToInt())).coerceIn(72, 99)
        pct
    }

    fun resetOverlay() {
        overlayOffsetX = 0f
        overlayOffsetY = 80f
        overlayScale = 1.0f
        overlayRotation = 0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0E0D))
    ) {
        when {
            hasCameraPermission && !useStudioBackdrop -> {
                CameraPreviewLayer(
                    useFrontCamera = useFrontCamera,
                    onImageCaptureReady = { imageCapture = it },
                    onCameraError = { msg ->
                        cameraErrorText = msg
                        useStudioBackdrop = true
                    },
                    lifecycleOwner = lifecycleOwner
                )
            }

            useStudioBackdrop -> {
                // Interactive studio model backdrop when camera is unavailable or toggled off
                Image(
                    painter = painterResource(R.drawable.img_sample_model),
                    contentDescription = "Studio reference model backdrop for AR sizing preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            else -> {
                // Permission onboarding overlay
                PermissionRationaleView(
                    errorText = cameraErrorText,
                    onGrantCamera = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onUseStudioBackdrop = { useStudioBackdrop = true },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                )
            }
        }

        val mirrorActive = hasCameraPermission || useStudioBackdrop
        if (mirrorActive) {
            // Draggable, pinch-to-zoom, rotatable AR Garment Overlay
            selectedGarment?.let { garment ->
                val overlayModel: Any? = garment.overlayResId ?: garment.imageResId ?: garment.imagePath
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(garment.id) {
                            detectTransformGestures { _, pan, zoom, rotation ->
                                overlayOffsetX += pan.x
                                overlayOffsetY += pan.y
                                overlayScale = (overlayScale * zoom).coerceIn(0.45f, 2.2f)
                                overlayRotation += rotation
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = overlayModel,
                        contentDescription = "AR overlay for ${garment.name}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .graphicsLayer {
                                translationX = overlayOffsetX
                                translationY = overlayOffsetY
                                scaleX = overlayScale
                                scaleY = overlayScale
                                rotationZ = overlayRotation
                            }
                            .alpha(overlayOpacity)
                    )
                }
            }

            // Real-time AR Body Alignment & Sizing Bracket Grid
            if (showFitGrid) {
                ArFitGuideCanvas(
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Subtle top & bottom gradient scrims for crisp HUD contrast
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                        )
                    )
            )

            // Top HUD Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Live Size / Fit Badge
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF5AD49F))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "EST. SIZE $estimatedSizeLabel · $fitRatioPct% ALIGN",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                            Text(
                                text = if (useStudioBackdrop) "STUDIO GUIDE" else "LIVE AR · PINCH TO SIZE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD6CFC5)
                            )
                        }
                    }
                }

                // Right quick action buttons (48dp touch targets)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { showFitGrid = !showFitGrid },
                        modifier = Modifier.testTag("mirror_toggle_grid")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (showFitGrid) Color(0xFFB5654D) else Color.Black.copy(alpha = 0.5f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridOn,
                                contentDescription = stringResource(R.string.content_desc_toggle_grid),
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(9.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { showOpacityControl = !showOpacityControl },
                        modifier = Modifier.testTag("mirror_toggle_opacity")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (showOpacityControl) Color(0xFFB5654D) else Color.Black.copy(alpha = 0.5f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Adjust garment opacity",
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(9.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { resetOverlay() },
                        modifier = Modifier.testTag("mirror_reset_overlay")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.5f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.content_desc_reset_overlay),
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(9.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                }
            }

            // Optional Opacity Slider Panel
            AnimatedVisibility(
                visible = showOpacityControl,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 74.dp, start = 20.dp, end = 20.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "OPACITY ${(overlayOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.width(86.dp)
                        )
                        Slider(
                            value = overlayOpacity,
                            onValueChange = { overlayOpacity = it },
                            valueRange = 0.25f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFFAF8F5),
                                activeTrackColor = Color(0xFFB5654D)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Bottom Garment Carousel + Capture Controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(garments, key = { it.id }) { item ->
                        val isSelected = selectedGarment?.id == item.id
                        Surface(
                            modifier = Modifier
                                .size(62.dp)
                                .testTag("mirror_garment_${item.id}")
                                .clickable {
                                    onSelectGarment(item)
                                    resetOverlay()
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.92f),
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Color(0xFFB5654D) else Color.White.copy(alpha = 0.35f)
                            )
                        ) {
                            AsyncImage(
                                model = item.overlayResId ?: item.imageResId ?: item.imagePath,
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Toggle studio photo / camera live
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("mirror_toggle_source")
                            .clickable {
                                if (!hasCameraPermission) {
                                    permissionLauncher.launch(Manifest.permission.CAMERA)
                                } else {
                                    useStudioBackdrop = !useStudioBackdrop
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (useStudioBackdrop) Icons.Rounded.CameraAlt else Icons.Rounded.CenterFocusStrong,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (useStudioBackdrop) "Camera" else "Studio",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }

                    // Shutter -> Capture & open photorealistic AI Try-On
                    Surface(
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("mirror_capture_button")
                            .clickable(enabled = !captureInProgress) {
                                if (useStudioBackdrop || !hasCameraPermission) {
                                    scope.launch {
                                        val sample = ImageUtils.decodeScaledBitmapFromResource(
                                            context = context,
                                            resId = R.drawable.img_sample_model
                                        )
                                        if (sample != null) {
                                            onCaptureToTryOn(sample, selectedGarment)
                                        }
                                    }
                                } else {
                                    val capture = imageCapture ?: return@clickable
                                    captureInProgress = true
                                    capture.takePicture(
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                val raw = imageProxyToBitmap(image, useFrontCamera)
                                                image.close()
                                                captureInProgress = false
                                                if (raw != null) {
                                                    onCaptureToTryOn(raw, selectedGarment)
                                                }
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                Log.e(TAG, "Frame capture failed", exception)
                                                captureInProgress = false
                                                cameraErrorText = exception.localizedMessage
                                            }
                                        }
                                    )
                                }
                            },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.25f),
                        border = BorderStroke(3.dp, Color.White)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(6.dp)
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(Color(0xFFFAF8F5)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = stringResource(R.string.mirror_capture_tryon),
                                tint = Color(0xFF141413),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Flip Camera button
                    IconButton(
                        onClick = { useFrontCamera = !useFrontCamera },
                        enabled = hasCameraPermission && !useStudioBackdrop,
                        modifier = Modifier.testTag("mirror_flip_camera")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.content_desc_flip_camera),
                                tint = Color.White,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPreviewLayer(
    useFrontCamera: Boolean,
    onImageCaptureReady: (ImageCapture) -> Unit,
    onCameraError: (String) -> Unit,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner
) {
    val context = LocalContext.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var bindAttempt by remember { mutableIntStateOf(0) }
    var activeCameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var disposed by remember { mutableStateOf(false) }

    LaunchedEffect(useFrontCamera, bindAttempt) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            if (disposed) return@addListener
            try {
                val cameraProvider = providerFuture.get()
                activeCameraProvider = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val resolvedSelector = if (cameraProvider.hasCamera(selector)) {
                    selector
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, resolvedSelector, preview, capture)
                onImageCaptureReady(capture)
            } catch (e: Exception) {
                Log.e(TAG, "CameraX bind failed", e)
                onCameraError("Camera preview unavailable on this device. Switched to Studio Guide mode.")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            disposed = true
            try {
                activeCameraProvider?.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun ArFitGuideCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bracketColor = Color(0xFFFAF8F5).copy(alpha = 0.72f)
        val dashColor = Color(0xFFDB8D74).copy(alpha = 0.7f)
        val cornerLen = 36.dp.toPx()
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)

        val left = w * 0.14f
        val right = w * 0.86f
        val top = h * 0.22f
        val bottom = h * 0.76f

        // 4 AR viewfinder corners
        drawLine(bracketColor, Offset(left, top), Offset(left + cornerLen, top), stroke.width)
        drawLine(bracketColor, Offset(left, top), Offset(left, top + cornerLen), stroke.width)
        drawLine(bracketColor, Offset(right, top), Offset(right - cornerLen, top), stroke.width)
        drawLine(bracketColor, Offset(right, top), Offset(right, top + cornerLen), stroke.width)
        drawLine(bracketColor, Offset(left, bottom), Offset(left + cornerLen, bottom), stroke.width)
        drawLine(bracketColor, Offset(left, bottom), Offset(left, bottom - cornerLen), stroke.width)
        drawLine(bracketColor, Offset(right, bottom), Offset(right - cornerLen, bottom), stroke.width)
        drawLine(bracketColor, Offset(right, bottom), Offset(right, bottom - cornerLen), stroke.width)

        // Dashed shoulder alignment line
        val shoulderY = h * 0.34f
        drawLine(
            color = dashColor,
            start = Offset(w * 0.2f, shoulderY),
            end = Offset(w * 0.8f, shoulderY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
        )

        // Subtle torso guide oval
        drawOval(
            color = bracketColor.copy(alpha = 0.28f),
            topLeft = Offset(w * 0.24f, h * 0.31f),
            size = Size(w * 0.52f, h * 0.38f),
            style = Stroke(
                width = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 14f))
            )
        )
    }
}

@Composable
private fun PermissionRationaleView(
    errorText: String?,
    onGrantCamera: () -> Unit,
    onUseStudioBackdrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF24221F),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = null,
                tint = Color(0xFFDB8D74),
                modifier = Modifier
                    .padding(22.dp)
                    .size(38.dp)
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.mirror_camera_rationale_title),
            style = MaterialTheme.typography.headlineLarge,
            color = Color(0xFFFAF8F5),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = errorText ?: stringResource(R.string.mirror_camera_rationale_body),
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFCFC8BD),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Spacer(modifier = Modifier.height(26.dp))
        Button(
            onClick = onGrantCamera,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("grant_camera_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFAF8F5),
                contentColor = Color(0xFF141413)
            )
        ) {
            Text(
                text = stringResource(R.string.mirror_grant_camera),
                style = MaterialTheme.typography.labelLarge
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onUseStudioBackdrop,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("use_studio_backdrop_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFAF8F5))
        ) {
            Text(
                text = stringResource(R.string.mirror_use_studio_preview),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy, mirror: Boolean): Bitmap? {
    return try {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val rotation = image.imageInfo.rotationDegrees.toFloat()
        val matrix = Matrix().apply {
            postRotate(rotation)
            if (mirror) postScale(-1f, 1f)
        }
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    } catch (e: Exception) {
        Log.e(TAG, "Failed converting ImageProxy to Bitmap", e)
        null
    }
}
