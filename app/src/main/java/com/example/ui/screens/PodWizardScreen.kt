package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.ShipmentEntity
import com.example.data.local.SmartFleetSeedData
import com.example.data.remote.BackendConnectionMode
import com.example.data.repository.OtpVerificationResult
import com.example.i18n.LocalAppStrings
import com.example.ui.components.ConsigneeSignaturePad
import com.example.ui.components.PodCameraCaptureBox
import com.example.ui.components.VahanButton
import com.example.ui.components.VahanButtonStyle
import com.example.ui.components.VahanCard
import com.example.ui.components.VahanErrorBanner
import com.example.ui.components.VahanStatusChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVahanColors

@Composable
fun PodWizardScreen(
    shipment: ShipmentEntity,
    connectionMode: BackendConnectionMode,
    onVerifyOtp: (String, (OtpVerificationResult) -> Unit) -> Unit,
    onSubmitPod: (photoPath: String, signatureSvg: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current

    var step by remember { mutableIntStateOf(1) }
    var otpInput by remember { mutableStateOf("") }
    var otpError by remember { mutableStateOf<String?>(null) }
    var capturedPhotoPath by remember { mutableStateOf<String?>(null) }
    var signatureSvg by remember { mutableStateOf("") }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("pod_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.inkPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.podTitle, style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary)
                Text(
                    text = "${shipment.id} · ${shipment.receiverName}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = colors.inkMuted,
                )
            }
        }

        // Step Progress Pills
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                1 to strings.podStep1Otp,
                2 to strings.podStep2Photo,
                3 to strings.podStep3Sign,
            ).forEach { (idx, label) ->
                val isDone = step > idx
                val isCurrent = step == idx
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isDone -> colors.statusSuccessBg
                        isCurrent -> colors.brand
                        else -> colors.surfaceSubtle
                    },
                    border = BorderStroke(1.dp, if (isCurrent) colors.brand else colors.border),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            isDone -> colors.statusSuccess
                            isCurrent -> colors.onBrand
                            else -> colors.inkMuted
                        },
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
            }
        }

        when (step) {
            1 -> {
                VahanCard {
                    Text(strings.podStep1Otp, style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Ask consignee ${shipment.receiverName} for the 4-digit delivery verification code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                    if (connectionMode == BackendConnectionMode.OFFLINE_SANDBOX) {
                        Spacer(Modifier.height(8.dp))
                        VahanStatusChip(
                            label = "SANDBOX TEST OTP: ${SmartFleetSeedData.SANDBOX_EVAL_OTP}",
                            tone = "warning",
                        )
                    }
                    Spacer(Modifier.height(14.dp))

                    if (shipment.otpLocked) {
                        VahanErrorBanner(
                            message = "OTP locked after 5 failed attempts. Contact Fleet Admin for an audited override.",
                        )
                    } else {
                        if (otpError != null) {
                            VahanErrorBanner(message = otpError!!)
                            Spacer(Modifier.height(10.dp))
                        }

                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = {
                                otpInput = it.filter(Char::isDigit).take(4)
                                otpError = null
                            },
                            label = { Text("4-Digit Consignee OTP") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pod_otp_input"),
                        )
                        Spacer(Modifier.height(14.dp))
                        VahanButton(
                            text = strings.verifyOtpAction,
                            enabled = otpInput.length == 4,
                            onClick = {
                                onVerifyOtp(otpInput) { res ->
                                    if (res.verified) {
                                        step = 2
                                    } else if (res.locked) {
                                        otpError = "OTP locked after 5 failed attempts. Escalated to Admin."
                                    } else {
                                        otpError = "Invalid OTP. ${res.remainingAttempts} attempt(s) remaining."
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pod_verify_otp_button"),
                        )
                    }
                }
            }

            2 -> {
                VahanCard {
                    Text(strings.podStep2Photo, style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                    Spacer(Modifier.height(8.dp))

                    if (!hasCameraPermission) {
                        Text(
                            text = strings.cameraPermissionBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                        )
                        Spacer(Modifier.height(12.dp))
                        VahanButton(
                            text = strings.grantCameraAction,
                            icon = Icons.Filled.CameraAlt,
                            onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pod_grant_camera_button"),
                        )
                    } else {
                        PodCameraCaptureBox(
                            capturedPhotoPath = capturedPhotoPath,
                            onPhotoCaptured = { capturedPhotoPath = it },
                            onRetake = { capturedPhotoPath = null },
                        )
                        Spacer(Modifier.height(12.dp))
                        VahanButton(
                            text = "Continue to Consignee Signature",
                            enabled = capturedPhotoPath != null,
                            onClick = { step = 3 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pod_next_signature_button"),
                        )
                    }
                }
            }

            3 -> {
                VahanCard {
                    Text(strings.podStep3Sign, style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Consignee ${shipment.receiverName} signs below to seal custody transfer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    ConsigneeSignaturePad(onSignatureChanged = { signatureSvg = it })
                    Spacer(Modifier.height(12.dp))
                    VahanButton(
                        text = strings.submitPodAction,
                        icon = Icons.Filled.CheckCircle,
                        enabled = signatureSvg.isNotBlank() && capturedPhotoPath != null,
                        onClick = {
                            val path = capturedPhotoPath ?: return@VahanButton
                            onSubmitPod(path, signatureSvg)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pod_submit_final_button"),
                    )
                }
            }
        }
    }
}
