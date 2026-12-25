package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Doorbell
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Apartment
import com.example.data.GuestPass
import com.example.data.PassStatus
import com.example.data.VisitorCategory
import com.example.ui.components.CameraHudReticleOverlay
import com.example.ui.components.ConsoleCard
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.LiveGateCameraPreview
import com.example.ui.components.StatusPill
import com.example.ui.components.captureCameraBitmap
import com.example.ui.components.decodeBitmapFromUri
import com.example.ui.components.riskColors
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CarbonNavyContainer
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepInputSurface
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnPrimary
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AiScanUiState
import com.example.viewmodel.ConsoleUiState

@Composable
fun GateMonitorScreen(
    uiState: ConsoleUiState,
    apartments: List<Apartment>,
    activePasses: List<GuestPass>,
    onAnalyzeBitmap: (android.graphics.Bitmap) -> Unit,
    onSelectTargetUnit: (String) -> Unit,
    onSendAnalysisRequest: (String, com.example.data.AiFrameAnalysis) -> Unit,
    onSendQuickIntercom: (String, VisitorCategory, String) -> Unit,
    onVerifyPinOrQr: (String) -> Unit,
    onResetAiScan: () -> Unit,
    onClearPinFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraHardwareAvailable by remember { mutableStateOf(true) }
    var cameraCaptureError by remember { mutableStateOf<String?>(null) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) cameraHardwareAvailable = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bitmap = decodeBitmapFromUri(context, uri)
            if (bitmap != null) {
                cameraCaptureError = null
                onAnalyzeBitmap(bitmap)
            } else {
                cameraCaptureError = "Seçilen görsel okunamadı."
            }
        }
    }

    var kioskModeIndex by remember { mutableIntStateOf(0) } // 0: PIN/QR, 1: Hızlı Zil
    var pinInput by remember { mutableStateOf("") }
    var intercomNote by remember { mutableStateOf("") }
    var intercomCategory by remember { mutableStateOf(VisitorCategory.VISITOR) }

    val availableUnits = remember(apartments) {
        val units = apartments.map { it.unitLabel }.distinct()
        if (units.isEmpty()) listOf("A-12", "B-04", "C-08") else units
    }
    val effectiveUnit = if (uiState.selectedTargetUnit in availableUnits) {
        uiState.selectedTargetUnit
    } else {
        availableUnits.first()
    }

    val barrierAccent by animateColorAsState(
        targetValue = if (uiState.barrierOpen) EmeraldSignal else TelemetryCyan,
        animationSpec = spring(),
        label = "barrier_accent"
    )
    val barrierContainer by animateColorAsState(
        targetValue = if (uiState.barrierOpen) EmeraldContainer else CarbonNavyContainer,
        animationSpec = spring(),
        label = "barrier_container"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Live Barrier Telemetry Banner
        item {
            ConsoleCard(
                borderColor = barrierAccent.copy(alpha = 0.65f),
                containerColor = barrierContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = barrierAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, barrierAccent.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = if (uiState.barrierOpen) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            contentDescription = if (uiState.barrierOpen) {
                                stringResource(R.string.barrier_open)
                            } else {
                                stringResource(R.string.barrier_closed)
                            },
                            tint = barrierAccent,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.barrierStatusTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = barrierAccent
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = uiState.barrierDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 2. AI Camera HUD Card
        item {
            val standbyPreview = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_camera_standby_1798127202600)
            } else null
            val isAnalyzing = uiState.aiScanState is AiScanUiState.Analyzing

            ConsoleCard(borderColor = if (isAnalyzing) TelemetryCyan else ConsoleBorder) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Giriş AI Kamera Monitörü",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Plaka, kargo, ziyaretçi ve şüpheli durum taraması",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        StatusPill(
                            text = if (isAnalyzing) "ANALİZ" else if (hasCameraPermission && cameraHardwareAvailable) "CANLI" else "HAZIR",
                            accentColor = if (isAnalyzing) TelemetryCyan else EmeraldSignal,
                            containerColor = ObsidianCanvas
                        )
                    }

                    // Camera Viewport / Standby Art
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ObsidianCanvas)
                    ) {
                        if (hasCameraPermission && cameraHardwareAvailable) {
                            LiveGateCameraPreview(
                                imageCapture = imageCapture,
                                modifier = Modifier.fillMaxSize(),
                                onCameraUnavailable = { cameraHardwareAvailable = false }
                            )
                        } else {
                            AsyncImage(
                                model = R.drawable.img_camera_standby_1798127202600,
                                contentDescription = stringResource(R.string.cd_camera_standby),
                                placeholder = standbyPreview,
                                error = standbyPreview,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                ObsidianCanvas.copy(alpha = 0.4f),
                                                ObsidianCanvas.copy(alpha = 0.8f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (!hasCameraPermission) {
                                        "Canlı kamera için izin verin veya galeriden araç/ziyaretçi fotoğrafı seçin"
                                    } else {
                                        "Cihazda canlı kamera bulunamadı — Fotoğraftan AI Tarama aktif"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                if (!hasCameraPermission) {
                                    OutlinedButton(
                                        onClick = {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        },
                                        modifier = Modifier.testTag("grant_camera_button"),
                                        border = BorderStroke(1.dp, EmeraldSignal)
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, null, tint = EmeraldSignal, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.grant_camera_permission), color = EmeraldSignal)
                                    }
                                }
                            }
                        }

                        CameraHudReticleOverlay(
                            accentColor = if (isAnalyzing) TelemetryCyan else EmeraldSignal.copy(alpha = 0.85f),
                            isScanning = isAnalyzing
                        )

                        // Bottom HUD telemetry strip
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(ObsidianCanvas.copy(alpha = 0.65f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CAM-01 • ANA GİRİŞ BARİYERİ",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetryCyan
                            )
                            Text(
                                text = "GEMINI VISION AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSignal
                            )
                        }
                    }

                    if (cameraCaptureError != null) {
                        Text(
                            text = cameraCaptureError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert
                        )
                    }

                    // Primary Scan Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!hasCameraPermission) {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                } else if (cameraHardwareAvailable) {
                                    cameraCaptureError = null
                                    captureCameraBitmap(
                                        context = context,
                                        imageCapture = imageCapture,
                                        onCaptured = onAnalyzeBitmap,
                                        onError = { err -> cameraCaptureError = err }
                                    )
                                } else {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            },
                            enabled = !isAnalyzing,
                            modifier = Modifier
                                .weight(1.2f)
                                .height(50.dp)
                                .testTag("capture_analyze_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSignal,
                                contentColor = EmeraldOnPrimary
                            )
                        ) {
                            if (isAnalyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = EmeraldOnPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Taranıyor...", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(Icons.Filled.CameraAlt, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("AI Kamera Tara", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isAnalyzing,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("pick_photo_scan_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.7f))
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, null, tint = TelemetryCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.pick_photo_scan),
                                color = TelemetryCyan,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // AI Analysis Result Area
                    AnimatedContent(
                        targetState = uiState.aiScanState,
                        label = "ai_scan_result"
                    ) { scanState ->
                        when (scanState) {
                            AiScanUiState.Idle -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = DeepInputSurface,
                                    border = BorderStroke(1.dp, ConsoleBorder)
                                ) {
                                    Text(
                                        text = "Kameradan kare çekin veya galeriden araç/ziyaretçi/kargo fotoğrafı seçerek gerçek Gemini AI plaka & güvenlik analizini çalıştırın.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            AiScanUiState.Analyzing -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CyanContainer.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = TelemetryCyan,
                                            strokeWidth = 2.5.dp
                                        )
                                        Column {
                                            Text(
                                                text = "Yapay Zeka Görüntüyü Analiz Ediyor...",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = TelemetryCyan
                                            )
                                            Text(
                                                text = "Plaka, kargo, kişi sayısı ve risk düzeyi çıkarılıyor",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            is AiScanUiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CrimsonContainer,
                                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Filled.ErrorOutline, null, tint = CrimsonAlert, modifier = Modifier.size(20.dp))
                                            Text(
                                                text = "AI Analiz Hatası",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = CrimsonAlert
                                            )
                                        }
                                        Text(
                                            text = scanState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        OutlinedButton(
                                            onClick = onResetAiScan,
                                            border = BorderStroke(1.dp, CrimsonAlert)
                                        ) {
                                            Icon(Icons.Filled.Refresh, null, tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Temizle", color = CrimsonAlert)
                                        }
                                    }
                                }
                            }

                            is AiScanUiState.Result -> {
                                val analysis = scanState.analysis
                                val (riskAccent, riskBg) = riskColors(analysis.riskLevel)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = DeepInputSurface,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (scanState.autoOpened) EmeraldSignal else riskAccent.copy(alpha = 0.7f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusPill(
                                                text = analysis.category.labelTr.uppercase(),
                                                accentColor = TelemetryCyan,
                                                containerColor = CyanContainer
                                            )
                                            StatusPill(
                                                text = analysis.riskLevel.labelTr.uppercase(),
                                                accentColor = riskAccent,
                                                containerColor = riskBg
                                            )
                                        }

                                        if (!analysis.detectedPlate.isNullOrBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                LicensePlateBadge(plate = analysis.detectedPlate)
                                                if (scanState.autoOpened) {
                                                    StatusPill(
                                                        text = "KAYITLI • OTO GEÇİŞ",
                                                        accentColor = EmeraldSignal,
                                                        containerColor = EmeraldContainer
                                                    )
                                                } else {
                                                    Text(
                                                        text = "Kayıtlı listede yok",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = AmberWarning
                                                    )
                                                }
                                            }
                                        }

                                        Text(
                                            text = analysis.summaryTr,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )

                                        if (!analysis.courierOrContext.isNullOrBlank()) {
                                            Text(
                                                text = "Bağlam: ${analysis.courierOrContext} • Kişi: ${analysis.personCount}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }

                                        if (!scanState.autoOpened && !scanState.requestSent) {
                                            Text(
                                                text = "Onay gönderilecek daireyi seçin:",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TextSecondary
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(availableUnits) { unit ->
                                                    FilterChip(
                                                        selected = unit == effectiveUnit,
                                                        onClick = { onSelectTargetUnit(unit) },
                                                        label = { Text(unit, fontFamily = MonoFontFamily) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = EmeraldContainer,
                                                            selectedLabelColor = EmeraldSignal
                                                        )
                                                    )
                                                }
                                            }
                                            Button(
                                                onClick = { onSendAnalysisRequest(effectiveUnit, analysis) },
                                                enabled = !uiState.isBusy,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("send_ai_request_button"),
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = TelemetryCyan,
                                                    contentColor = ObsidianCanvas
                                                )
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text("Daire $effectiveUnit Sakini Onayına Gönder", fontWeight = FontWeight.Bold)
                                            }
                                        } else if (scanState.requestSent) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Filled.CheckCircle, null, tint = EmeraldSignal, modifier = Modifier.size(18.dp))
                                                Text(
                                                    text = "Daire $effectiveUnit için onay bildirimi iletildi. Daire Sakini sekmesinden onaylayabilirsiniz.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = EmeraldSignal
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Kiosk PIN / QR Verification & Quick Intercom Module
        item {
            ConsoleCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = kioskModeIndex == 0,
                            onClick = { kioskModeIndex = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            icon = { Icon(Icons.Filled.QrCodeScanner, null, modifier = Modifier.size(18.dp)) }
                        ) {
                            Text("PIN / QR Girişi")
                        }
                        SegmentedButton(
                            selected = kioskModeIndex == 1,
                            onClick = { kioskModeIndex = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            icon = { Icon(Icons.Filled.Doorbell, null, modifier = Modifier.size(18.dp)) }
                        ) {
                            Text("Hızlı Daire Zili")
                        }
                    }

                    if (kioskModeIndex == 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Misafir veya kuryenin 6 haneli tek kullanımlık PIN kodunu tuşlayın:",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

                            // PIN Display
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = DeepInputSurface,
                                border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = pinInput.padEnd(6, '•').chunked(3).joinToString("  "),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontFamily = MonoFontFamily,
                                    color = if (pinInput.isEmpty()) TextSecondary else TelemetryCyan
                                )
                            }

                            // Active pass quick hint chips (for effortless live demo!)
                            val livePasses = activePasses.filter { it.status == PassStatus.ACTIVE.name }
                            if (livePasses.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Aktif QR/PIN geçişleri (hızlı test için dokunun):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(livePasses, key = { it.id }) { pass ->
                                            FilterChip(
                                                selected = pinInput == pass.pinCode,
                                                onClick = {
                                                    pinInput = pass.pinCode
                                                    onClearPinFeedback()
                                                },
                                                label = {
                                                    Text(
                                                        "${pass.pinCode} • ${pass.guestName} (${pass.apartmentUnit})",
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Tactile Numeric Keypad (48dp+ touch targets)
                            val rows = listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9"),
                                listOf("C", "0", "DEL")
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                rows.forEach { rowKeys ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowKeys.forEach { key ->
                                            Surface(
                                                onClick = {
                                                    onClearPinFeedback()
                                                    when (key) {
                                                        "C" -> pinInput = ""
                                                        "DEL" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                                        else -> if (pinInput.length < 6) pinInput += key
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp),
                                                shape = RoundedCornerShape(12.dp),
                                                color = DeepInputSurface,
                                                border = BorderStroke(1.dp, ConsoleBorder)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    if (key == "DEL") {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                            contentDescription = "Sil",
                                                            tint = TextSecondary,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    } else {
                                                        Text(
                                                            text = key,
                                                            style = MaterialTheme.typography.titleLarge,
                                                            fontFamily = MonoFontFamily,
                                                            color = if (key == "C") AmberWarning else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    onVerifyPinOrQr(pinInput)
                                    pinInput = ""
                                },
                                enabled = pinInput.length == 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("verify_pin_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldSignal,
                                    contentColor = EmeraldOnPrimary
                                )
                            ) {
                                Icon(Icons.Filled.Shield, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("PIN / QR Kodunu Doğrula ve Kapıyı Aç", fontWeight = FontWeight.Bold)
                            }

                            uiState.pinFeedback?.let { feedback ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (feedback.success) EmeraldContainer else CrimsonContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        if (feedback.success) EmeraldSignal else CrimsonAlert
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (feedback.success) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                                            contentDescription = null,
                                            tint = if (feedback.success) EmeraldSignal else CrimsonAlert,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = feedback.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Quick Intercom Call to Apartment
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Ziyaretçi veya kurye için doğrudan hedef daireye onay bildirimi gönderin:",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(availableUnits) { unit ->
                                    FilterChip(
                                        selected = unit == effectiveUnit,
                                        onClick = { onSelectTargetUnit(unit) },
                                        label = { Text("Daire $unit", fontFamily = MonoFontFamily) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(VisitorCategory.VISITOR, VisitorCategory.COURIER).forEach { cat ->
                                    FilterChip(
                                        selected = intercomCategory == cat,
                                        onClick = { intercomCategory = cat },
                                        label = { Text(cat.labelTr) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = intercomNote,
                                onValueChange = { intercomNote = it.take(120) },
                                label = { Text("Kısa not (ör. Kargo teslimatı / Misafir)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("intercom_note_input")
                            )

                            Button(
                                onClick = {
                                    onSendQuickIntercom(effectiveUnit, intercomCategory, intercomNote)
                                    intercomNote = ""
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("ring_intercom_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberWarning,
                                    contentColor = ObsidianCanvas
                                )
                            ) {
                                Icon(Icons.Filled.Doorbell, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Daire $effectiveUnit Ziline Bildirim Gönder", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
