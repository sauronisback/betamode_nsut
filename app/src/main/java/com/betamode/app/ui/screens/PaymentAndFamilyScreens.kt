package com.betamode.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.betamode.app.safety.GeneralHelperAuditStore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.betamode.app.R
import com.betamode.app.accessibility.BetaModeAccessibilityService
import com.betamode.app.data.BetaModePrefs
import com.betamode.app.data.LanguageCatalog
import com.betamode.app.data.ScamShieldState
import com.betamode.app.payment.PaymentVoiceCoachService
import com.betamode.app.privacy.PrivacyAuditStore
import com.betamode.app.ui.components.BetaBackCircleButton
import com.betamode.app.ui.components.BetaBadgeIllustration
import com.betamode.app.ui.components.BetaDemoBanner
import com.betamode.app.ui.components.BetaPinPad
import com.betamode.app.ui.components.BetaPrimaryButton
import com.betamode.app.ui.components.BetaSecondaryButton
import com.betamode.app.ui.theme.BetaColors
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

// P1: Practice Hub
@Composable
fun PracticeHubScreen(
    onBack: () -> Unit,
    onOpenQrDemo: () -> Unit,
    onOpenScamDrill: () -> Unit,
    onOpenRealPayGuide: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        BetaBackCircleButton(onClick = onBack)
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.pay_title), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Text(stringResource(R.string.pay_sub), fontSize = 17.sp, color = BetaColors.InkMuted)
        Spacer(Modifier.height(20.dp))

        PracticeOptionCard(
            icon = Icons.Outlined.QrCodeScanner,
            iconBg = BetaColors.AmberMist,
            iconTint = BetaColors.AmberInk,
            cardBg = BetaColors.Surface,
            title = stringResource(R.string.pay_qr),
            subtitle = stringResource(R.string.pay_qr_roman),
            onClick = onOpenQrDemo,
        )
        Spacer(Modifier.height(14.dp))
        PracticeOptionCard(
            icon = Icons.Outlined.Security,
            iconBg = BetaColors.Surface,
            iconTint = BetaColors.Danger,
            cardBg = BetaColors.DangerMist,
            title = stringResource(R.string.pay_scam),
            subtitle = stringResource(R.string.pay_scam_caption),
            onClick = onOpenScamDrill,
        )
        Spacer(Modifier.height(14.dp))
        PracticeOptionCard(
            icon = Icons.Outlined.VolumeUp,
            iconBg = BetaColors.Surface,
            iconTint = BetaColors.Success,
            cardBg = BetaColors.SuccessMist,
            title = stringResource(R.string.pay_real),
            subtitle = stringResource(R.string.pay_real_caption),
            onClick = onOpenRealPayGuide,
        )
    }
}

@Composable
private fun PracticeOptionCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    cardBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 15.sp, color = BetaColors.InkMuted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = BetaColors.InkMuted)
        }
    }
}

// P2a: Camera Explainer
@Composable
fun CameraExplainerScreen(onBack: () -> Unit, onOpenCamera: () -> Unit) {
    val context = LocalContext.current
    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        onOpenCamera()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) { BetaBackCircleButton(onClick = onBack) }
        Spacer(Modifier.height(14.dp))
        BetaDemoBanner()
        Spacer(Modifier.weight(1f))
        BetaBadgeIllustration(
            icon = Icons.Outlined.PhotoCamera,
            tint = BetaColors.Primary,
            containerColor = BetaColors.BlueMist,
        )
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.camera_title), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.camera_sub), fontSize = 18.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.camera_note), fontSize = 15.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        BetaPrimaryButton(
            text = stringResource(R.string.camera_open),
            showArrowCircle = true,
            onClick = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) onOpenCamera() else camPermLauncher.launch(Manifest.permission.CAMERA)
            },
        )
    }
}

// P2b: QR Scanning (Live CameraX + ML Kit OR instant Demo Scan without printed QR!)
@Composable
fun QrScanningScreen(
    onBack: () -> Unit,
    onScanned: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    var scannedOnce by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) { BetaBackCircleButton(onClick = onBack) }
        Spacer(Modifier.height(10.dp))
        BetaDemoBanner()
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.qr_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Text(stringResource(R.string.qr_title_roman), fontSize = 15.sp, color = BetaColors.InkMuted)
        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF2E404D)),
            contentAlignment = Alignment.Center,
        ) {
            if (hasCam) {
                val executor = remember { Executors.newSingleThreadExecutor() }
                val scanner = remember { BarcodeScanning.getClient() }
                DisposableEffect(Unit) {
                    onDispose {
                        executor.shutdown()
                        scanner.close()
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                        providerFuture.addListener({
                            val provider = providerFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { imgAnalysis ->
                                    imgAnalysis.setAnalyzer(executor) { imageProxy ->
                                        val mediaImage = imageProxy.image
                                        if (mediaImage != null && !scannedOnce) {
                                            val input = InputImage.fromMediaImage(
                                                mediaImage,
                                                imageProxy.imageInfo.rotationDegrees,
                                            )
                                            scanner.process(input)
                                                .addOnSuccessListener { barcodes ->
                                                    val raw = barcodes.firstOrNull()?.rawValue
                                                    if (!raw.isNullOrBlank() && !scannedOnce) {
                                                        scannedOnce = true
                                                        val parsedName = Regex("""pn=([^&]+)""")
                                                            .find(raw)?.groupValues?.getOrNull(1)
                                                            ?.replace("%20", " ")
                                                            ?: "Beti (Demo)"
                                                        onScanned(parsedName)
                                                    }
                                                }
                                                .addOnCompleteListener { imageProxy.close() }
                                        } else {
                                            imageProxy.close()
                                        }
                                    }
                                }
                            runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis,
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Crisp viewfinder corner overlay + sample QR icon
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .border(3.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (!hasCam) {
                    Icon(
                        imageVector = Icons.Outlined.QrCode2,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(130.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        // Primary 1-tap Demo Scan button — works with ZERO printed QR needed!
        BetaPrimaryButton(
            text = stringResource(R.string.qr_demo_scan),
            leadingIcon = Icons.Outlined.QrCodeScanner,
            onClick = {
                if (!scannedOnce) {
                    scannedOnce = true
                    onScanned("Beti (Demo)")
                }
            },
        )
    }
}

// P2c: Recipient & Amount
@Composable
fun RecipientAmountScreen(
    recipientName: String,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) { BetaBackCircleButton(onClick = onBack) }
        Spacer(Modifier.height(12.dp))
        BetaDemoBanner()
        Spacer(Modifier.weight(1f))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = BetaColors.Surface,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(BetaColors.BlueMist),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.PersonOutline, contentDescription = null, tint = BetaColors.TitleNavy, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.sending_to), fontSize = 15.sp, color = BetaColors.InkMuted)
                Spacer(Modifier.height(4.dp))
                Text(recipientName, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.demo_amount), fontSize = 48.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                Text(stringResource(R.string.fake_amount), fontSize = 15.sp, color = BetaColors.InkMuted)
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.read_first), fontSize = 16.sp, color = BetaColors.Ink)
        Spacer(Modifier.weight(1f))

        BetaPrimaryButton(text = stringResource(R.string.continue_btn), showArrowCircle = true, onClick = onContinue)
        Spacer(Modifier.height(12.dp))
        BetaSecondaryButton(text = stringResource(R.string.cancel), onClick = onBack)
    }
}

// P2d: Fake PIN
@Composable
fun FakePinScreen(onBack: () -> Unit, onPinDone: () -> Unit) {
    var pin by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) { BetaBackCircleButton(onClick = onBack) }
        Spacer(Modifier.height(10.dp))
        BetaDemoBanner()
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.fake_pin_title), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.fake_pin_sub), fontSize = 15.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))

        BetaPinPad(
            pinLength = pin.length,
            onDigit = { d ->
                if (pin.length < 4) {
                    pin += d
                }
            },
            onBackspace = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
        )

        Spacer(Modifier.height(18.dp))
        BetaPrimaryButton(
            text = if (pin.length == 4) stringResource(R.string.continue_btn) else stringResource(R.string.pin_need_digits),
            enabled = pin.length == 4,
            showArrowCircle = pin.length == 4,
            onClick = onPinDone,
        )
    }
}

// P2e: Demo Receipt
@Composable
fun DemoReceiptScreen(
    recipientName: String,
    onGoHome: () -> Unit,
    onPracticeAgain: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        BetaDemoBanner()
        Spacer(Modifier.weight(1f))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = BetaColors.SuccessMist,
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BetaBadgeIllustration(
                    icon = Icons.Outlined.Check,
                    tint = BetaColors.Success,
                    containerColor = BetaColors.Surface,
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.receipt_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                Text(stringResource(R.string.demo_amount), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                Spacer(Modifier.height(12.dp))
                ReceiptLine(stringResource(R.string.receipt_to), recipientName)
                ReceiptLine(stringResource(R.string.receipt_money), stringResource(R.string.receipt_fake))
                ReceiptLine(stringResource(R.string.receipt_label), stringResource(R.string.receipt_value))
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.practice_done), fontSize = 16.sp, color = BetaColors.InkMuted)
        Spacer(Modifier.weight(1f))
        BetaPrimaryButton(text = stringResource(R.string.go_home_roman), leadingIcon = Icons.Outlined.Home, onClick = onGoHome)
        Spacer(Modifier.height(12.dp))
        BetaSecondaryButton(text = stringResource(R.string.practice_again), leadingIcon = Icons.Outlined.Refresh, onClick = onPracticeAgain)
    }
}

@Composable
private fun ReceiptLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 16.sp, color = BetaColors.InkMuted)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
    }
}

// P3 & P3b: Real Payment Voice Guide
@Composable
fun RealPaymentVoiceGuideScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var coachRunning by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        startVoiceCoachAndOpenUpi(context)
        coachRunning = true
    }

    if (coachRunning) {
        // P3b Active Voice Guide Screen
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF3E4A52))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = BetaColors.Surface,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.VolumeUp, contentDescription = null, tint = BetaColors.Primary)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.notif_title), fontSize = 14.sp, color = BetaColors.InkMuted)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.notif_text), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BetaSecondaryButton(
                            text = stringResource(R.string.notif_repeat),
                            onClick = {
                                context.startService(
                                    Intent(context, PaymentVoiceCoachService::class.java)
                                        .setAction(PaymentVoiceCoachService.ACTION_REPEAT),
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                        BetaPrimaryButton(
                            text = stringResource(R.string.notif_next),
                            onClick = {
                                context.startService(
                                    Intent(context, PaymentVoiceCoachService::class.java)
                                        .setAction(PaymentVoiceCoachService.ACTION_NEXT),
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF5A666E),
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("कोई भी payment app", fontSize = 17.sp, color = Color(0xFFD5DFE6))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Beta Mode यहाँ कुछ नहीं देखता\nऔर कुछ नहीं दिखाता",
                        fontSize = 18.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            BetaSecondaryButton(
                text = stringResource(R.string.back_to_practice),
                onClick = {
                    context.startService(
                        Intent(context, PaymentVoiceCoachService::class.java)
                            .setAction(PaymentVoiceCoachService.ACTION_STOP),
                    )
                    coachRunning = false
                    onBack()
                },
            )
        }
        return
    }

    // P3 Pre-launch explainer
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
    ) {
        BetaBackCircleButton(onClick = onBack)
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.real_title), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Text(stringResource(R.string.pay_real_caption), fontSize = 16.sp, color = BetaColors.InkMuted)
        Spacer(Modifier.height(18.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = BetaColors.Surface,
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.real_heading), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                RedCrossRow(stringResource(R.string.real_no_screen))
                RedCrossRow(stringResource(R.string.real_no_ring))
                RedCrossRow(stringResource(R.string.real_no_read))
                RedCrossRow(stringResource(R.string.real_no_bank))
            }
        }

        Spacer(Modifier.height(14.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = BetaColors.SuccessMist,
        ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.VolumeUp, contentDescription = null, tint = BetaColors.Success)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.real_notification_note), fontSize = 16.sp, color = BetaColors.Ink)
            }
        }

        Spacer(Modifier.weight(1f))
        BetaPrimaryButton(
            text = stringResource(R.string.real_start),
            leadingIcon = Icons.Outlined.VolumeUp,
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    startVoiceCoachAndOpenUpi(context)
                    coachRunning = true
                }
            },
        )
    }
}

@Composable
private fun RedCrossRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Close, contentDescription = null, tint = BetaColors.Danger, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 17.sp, color = BetaColors.Ink)
    }
}

private fun startVoiceCoachAndOpenUpi(context: Context) {
    val svcIntent = Intent(context, PaymentVoiceCoachService::class.java).setAction(PaymentVoiceCoachService.ACTION_START)
    ContextCompat.startForegroundService(context, svcIntent)

    val pm = context.packageManager
    val upiIntent = pm.getLaunchIntentForPackage("com.google.android.apps.nbu.paisa.user")
        ?: pm.getLaunchIntentForPackage("com.phonepe.app")
        ?: pm.getLaunchIntentForPackage("net.one97.paytm")

    upiIntent?.let {
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(it) }
    }
}

// P4: Scam Drill (+ Correct / Incorrect)
@Composable
fun ScamDrillScreen(
    onBack: () -> Unit,
    onGoHome: () -> Unit,
) {
    var result by remember { mutableStateOf<Boolean?>(null) } // true = hung up, false = tapped scan

    if (result == true) {
        // P4 Correct
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BetaColors.Background)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(10.dp))
            BetaDemoBanner()
            Spacer(Modifier.weight(1f))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = BetaColors.SuccessMist,
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    BetaBadgeIllustration(Icons.Outlined.Check, BetaColors.Success, BetaColors.Surface)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.correct_title), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.correct_body), fontSize = 18.sp, color = BetaColors.Ink, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.weight(1f))
            BetaPrimaryButton(text = stringResource(R.string.back_to_practice), containerColor = BetaColors.Success, showArrowCircle = true, onClick = onBack)
            Spacer(Modifier.height(12.dp))
            BetaSecondaryButton(text = stringResource(R.string.go_home_roman), leadingIcon = Icons.Outlined.Home, onClick = onGoHome)
        }
        return
    }

    if (result == false) {
        // P4 Incorrect
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BetaColors.Background)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(10.dp))
            BetaDemoBanner()
            Spacer(Modifier.weight(1f))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = BetaColors.DangerMist,
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    BetaBadgeIllustration(Icons.Outlined.WarningAmber, BetaColors.Danger, BetaColors.Surface)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.incorrect_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = BetaColors.Danger, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.incorrect_body), fontSize = 18.sp, color = BetaColors.Ink, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.incorrect_help), fontSize = 15.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.weight(1f))
            BetaPrimaryButton(text = stringResource(R.string.retry), leadingIcon = Icons.Outlined.Refresh, onClick = { result = null })
            Spacer(Modifier.height(12.dp))
            BetaSecondaryButton(text = stringResource(R.string.back_to_practice), onClick = onBack)
        }
        return
    }

    // P4 Drill Prompt
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) { BetaBackCircleButton(onClick = onBack) }
        Spacer(Modifier.height(8.dp))
        BetaDemoBanner()
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.drill_context), fontSize = 15.sp, color = BetaColors.InkMuted)
        Spacer(Modifier.height(8.dp))
        BetaBadgeIllustration(Icons.Outlined.Call, Color.White, BetaColors.TitleNavy)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.drill_caller), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
        Spacer(Modifier.height(14.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = BetaColors.Surface,
        ) {
            Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.drill_line_en), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.drill_line), fontSize = 15.sp, color = BetaColors.InkMuted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Icon(Icons.Outlined.QrCode2, contentDescription = null, tint = BetaColors.Ink, modifier = Modifier.size(84.dp))
            }
        }

        Spacer(Modifier.weight(1f))
        BetaSecondaryButton(
            text = stringResource(R.string.drill_hang_up),
            leadingIcon = Icons.Outlined.Call,
            onClick = { result = true },
        )
        Spacer(Modifier.height(10.dp))
        BetaSecondaryButton(
            text = stringResource(R.string.drill_scan),
            leadingIcon = Icons.Outlined.QrCodeScanner,
            onClick = { result = false },
        )
    }
}

// D1: Family PIN Gate + S7 Incorrect PIN (or Create PIN if never set)
@Composable
fun FamilyPinGateScreen(
    prefs: BetaModePrefs,
    onBack: () -> Unit,
    onUnlocked: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var wrongPin by remember { mutableStateOf(false) }

    val needsNewPin = prefs.familyPin.length != 4

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) { BetaBackCircleButton(onClick = onBack) }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(BetaColors.BlueMist),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = BetaColors.TitleNavy, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (needsNewPin) stringResource(R.string.pin_create_title) else stringResource(R.string.pin_title),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = BetaColors.TitleNavy,
        )
        Text(
            text = if (needsNewPin) stringResource(R.string.pin_create_sub) else stringResource(R.string.pin_sub),
            fontSize = 16.sp,
            color = BetaColors.InkMuted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))

        if (wrongPin) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(16.dp),
                color = BetaColors.DangerMist,
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = BetaColors.Danger)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pin_wrong), fontSize = 16.sp, color = BetaColors.Danger, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.weight(1f))

        BetaPinPad(
            pinLength = pin.length,
            isError = wrongPin,
            onDigit = { d ->
                wrongPin = false
                if (pin.length < 4) {
                    pin += d
                    if (pin.length == 4) {
                        if (needsNewPin) {
                            prefs.familyPin = pin
                            onUnlocked()
                        } else if (pin == prefs.familyPin) {
                            onUnlocked()
                        } else {
                            wrongPin = true
                            pin = ""
                        }
                    }
                }
            },
            onBackspace = {
                wrongPin = false
                if (pin.isNotEmpty()) pin = pin.dropLast(1)
            },
        )
        Spacer(Modifier.height(12.dp))
    }
}

// D2: Family Dashboard
@Composable
fun FamilyDashboardScreen(
    prefs: BetaModePrefs,
    onBack: () -> Unit,
    onOpenChecklist: () -> Unit,
    onOpenVoiceClips: () -> Unit,
    onOpenLanguage: () -> Unit,
    onOpenWhatAiSees: () -> Unit,
    onLockAndGoHome: () -> Unit,
) {
    var largeText by remember { mutableStateOf(prefs.largestText) }
    var scamShield by remember { mutableStateOf(prefs.scamShieldEnabled) }
    var generalHelperBeta by remember { mutableStateOf(prefs.generalHelperBetaEnabled) }
    var familyPhoneDraft by remember { mutableStateOf(prefs.familyPhoneNumber) }
    var phoneSavedToast by remember { mutableStateOf(false) }
    var showBetaConsentDialog by remember { mutableStateOf(false) }
    val scamAlertCount by ScamShieldState.alertCount.collectAsState()
    val lastScamApp by ScamShieldState.lastApp.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BetaBackCircleButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.family), fontSize = 17.sp, color = BetaColors.InkMuted)
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.family_settings), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Spacer(Modifier.height(16.dp))

        FamilyMenuItem(Icons.Outlined.Checklist, BetaColors.BlueMist, BetaColors.Primary, stringResource(R.string.family_checklist), stringResource(R.string.family_checklist_desc), onOpenChecklist)
        Spacer(Modifier.height(10.dp))
        FamilyMenuItem(Icons.Outlined.Mic, BetaColors.Peach, BetaColors.Danger, stringResource(R.string.family_voice), stringResource(R.string.family_voice_desc), onOpenVoiceClips)
        Spacer(Modifier.height(10.dp))
        FamilyMenuItem(Icons.Outlined.Language, BetaColors.AmberMist, BetaColors.AmberInk, stringResource(R.string.family_language), stringResource(R.string.family_language_desc), onOpenLanguage)
        Spacer(Modifier.height(10.dp))
        FamilyMenuItem(Icons.Outlined.Visibility, BetaColors.SuccessMist, BetaColors.Success, stringResource(R.string.family_ai_sees), stringResource(R.string.family_ai_sees_desc), onOpenWhatAiSees)
        Spacer(Modifier.height(10.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = BetaColors.Surface,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Largest Text Home (E1)", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                    Text("Simplified 3-tile view", fontSize = 14.sp, color = BetaColors.InkMuted)
                }
                Switch(
                    checked = largeText,
                    onCheckedChange = {
                        largeText = it
                        prefs.largestText = it
                    },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = BetaColors.Surface,
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BetaColors.DangerMist),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = BetaColors.Danger)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.family_scam_shield),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = BetaColors.Ink,
                        )
                        val countNote = if (scamAlertCount > 0) {
                            " · Alerts: $scamAlertCount${if (lastScamApp.isNotBlank()) " ($lastScamApp)" else ""}"
                        } else {
                            ""
                        }
                        Text(
                            text = "${stringResource(R.string.family_scam_shield_desc)}$countNote",
                            fontSize = 13.5.sp,
                            color = BetaColors.InkMuted,
                        )
                    }
                    Switch(
                        checked = scamShield,
                        onCheckedChange = {
                            scamShield = it
                            prefs.scamShieldEnabled = it
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (!BetaModeAccessibilityService.triggerScamPreview()) {
                                Toast.makeText(
                                    context,
                                    "Turn on Beta Mode Helper in Permission checklist first",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = BetaColors.DangerMist,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = BetaColors.Danger, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.family_scam_shield_test),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BetaColors.Danger,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = BetaColors.Surface,
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BetaColors.BlueMist),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Visibility, contentDescription = null, tint = BetaColors.Primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.family_general_helper_beta),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = BetaColors.Ink,
                        )
                        Text(
                            text = stringResource(R.string.family_general_helper_beta_desc),
                            fontSize = 13.5.sp,
                            color = BetaColors.InkMuted,
                        )
                    }
                    Switch(
                        checked = generalHelperBeta,
                        onCheckedChange = { wantOn ->
                            if (wantOn) {
                                showBetaConsentDialog = true
                            } else {
                                generalHelperBeta = false
                                prefs.generalHelperBetaEnabled = false
                            }
                        },
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.family_call_number_label),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = BetaColors.TitleNavy,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = familyPhoneDraft,
                        onValueChange = {
                            familyPhoneDraft = it
                            phoneSavedToast = false
                        },
                        placeholder = { Text(stringResource(R.string.family_call_number_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            // Stored strictly locally for ACTION_DIAL; never logged or sent
                            prefs.familyPhoneNumber = familyPhoneDraft
                            phoneSavedToast = true
                        },
                    ) {
                        Text(stringResource(R.string.family_call_number_save))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (phoneSavedToast) {
                        stringResource(R.string.family_call_number_saved)
                    } else {
                        stringResource(R.string.family_call_number_note)
                    },
                    fontSize = 12.5.sp,
                    color = if (phoneSavedToast) BetaColors.Success else BetaColors.InkMuted,
                )
            }
        }

        if (showBetaConsentDialog) {
            AlertDialog(
                onDismissRequest = { showBetaConsentDialog = false },
                title = { Text(stringResource(R.string.family_general_helper_consent_title)) },
                text = { Text(stringResource(R.string.family_general_helper_consent_body)) },
                confirmButton = {
                    Button(
                        onClick = {
                            showBetaConsentDialog = false
                            prefs.generalHelperConsentAccepted = true
                            prefs.generalHelperBetaEnabled = true
                            generalHelperBeta = true
                        },
                    ) {
                        Text(stringResource(R.string.family_general_helper_consent_agree))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBetaConsentDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        Spacer(Modifier.height(20.dp))
        BetaPrimaryButton(
            text = stringResource(R.string.family_lock),
            leadingIcon = Icons.Outlined.Lock,
            onClick = onLockAndGoHome,
        )
    }
}

@Composable
private fun FamilyMenuItem(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = BetaColors.Surface,
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                Text(subtitle, fontSize = 14.sp, color = BetaColors.InkMuted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = BetaColors.InkMuted)
        }
    }
}

// D2: Language Switch
@Composable
fun LanguageSettingsScreen(prefs: BetaModePrefs, onBack: () -> Unit) {
    var selectedTag by remember { mutableStateOf(prefs.languageTag) }
    var romanFirst by remember { mutableStateOf(prefs.romanFirst) }
    var langMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BetaBackCircleButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.family), fontSize = 17.sp, color = BetaColors.InkMuted)
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.family_language), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Text(stringResource(R.string.family_language_sub), fontSize = 16.sp, color = BetaColors.InkMuted)
        Spacer(Modifier.height(18.dp))

        Text(stringResource(R.string.family_their_language), fontSize = 15.sp, color = BetaColors.InkMuted)
        Spacer(Modifier.height(6.dp))

        Box {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { langMenuOpen = true },
                shape = RoundedCornerShape(16.dp),
                color = BetaColors.Surface,
                border = BorderStroke(1.dp, BetaColors.Outline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(LanguageCatalog.byTag(selectedTag).displayLabel, fontSize = 18.sp, color = BetaColors.Ink)
                    Text("▾", fontSize = 18.sp, color = BetaColors.InkMuted)
                }
            }

            DropdownMenu(expanded = langMenuOpen, onDismissRequest = { langMenuOpen = false }) {
                LanguageCatalog.all.forEach { lang ->
                    DropdownMenuItem(
                        text = { Text(lang.displayLabel, fontSize = 17.sp) },
                        onClick = {
                            langMenuOpen = false
                            selectedTag = lang.tag
                            prefs.applyLocale(lang.tag)
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .clickable {
                    romanFirst = !romanFirst
                    prefs.romanFirst = romanFirst
                },
            shape = RoundedCornerShape(24.dp),
            color = BetaColors.Surface,
            border = BorderStroke(1.5.dp, BetaColors.TitleNavy),
        ) {
            Text(
                text = if (romanFirst) "Roman first · ✓" else "${stringResource(R.string.family_hindi_first)} · ✓",
                modifier = Modifier.padding(14.dp),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = BetaColors.TitleNavy,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(18.dp))

        val hiPreview = stringResource(R.string.guide_tap_here)
        val romanPreview = stringResource(R.string.guide_tap_here_roman)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = BetaColors.BlueMist,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(stringResource(R.string.family_preview), fontSize = 14.sp, color = BetaColors.InkMuted)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (romanFirst && romanPreview.isNotBlank()) romanPreview else hiPreview,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = BetaColors.TitleNavy,
                )
                if (romanPreview.isNotBlank()) {
                    Text(
                        text = if (romanFirst) hiPreview else romanPreview,
                        fontSize = 15.sp,
                        color = BetaColors.InkMuted,
                    )
                }
            }
        }
    }
}

// D3: What AI Sees (Illustrative before first run -> Real live audit after!)
@Composable
fun WhatAiSeesScreen(onBack: () -> Unit) {
    val snapshot by GeneralHelperAuditStore.snapshot.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BetaBackCircleButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.family), fontSize = 17.sp, color = BetaColors.InkMuted)
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.family_ai_sees), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Spacer(Modifier.height(10.dp))

        when {
            snapshot.blockedReason != null -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = BetaColors.DangerMist,
                ) {
                    Text(
                        text = "⊘  Not sent — screen blocked locally (${snapshot.blockedReason}: ${snapshot.appPackage})",
                        modifier = Modifier.padding(12.dp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = BetaColors.Danger,
                    )
                }
            }
            snapshot.wasSentToCloud -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = BetaColors.BlueMist,
                ) {
                    Text(
                        text = "➤  Sent online (${snapshot.appPackage})",
                        modifier = Modifier.padding(12.dp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = BetaColors.TitleNavy,
                    )
                }
            }
            else -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = BetaColors.SuccessMist,
                ) {
                    Text(
                        text = "✓  ${stringResource(R.string.ai_not_sent_banner)}",
                        modifier = Modifier.padding(12.dp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = BetaColors.Success,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(20.dp),
                color = BetaColors.BlueMist,
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (snapshot.wasSentToCloud) stringResource(R.string.ai_sent) else stringResource(R.string.ai_not_sent_label),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = BetaColors.TitleNavy,
                    )
                    Text("${snapshot.controlCount}", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
                    AuditChip("Short button/tab/icon labels")
                }
            }

            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(20.dp),
                color = BetaColors.DangerMist,
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("✕ ${stringResource(R.string.ai_dropped)}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BetaColors.Danger)
                    Text("${snapshot.totalDropped}", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = BetaColors.Danger)
                    AuditChip("Banned actions: ${snapshot.droppedBanned}")
                    AuditChip("Unknown/unsafe: ${snapshot.droppedUnsafeOrUnknown}")
                    AuditChip("Typed inputs: ${snapshot.droppedInputs}")
                    AuditChip("Text/list items: ${snapshot.droppedNonInteractiveOrText}")
                    AuditChip("Dupes/over 30: ${snapshot.droppedDuplicatesOrCap}")
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.ai_explain_beta), fontSize = 15.sp, color = BetaColors.InkMuted)

        Spacer(Modifier.height(12.dp))
        Text(
            text = if (snapshot.wasSentToCloud) {
                stringResource(R.string.ai_payload_sent_header)
            } else {
                stringResource(R.string.ai_payload_not_sent_header)
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = BetaColors.TitleNavy,
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = BetaColors.Surface,
        ) {
            Text(
                text = if (snapshot.exactJsonPayload.isNotBlank()) snapshot.exactJsonPayload else "{}",
                modifier = Modifier.padding(12.dp),
                fontSize = 12.sp,
                color = BetaColors.Ink,
            )
        }
    }
}

@Composable
private fun AuditChip(label: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = BetaColors.Surface,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            fontSize = 13.sp,
            color = BetaColors.Ink,
        )
    }
}

