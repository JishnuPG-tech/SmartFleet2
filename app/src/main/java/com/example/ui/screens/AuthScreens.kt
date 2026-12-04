package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.UserEntity
import com.example.data.remote.BackendConnectionMode
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.VahanButton
import com.example.ui.components.VahanButtonStyle
import com.example.ui.components.VahanCard
import com.example.ui.components.VahanErrorBanner
import com.example.ui.components.VahanStatusChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVahanColors

@Composable
fun OnboardingScreen(
    currentLanguage: AppLanguage,
    onToggleLanguage: () -> Unit,
    onGetStarted: () -> Unit,
) {
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VahanStatusChip(label = strings.enterpriseBadge, tone = "live")
                AssistChip(
                    onClick = onToggleLanguage,
                    label = {
                        Text(
                            text = if (currentLanguage == AppLanguage.EN) "മലയാളം" else "English",
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = colors.surface,
                        labelColor = colors.inkPrimary,
                    ),
                    modifier = Modifier.testTag("onboarding_language_toggle"),
                )
            }

            // High-Contrast Industrial Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_vahan_hero_1796369777381),
                    contentDescription = stringResource(R.string.content_desc_hero_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xD90B192C)),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                ) {
                    Text(
                        text = strings.appTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                    )
                    Text(
                        text = strings.appSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFCBD5E1),
                    )
                }
            }

            Text(
                text = strings.onboardingHeadline,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.inkPrimary,
            )
            Text(
                text = strings.onboardingBody,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkSecondary,
            )

            VahanCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(
                        strings.onboardingBullet1,
                        strings.onboardingBullet2,
                        strings.onboardingBullet3,
                    ).forEach { bullet ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = colors.brand,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp),
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkPrimary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f, fill = false))

            VahanButton(
                text = strings.getStarted,
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = onGetStarted,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_get_started_button"),
            )
        }
    }
}

@Composable
fun SignInScreen(
    currentLanguage: AppLanguage,
    connectionMode: BackendConnectionMode,
    authError: String?,
    onToggleLanguage: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onOpenRegister: () -> Unit,
    onClearError: () -> Unit,
) {
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current

    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.navyHeader,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = stringResource(R.string.content_desc_app_logo),
                                tint = colors.brand,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Column {
                        Text(strings.appTitle, style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary)
                        Text(
                            text = if (connectionMode == BackendConnectionMode.REST_LIVE) "REST API LIVE" else "OFFLINE SANDBOX",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.brand,
                        )
                    }
                }
                AssistChip(
                    onClick = onToggleLanguage,
                    label = { Text(if (currentLanguage == AppLanguage.EN) "മലയാളം" else "EN", fontWeight = FontWeight.Bold) },
                    leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("signin_language_toggle"),
                )
            }

            VahanCard {
                Text(strings.signInTitle, style = MaterialTheme.typography.headlineSmall, color = colors.inkPrimary)
                Spacer(Modifier.height(4.dp))
                Text(strings.signInSubtitle, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                Spacer(Modifier.height(16.dp))

                if (!authError.isNullOrBlank()) {
                    VahanErrorBanner(message = authError)
                    Spacer(Modifier.height(12.dp))
                }

                OutlinedTextField(
                    value = identifier,
                    onValueChange = {
                        identifier = it
                        if (authError != null) onClearError()
                    },
                    label = { Text(strings.identifierLabel) },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signin_identifier_input"),
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (authError != null) onClearError()
                    },
                    label = { Text(strings.passwordLabel) },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signin_password_input"),
                )

                Spacer(Modifier.height(18.dp))

                VahanButton(
                    text = strings.signInAction,
                    onClick = { onSignIn(identifier, password) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signin_submit_button"),
                )

                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onOpenRegister,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_driver_register_button"),
                ) {
                    Text(strings.registerDriverAction, fontWeight = FontWeight.Bold)
                }
            }

            // Honest Sandbox Evaluation Helpers — displayed ONLY when no live enterprise REST URL is provisioned
            if (connectionMode == BackendConnectionMode.OFFLINE_SANDBOX) {
                VahanCard(borderColor = colors.statusWarning) {
                    VahanStatusChip(label = strings.sandboxNoticeTitle, tone = "warning")
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Configure your HTTPS endpoint via MDM RestrictionsManager or BuildConfig.API_BASE_URL for live fleet operations. Use the local sandbox profiles below to evaluate Admin and Driver workflows offline:",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        VahanButton(
                            text = strings.sandboxAdminQuick,
                            style = VahanButtonStyle.OUTLINE,
                            onClick = {
                                identifier = "dispatch@vahan.local"
                                password = "Dispatch#2026"
                                onSignIn(identifier, password)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sandbox_admin_signin_button"),
                        )
                        VahanButton(
                            text = strings.sandboxDriverQuick,
                            style = VahanButtonStyle.OUTLINE,
                            onClick = {
                                identifier = "9847002002"
                                password = "Driver#2026"
                                onSignIn(identifier, password)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sandbox_driver_signin_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RegisterDriverScreen(
    authError: String?,
    onRegister: (String, String, String, String, String) -> Unit,
    onBack: () -> Unit,
    onClearError: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current

    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var plate by remember { mutableStateOf("") }
    var license by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(strings.registerTitle, style = MaterialTheme.typography.headlineSmall, color = colors.inkPrimary)

            if (!authError.isNullOrBlank()) {
                VahanErrorBanner(message = authError)
            }

            VahanCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it; onClearError() },
                        label = { Text(strings.fullNameLabel) },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_name_input"),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.filter(Char::isDigit).take(10); onClearError() },
                        label = { Text(strings.phoneLabel) },
                        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_phone_input"),
                    )
                    OutlinedTextField(
                        value = plate,
                        onValueChange = { plate = it.uppercase(); onClearError() },
                        label = { Text(strings.vehiclePlateLabel) },
                        leadingIcon = { Icon(Icons.Filled.DirectionsBus, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_plate_input"),
                    )
                    OutlinedTextField(
                        value = license,
                        onValueChange = { license = it.uppercase(); onClearError() },
                        label = { Text(strings.licenseLabel) },
                        leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_license_input"),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; onClearError() },
                        label = { Text("${strings.passwordLabel} (8+ chars, letters & digits)") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_password_input"),
                    )
                    Spacer(Modifier.height(4.dp))
                    VahanButton(
                        text = strings.submitRegistration,
                        onClick = { onRegister(fullName, phone, plate, license, password) },
                        modifier = Modifier.fillMaxWidth().testTag("reg_submit_button"),
                    )
                    VahanButton(
                        text = strings.backToSignIn,
                        style = VahanButtonStyle.OUTLINE,
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth().testTag("reg_back_button"),
                    )
                }
            }
        }
    }
}

@Composable
fun PendingVerificationScreen(
    user: UserEntity,
    onSignOut: () -> Unit,
) {
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        VahanCard(modifier = Modifier.widthIn(max = 520.dp), borderColor = colors.statusWarning) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Filled.HourglassTop,
                    contentDescription = null,
                    tint = colors.statusWarning,
                    modifier = Modifier.size(48.dp),
                )
                VahanStatusChip(label = "KYC PENDING", tone = "pending")
                Text(strings.pendingApprovalTitle, style = MaterialTheme.typography.headlineSmall, color = colors.inkPrimary)
                Text(strings.pendingApprovalBody, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceSubtle,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(user.name, style = MaterialTheme.typography.titleMedium, color = colors.inkPrimary)
                        Text(
                            text = "${user.vehiclePlate} · ${user.licenseNumber}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = colors.inkSecondary,
                        )
                    }
                }
                VahanButton(
                    text = strings.signOutAction,
                    icon = Icons.Filled.Refresh,
                    style = VahanButtonStyle.OUTLINE,
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().testTag("pending_signout_button"),
                )
            }
        }
    }
}
