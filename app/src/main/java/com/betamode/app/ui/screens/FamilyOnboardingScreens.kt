package com.betamode.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.betamode.app.R
import com.betamode.app.accessibility.BetaModeAccessibilityService
import com.betamode.app.audio.BetaAudioEngine
import com.betamode.app.data.BetaModePrefs
import com.betamode.app.data.LanguageCatalog
import com.betamode.app.data.VoiceClipType
import com.betamode.app.ui.components.BetaBackCircleButton
import com.betamode.app.ui.components.BetaBadgeIllustration
import com.betamode.app.ui.components.BetaPinPad
import com.betamode.app.ui.components.BetaPrimaryButton
import com.betamode.app.ui.components.BetaSecondaryButton
import com.betamode.app.ui.theme.BetaColors

// F1: Welcome & Role Split
@Composable
fun WelcomeScreen(
    prefs: BetaModePrefs,
    onStartSetup: () -> Unit,
    onOpenHome: () -> Unit,
) {
    var parentName by remember { mutableStateOf(prefs.elderName) }
    var selectedTag by remember { mutableStateOf(prefs.languageTag) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = "BETA MODE",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = BetaColors.TitleNavy,
            letterSpacing = 1.sp,
        )

        Spacer(Modifier.height(16.dp))

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BetaBadgeIllustration(
                icon = Icons.Outlined.PeopleOutline,
                tint = BetaColors.Primary,
                containerColor = BetaColors.BlueMist,
            )
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.welcome_title),
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            color = BetaColors.TitleNavy,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.welcome_sub),
            fontSize = 17.sp,
            color = BetaColors.InkMuted,
        )

        Spacer(Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.welcome_name_label),
            fontSize = 15.sp,
            color = BetaColors.InkMuted,
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = parentName,
            onValueChange = {
                parentName = it
                prefs.elderName = it
            },
            placeholder = { Text(stringResource(R.string.welcome_name_hint), color = BetaColors.Outline) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = BetaColors.Surface,
                unfocusedContainerColor = BetaColors.Surface,
                focusedBorderColor = BetaColors.Primary,
                unfocusedBorderColor = BetaColors.Outline,
            ),
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.welcome_language_label),
            fontSize = 15.sp,
            color = BetaColors.InkMuted,
        )
        Spacer(Modifier.height(6.dp))

        Box {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { dropdownExpanded = true },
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
                    Text(
                        text = LanguageCatalog.byTag(selectedTag).displayLabel,
                        fontSize = 18.sp,
                        color = BetaColors.Ink,
                    )
                    Text("▾", fontSize = 18.sp, color = BetaColors.InkMuted)
                }
            }

            DropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false },
            ) {
                LanguageCatalog.all.forEach { lang ->
                    DropdownMenuItem(
                        text = { Text(lang.displayLabel, fontSize = 17.sp) },
                        onClick = {
                            dropdownExpanded = false
                            selectedTag = lang.tag
                            prefs.applyLocale(lang.tag)
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = BetaColors.BlueMist,
        ) {
            Text(
                text = "${stringResource(R.string.home_greeting)} · ${stringResource(R.string.guide_tap_here)}",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                fontSize = 15.sp,
                color = BetaColors.TitleNavy,
            )
        }

        Spacer(Modifier.height(24.dp))

        BetaPrimaryButton(
            text = stringResource(R.string.welcome_setup),
            onClick = {
                prefs.elderName = parentName
                onStartSetup()
            },
            showArrowCircle = true,
        )
        Spacer(Modifier.height(12.dp))
        BetaSecondaryButton(
            text = stringResource(R.string.welcome_open_home),
            onClick = {
                prefs.elderName = parentName
                onOpenHome()
            },
        )
    }
}

// F2: 3-Step Guided Permission Checklist + S9 Incomplete Check
@Composable
fun PermissionChecklistScreen(
    prefs: BetaModePrefs,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accessibilityConnected by BetaModeAccessibilityService.isConnected.collectAsState()

    var restrictedDone by remember { mutableStateOf(prefs.restrictedSettingsAck || isAccessibilityEnabled(context)) }
    var accessibilityDone by remember { mutableStateOf(accessibilityConnected || isAccessibilityEnabled(context)) }
    var batteryDone by remember { mutableStateOf(isBatteryUnrestricted(context)) }
    var showIncompleteWarning by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, accessibilityConnected) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val accNow = accessibilityConnected || isAccessibilityEnabled(context)
                accessibilityDone = accNow
                if (accNow) {
                    restrictedDone = true
                    prefs.restrictedSettingsAck = true
                }
                batteryDone = isBatteryUnrestricted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showIncompleteWarning && !accessibilityDone) {
        // S9: Incomplete checklist warning screen
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BetaColors.Background)
                .padding(20.dp),
        ) {
            BetaBackCircleButton(onClick = { showIncompleteWarning = false })
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.step_of, 1), fontSize = 15.sp, color = BetaColors.InkMuted)
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.perm_incomplete_title),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = BetaColors.TitleNavy,
            )
            Text(stringResource(R.string.perm_incomplete_sub), fontSize = 17.sp, color = BetaColors.InkMuted)
            Spacer(Modifier.height(18.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = BetaColors.Surface,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatusMiniRow("Restricted Settings", restrictedDone)
                    StatusMiniRow(stringResource(R.string.perm_helper), accessibilityDone)
                    StatusMiniRow(stringResource(R.string.perm_battery_short), batteryDone)
                }
            }

            Spacer(Modifier.height(16.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = BetaColors.AmberMist,
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = BetaColors.AmberInk)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.perm_incomplete_warning),
                        fontSize = 16.sp,
                        color = BetaColors.AmberInk,
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            BetaPrimaryButton(
                text = stringResource(R.string.perm_back_checklist),
                onClick = { showIncompleteWarning = false },
                showArrowCircle = true,
            )
        }
        return
    }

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
            Text(stringResource(R.string.step_of, 1), fontSize = 16.sp, color = BetaColors.InkMuted)
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.perm_title),
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = BetaColors.TitleNavy,
        )
        Text(stringResource(R.string.perm_sub), fontSize = 17.sp, color = BetaColors.InkMuted)

        Spacer(Modifier.height(16.dp))

        ChecklistCard(
            icon = Icons.Outlined.Checklist,
            iconBg = BetaColors.BlueMist,
            iconTint = BetaColors.Primary,
            title = stringResource(R.string.perm_restricted),
            desc = stringResource(R.string.perm_restricted_desc),
            isDone = restrictedDone,
            onClick = {
                prefs.restrictedSettingsAck = true
                restrictedDone = true
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
                context.startActivity(intent)
            },
        )

        Spacer(Modifier.height(12.dp))

        ChecklistCard(
            icon = Icons.Outlined.Shield,
            iconBg = BetaColors.AmberMist,
            iconTint = BetaColors.AmberInk,
            title = stringResource(R.string.perm_helper),
            desc = stringResource(R.string.perm_helper_desc),
            isDone = accessibilityDone,
            onClick = {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
        )

        Spacer(Modifier.height(12.dp))

        ChecklistCard(
            icon = Icons.Outlined.BatteryChargingFull,
            iconBg = BetaColors.SuccessMist,
            iconTint = BetaColors.Success,
            title = stringResource(R.string.perm_battery),
            desc = stringResource(R.string.perm_battery_desc),
            isDone = batteryDone,
            onClick = {
                val intent = Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${context.packageName}"),
                )
                runCatching { context.startActivity(intent) }.onFailure {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            },
        )

        Spacer(Modifier.height(14.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = BetaColors.BlueMist,
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, tint = BetaColors.TitleNavy)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sees_title),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = BetaColors.TitleNavy,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("✓  ${stringResource(R.string.sees_can)}", fontSize = 14.sp, color = BetaColors.Ink)
                Spacer(Modifier.height(4.dp))
                Text("✕  ${stringResource(R.string.sees_cannot)}", fontSize = 14.sp, color = BetaColors.Ink)
            }
        }

        Spacer(Modifier.height(18.dp))

        BetaPrimaryButton(
            text = stringResource(R.string.continue_btn),
            onClick = {
                if (accessibilityDone) {
                    onContinue()
                } else {
                    showIncompleteWarning = true
                }
            },
        )
    }
}

@Composable
private fun ChecklistCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    desc: String,
    isDone: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = BetaColors.Surface,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                Spacer(Modifier.height(2.dp))
                Text(desc, fontSize = 14.sp, color = BetaColors.InkMuted)
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDone) BetaColors.SuccessMist else BetaColors.AmberMist,
                ) {
                    Text(
                        text = if (isDone) "✓  ${stringResource(R.string.status_done)}" else "⚠  ${stringResource(R.string.status_pending)}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDone) BetaColors.Success else BetaColors.AmberInk,
                    )
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = BetaColors.InkMuted)
        }
    }
}

@Composable
private fun StatusMiniRow(label: String, isDone: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 16.sp, color = BetaColors.Ink)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isDone) BetaColors.SuccessMist else BetaColors.AmberMist,
        ) {
            Text(
                text = if (isDone) "✓  ${stringResource(R.string.status_done)}" else "⚠  ${stringResource(R.string.status_pending)}",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDone) BetaColors.Success else BetaColors.AmberInk,
            )
        }
    }
}

// F3: Create Family PIN
@Composable
fun CreateFamilyPinScreen(
    prefs: BetaModePrefs,
    onBack: () -> Unit,
    onPinSaved: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BetaBackCircleButton(onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.step_of, 2), fontSize = 16.sp, color = BetaColors.InkMuted)
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.pin_create_title),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = BetaColors.TitleNavy,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.pin_create_sub),
            fontSize = 16.sp,
            color = BetaColors.InkMuted,
            textAlign = TextAlign.Center,
        )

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
            onClick = {
                prefs.familyPin = pin
                onPinSaved()
            },
        )
    }
}

// F4: 3-Clip Family Voice Pack + S8 Recording Unavailable
@Composable
fun VoiceRecordingScreen(
    prefs: BetaModePrefs,
    audio: BetaAudioEngine,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    var activeRecording by remember { mutableStateOf<VoiceClipType?>(null) }
    var micUnavailable by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableStateOf(0) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) micUnavailable = true
    }

    if (micUnavailable) {
        // S8: Recording unavailable
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BetaColors.Background)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            BetaBadgeIllustration(
                icon = Icons.Outlined.MicOff,
                tint = BetaColors.AmberInk,
                containerColor = BetaColors.AmberMist,
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.record_fail_title),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = BetaColors.TitleNavy,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.record_fail_sub),
                fontSize = 17.sp,
                color = BetaColors.InkMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            BetaPrimaryButton(
                text = stringResource(R.string.try_again),
                leadingIcon = Icons.Outlined.Refresh,
                onClick = {
                    micUnavailable = false
                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
            )
            Spacer(Modifier.height(12.dp))
            BetaSecondaryButton(
                text = stringResource(R.string.skip_voice),
                onClick = onFinish,
            )
        }
        return
    }

    val clips = listOf(
        Triple(VoiceClipType.TAP_HERE, stringResource(R.string.voice_clip_tap), stringResource(R.string.voice_clip_tap_roman)),
        Triple(VoiceClipType.WRONG_TAP, stringResource(R.string.voice_clip_wrong), stringResource(R.string.voice_clip_wrong_roman)),
        Triple(VoiceClipType.DONE, stringResource(R.string.voice_clip_done), stringResource(R.string.voice_clip_done_roman)),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BetaBackCircleButton(onClick = {
                audio.stopRecording()
                audio.stopPlayback()
                onBack()
            })
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.step_of, 3), fontSize = 16.sp, color = BetaColors.InkMuted)
        }

        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.voice_title), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = BetaColors.TitleNavy)
        Text(stringResource(R.string.voice_sub), fontSize = 17.sp, color = BetaColors.InkMuted)
        Spacer(Modifier.height(14.dp))

        clips.forEach { (type, hiText, romanText) ->
            @Suppress("UNUSED_VARIABLE")
            val tick = refreshTick
            val recorded = prefs.hasRecordedClip(type)
            val isRecordingThis = activeRecording == type

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = BetaColors.Surface,
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("“$hiText”", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = BetaColors.Ink)
                    if (romanText.isNotBlank()) {
                        Text(romanText, fontSize = 14.sp, color = BetaColors.InkMuted)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            isRecordingThis -> "● Recording... tap Stop"
                            recorded -> "✓ Recorded"
                            else -> "○ ${stringResource(R.string.voice_not_recorded)}"
                        },
                        fontSize = 13.sp,
                        color = if (recorded) BetaColors.Success else BetaColors.InkMuted,
                        fontWeight = if (recorded || isRecordingThis) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (isRecordingThis) {
                                    audio.stopRecording()
                                    activeRecording = null
                                    refreshTick++
                                } else {
                                    val hasMic = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!hasMic) {
                                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        val res = audio.startRecording(type)
                                        if (res.isSuccess) {
                                            activeRecording = type
                                        } else {
                                            micUnavailable = true
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(23.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecordingThis) BetaColors.Danger else BetaColors.Primary,
                            ),
                        ) {
                            Icon(
                                if (isRecordingThis) Icons.Outlined.Stop else Icons.Outlined.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRecordingThis) "Stop" else stringResource(R.string.record), fontSize = 16.sp)
                        }

                        OutlinedButton(
                            onClick = { audio.playClipOrSpeak(type, hiText) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(23.dp),
                            border = BorderStroke(1.dp, BetaColors.Outline.copy(alpha = 0.45f)),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = BetaColors.TitleNavy)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.play), fontSize = 16.sp, color = BetaColors.TitleNavy)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(8.dp))
        BetaPrimaryButton(
            text = stringResource(R.string.continue_btn),
            showArrowCircle = true,
            onClick = {
                audio.stopRecording()
                onFinish()
            },
        )
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = {
                audio.stopRecording()
                onFinish()
            }) {
                Text(
                    text = stringResource(R.string.skip_voice),
                    fontSize = 16.sp,
                    color = BetaColors.TitleNavy,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

// F5: Setup Complete
@Composable
fun SetupCompleteScreen(
    prefs: BetaModePrefs,
    onOpenHome: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BetaColors.Background)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        BetaBadgeIllustration(
            icon = Icons.Outlined.Check,
            tint = BetaColors.Success,
            containerColor = BetaColors.SuccessMist,
        )
        Spacer(Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.ready_title),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = BetaColors.TitleNavy,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${stringResource(R.string.ready_sub)}\n${stringResource(R.string.ready_sub_roman)}",
            fontSize = 17.sp,
            color = BetaColors.InkMuted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        BetaPrimaryButton(
            text = stringResource(R.string.open_home),
            showArrowCircle = true,
            onClick = {
                prefs.isSetupComplete = true
                onOpenHome()
            },
        )
    }
}

fun isAccessibilityEnabled(context: Context): Boolean {
    val expected = "${context.packageName}/${BetaModeAccessibilityService::class.java.name}"
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ).orEmpty()
    return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
}

fun isBatteryUnrestricted(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
