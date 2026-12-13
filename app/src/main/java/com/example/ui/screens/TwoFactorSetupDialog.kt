package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.security.TotpManager
import com.example.data.repository.TwoFactorSetupBundle
import com.example.ui.theme.MonoFontFamily

/**
 * Future-ready Google Authenticator (RFC 6238 TOTP) 2FA Setup Dialog.
 * Disabled by default; users or admins can enable it at any time without Google Sign-In.
 */
@Composable
fun TwoFactorSetupDialog(
    bundle: TwoFactorSetupBundle,
    onVerifyAndEnable: (code: String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val qrBitmap = remember(bundle.otpAuthUri) { TotpManager.generateQrBitmap(bundle.otpAuthUri, 420) }
    var codeInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var enabledSuccess by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (enabledSuccess) "Save Your 2FA Recovery Codes"
                else "Setup Google Authenticator (2FA)"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (enabledSuccess) {
                    Text(
                        "2FA is now enabled! Store these single-use recovery codes safely. They will not be shown again.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            bundle.recoveryCodes.chunked(2).forEach { pair ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    pair.forEach { code ->
                                        Text(code, style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily))
                                    }
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(bundle.recoveryCodes.joinToString("\n")))
                    }) {
                        Text("Copy Recovery Codes")
                    }
                } else {
                    Text(
                        "1. Open Google Authenticator (or any RFC 6238 TOTP app) and scan the QR code or enter the setup key manually.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .size(196.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Google Authenticator QR Code",
                                modifier = Modifier.size(180.dp)
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Manual Secret Key:", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = bundle.secretBase32,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { clipboard.setText(AnnotatedString(bundle.secretBase32)) }) {
                                Text("Copy Key")
                            }
                        }
                    }
                    Text(
                        "2. Enter the 6-digit code shown in your authenticator app to confirm:",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("6-Digit Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            if (enabledSuccess) {
                Button(onClick = onDismiss) { Text("Done") }
            } else {
                Button(
                    onClick = {
                        error = null
                        onVerifyAndEnable(codeInput) { res ->
                            res.onSuccess { enabledSuccess = true }
                                .onFailure { error = it.localizedMessage ?: "Invalid code" }
                        }
                    },
                    enabled = codeInput.length == 6
                ) { Text("Verify & Enable") }
            }
        },
        dismissButton = {
            if (!enabledSuccess) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
