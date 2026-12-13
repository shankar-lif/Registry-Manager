package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.branding.LocalBranding
import com.example.core.i18n.tr
import com.example.data.model.UserAccount
import com.example.data.repository.LoginResult
import com.example.data.repository.RegistryDataRepository
import com.example.ui.theme.AzureBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDark
import com.example.ui.theme.SealGold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Custom Company-Controlled User ID & Password Authentication Screen for Sashi & Company.
 * - Zero Google Sign-In, Zero Google OAuth, Zero Gmail login, Zero public signup.
 * - First-time secure Administrator setup when 0 admin accounts exist (permanently locked after setup).
 * - Rate limiting & temporary lockout countdown.
 * - Optional Step-2 Google Authenticator TOTP 2FA verification when enabled for the user.
 */
@Composable
fun AuthScreen(
    repository: RegistryDataRepository,
    hasAdminAccount: Boolean,
    rememberSession: Boolean,
    onRememberSessionChange: (Boolean) -> Unit,
    onAuthSuccess: (UserAccount, Boolean) -> Unit
) {
    val branding = LocalBranding.current
    val scope = rememberCoroutineScope()

    var adminExists by remember(hasAdminAccount) { mutableStateOf(hasAdminAccount) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutRemainingSec by remember { mutableLongStateOf(0L) }

    // Login state
    var userIdInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }

    // Pending 2FA verification state
    var pendingTwoFactorUser by remember { mutableStateOf<UserAccount?>(null) }
    var totpCodeInput by remember { mutableStateOf("") }

    // Initial Admin Setup state (only visible when adminExists == false)
    var setupUserId by remember { mutableStateOf("sashi.admin") }
    var setupFullName by remember { mutableStateOf("Sashi & Company Admin") }
    var setupMobile by remember { mutableStateOf("") }
    var setupEmail by remember { mutableStateOf("") }
    var setupPassword by remember { mutableStateOf("") }
    var setupConfirmPassword by remember { mutableStateOf("") }
    var setupPasswordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(lockoutRemainingSec) {
        if (lockoutRemainingSec > 0L) {
            delay(1000L)
            lockoutRemainingSec = (lockoutRemainingSec - 1L).coerceAtLeast(0L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .testTag("auth_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Royal Blue Branded Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(248.dp)
                    .background(Brush.verticalGradient(listOf(RoyalBlueDark, RoyalBlue, AzureBlue)))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_registry_banner_1797147242803),
                    contentDescription = "Registry architectural header",
                    contentScale = ContentScale.Crop,
                    alpha = 0.24f,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_registry_emblem_1797147244893),
                        contentDescription = "${branding.appName} Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(74.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.5.dp, SealGold, RoundedCornerShape(20.dp))
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = branding.appName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = SealGold.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.border(1.dp, SealGold.copy(alpha = 0.6f), RoundedCornerShape(50))
                    ) {
                        Text(
                            text = branding.companyName.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = branding.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD6E8FF),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when {
                    // ---------------------------------------------------------
                    // MODE 1: One-Time Secure Administrator Setup (0 Admins)
                    // ---------------------------------------------------------
                    !adminExists -> {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "One-Time Company Administrator Setup",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Text(
                                    text = "Configure Administrator Account",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Create the authorized Administrator User ID and strong password for ${branding.companyName}. This setup screen locks permanently once configured.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = setupFullName,
                                    onValueChange = { setupFullName = it },
                                    label = { Text("Administrator Full Name *") },
                                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("setup_admin_name")
                                )

                                OutlinedTextField(
                                    value = setupUserId,
                                    onValueChange = { setupUserId = it },
                                    label = { Text("Unique Admin User ID *") },
                                    leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                                    supportingText = { Text("Used to sign in (no email/Google account needed)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("setup_admin_userid")
                                )

                                OutlinedTextField(
                                    value = setupPassword,
                                    onValueChange = { setupPassword = it },
                                    label = { Text("Strong Password *") },
                                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { setupPasswordVisible = !setupPasswordVisible }) {
                                            Icon(
                                                if (setupPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = "Toggle password"
                                            )
                                        }
                                    },
                                    visualTransformation = if (setupPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    supportingText = { Text("Min 8 chars with uppercase, lowercase, and number") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("setup_admin_password")
                                )

                                OutlinedTextField(
                                    value = setupConfirmPassword,
                                    onValueChange = { setupConfirmPassword = it },
                                    label = { Text("Confirm Password *") },
                                    leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                                    visualTransformation = if (setupPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("setup_admin_confirm")
                                )

                                OutlinedTextField(
                                    value = setupMobile,
                                    onValueChange = { setupMobile = it },
                                    label = { Text("Office Contact Mobile (Optional)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (errorMessage != null) {
                                    AuthErrorBanner(errorMessage!!)
                                }

                                Button(
                                    onClick = {
                                        errorMessage = null
                                        if (setupPassword != setupConfirmPassword) {
                                            errorMessage = "Passwords do not match."
                                            return@Button
                                        }
                                        isLoading = true
                                        scope.launch {
                                            val res = repository.setupInitialAdmin(
                                                userId = setupUserId,
                                                fullName = setupFullName,
                                                password = setupPassword,
                                                mobile = setupMobile,
                                                email = setupEmail
                                            )
                                            isLoading = false
                                            res.onSuccess { admin ->
                                                adminExists = true
                                                onAuthSuccess(admin, rememberSession)
                                            }.onFailure { err ->
                                                errorMessage = err.localizedMessage ?: "Setup failed"
                                            }
                                        }
                                    },
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("setup_admin_submit_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.5.dp
                                        )
                                    } else {
                                        Text("Create Administrator & Enter App")
                                    }
                                }
                            }
                        }
                    }

                    // ---------------------------------------------------------
                    // MODE 2: Step-2 Google Authenticator TOTP 2FA Verification
                    // ---------------------------------------------------------
                    pendingTwoFactorUser != null -> {
                        val twoFactorUser = pendingTwoFactorUser!!
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.PhonelinkLock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Two-Factor Verification",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Enter the 6-digit code from Google Authenticator for User ID '${twoFactorUser.userId}', or enter one of your saved recovery codes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                OutlinedTextField(
                                    value = totpCodeInput,
                                    onValueChange = { totpCodeInput = it.take(12) },
                                    label = { Text("6-Digit Authenticator or Recovery Code") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("totp_code_input")
                                )

                                if (errorMessage != null) {
                                    AuthErrorBanner(errorMessage!!)
                                }

                                Button(
                                    onClick = {
                                        errorMessage = null
                                        isLoading = true
                                        scope.launch {
                                            val res = repository.verifyTwoFactorLogin(twoFactorUser.id, totpCodeInput)
                                            isLoading = false
                                            res.onSuccess { verifiedUser ->
                                                pendingTwoFactorUser = null
                                                totpCodeInput = ""
                                                onAuthSuccess(verifiedUser, rememberSession)
                                            }.onFailure { err ->
                                                errorMessage = err.localizedMessage ?: "Verification failed"
                                            }
                                        }
                                    },
                                    enabled = !isLoading && totpCodeInput.isNotBlank(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("verify_totp_button")
                                ) {
                                    Text("Verify & Continue")
                                }

                                TextButton(
                                    onClick = {
                                        pendingTwoFactorUser = null
                                        totpCodeInput = ""
                                        errorMessage = null
                                    },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text("Back to Login")
                                }
                            }
                        }
                    }

                    // ---------------------------------------------------------
                    // MODE 3: Standard Company User ID & Password Login
                    // ---------------------------------------------------------
                    else -> {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Shield,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = tr(
                                                "Company-Controlled Access • No Public Signup",
                                                "कंपनी-नियंत्रित लॉगिन • सार्वजनिक पंजीकरण बंद"
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Text(
                                    text = tr("Authorized User Login", "अधिकृत उपयोगकर्ता लॉगिन"),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )

                                OutlinedTextField(
                                    value = userIdInput,
                                    onValueChange = { userIdInput = it },
                                    label = { Text(tr("User ID", "यूज़र आईडी")) },
                                    leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("login_userid_input")
                                )

                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = { passwordInput = it },
                                    label = { Text(tr("Password", "पासवर्ड")) },
                                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { passwordVisible = !passwordVisible },
                                            modifier = Modifier.testTag("toggle_password_visibility")
                                        ) {
                                            Icon(
                                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = rememberSession,
                                            onCheckedChange = onRememberSessionChange,
                                            modifier = Modifier.testTag("remember_session_switch")
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = tr("Remember session", "सत्र याद रखें"),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    TextButton(
                                        onClick = { showForgotDialog = true },
                                        modifier = Modifier.testTag("forgot_password_button")
                                    ) {
                                        Text(tr("Forgot Password?", "पासवर्ड भूल गए?"))
                                    }
                                }

                                if (lockoutRemainingSec > 0L) {
                                    AuthErrorBanner(
                                        "Account temporarily locked due to repeated failed attempts. Retry in ${lockoutRemainingSec}s."
                                    )
                                } else if (errorMessage != null) {
                                    AuthErrorBanner(errorMessage!!)
                                }

                                Button(
                                    onClick = {
                                        errorMessage = null
                                        isLoading = true
                                        scope.launch {
                                            when (val result = repository.authenticateUser(userIdInput, passwordInput)) {
                                                is LoginResult.Success -> {
                                                    isLoading = false
                                                    passwordInput = ""
                                                    onAuthSuccess(result.user, rememberSession)
                                                }
                                                is LoginResult.RequireTwoFactor -> {
                                                    isLoading = false
                                                    passwordInput = ""
                                                    pendingTwoFactorUser = result.user
                                                }
                                                is LoginResult.LockedOut -> {
                                                    isLoading = false
                                                    lockoutRemainingSec = result.remainingSeconds
                                                }
                                                is LoginResult.Failure -> {
                                                    isLoading = false
                                                    errorMessage = result.message
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isLoading && lockoutRemainingSec == 0L,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("login_submit_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.5.dp
                                        )
                                    } else {
                                        Text(
                                            text = tr("Sign In", "लॉगिन करें"),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Security Footer Card
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "All user accounts for ${branding.companyName} are created and managed solely by the company administrator. Passwords are protected with salted PBKDF2-SHA256 hashing and rate-limited lockout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text("Forgot Password / Contact Administrator") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Public password resets are disabled for security. Please contact the ${branding.companyName} Administrator to reset your password or unlock your User ID."
                    )
                    if (branding.contactPhone.isNotBlank()) {
                        Text("Phone: ${branding.contactPhone}", fontWeight = FontWeight.SemiBold)
                    }
                    if (branding.contactEmail.isNotBlank()) {
                        Text("Email: ${branding.contactEmail}", fontWeight = FontWeight.SemiBold)
                    }
                    if (branding.officeAddress.isNotBlank()) {
                        Text("Office: ${branding.officeAddress}")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp)
        )
    }
}
