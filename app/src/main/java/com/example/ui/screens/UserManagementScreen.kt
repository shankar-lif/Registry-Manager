package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.branding.LocalBranding
import com.example.data.model.AccessLevel
import com.example.data.model.AccountStatus
import com.example.data.model.UserAccount
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.StatusCancelledBg
import com.example.ui.theme.StatusCancelledFg
import com.example.ui.theme.StatusReadyBg
import com.example.ui.theme.StatusReadyFg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Admin-only User Management Module.
 * Supports creating users with unique User IDs, editing details, resetting passwords
 * (without ever displaying existing passwords), activating/deactivating accounts,
 * searching/filtering, and viewing creation/last-login timestamps.
 */
@Composable
fun UserManagementScreen(
    currentUser: UserAccount,
    users: List<UserAccount>,
    onNavigateBack: () -> Unit,
    onCreateUser: (
        userId: String,
        fullName: String,
        password: String,
        mobile: String,
        email: String,
        accessLevel: AccessLevel,
        require2FA: Boolean,
        onDone: (Result<UserAccount>) -> Unit
    ) -> Unit,
    onUpdateUser: (
        targetId: String,
        fullName: String,
        mobile: String,
        email: String,
        accessLevel: AccessLevel,
        status: AccountStatus,
        require2FA: Boolean,
        onDone: (Result<Unit>) -> Unit
    ) -> Unit,
    onResetPassword: (targetId: String, newPassword: String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDisableUserTwoFactor: (targetId: String) -> Unit
) {
    val branding = LocalBranding.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    if (!currentUser.isAdmin) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.PersonOff, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.error)
                Text("Administrator Access Required", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Only the authorized ${branding.companyName} administrator can access User Management.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = onNavigateBack) { Text("Go Back") }
            }
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<AccountStatus?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<UserAccount?>(null) }
    var resetPasswordTarget by remember { mutableStateOf<UserAccount?>(null) }

    val filteredUsers = remember(users, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        users.filter { u ->
            val matchesStatus = statusFilter == null || u.status == statusFilter
            val matchesQuery = q.isBlank() ||
                u.fullName.lowercase(Locale.US).contains(q) ||
                u.userId.lowercase(Locale.US).contains(q) ||
                u.mobile.lowercase(Locale.US).contains(q) ||
                u.accessLevel.labelEn.lowercase(Locale.US).contains(q)
            matchesStatus && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_create_user")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create User")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = innerPadding.calculateBottomPadding())
                .testTag("user_management_screen")
        ) {
            // Header
            Surface(color = RoyalBlue, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "User Management",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${branding.companyName} • ${users.size} Registered Account(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by Name, User ID, Mobile, Role…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("user_search_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All (${users.size})") }
                    )
                    FilterChip(
                        selected = statusFilter == AccountStatus.ACTIVE,
                        onClick = { statusFilter = AccountStatus.ACTIVE },
                        label = { Text("Active (${users.count { it.isActive }})") }
                    )
                    FilterChip(
                        selected = statusFilter == AccountStatus.INACTIVE,
                        onClick = { statusFilter = AccountStatus.INACTIVE },
                        label = { Text("Inactive (${users.count { !it.isActive }})") }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredUsers, key = { it.id }) { user ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "User ID: ${user.userId}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Surface(
                                    color = if (user.isActive) StatusReadyBg else StatusCancelledBg,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = user.status.labelEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (user.isActive) StatusReadyFg else StatusCancelledFg,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            if (user.isAdmin) Icons.Filled.AdminPanelSettings else Icons.Filled.VerifiedUser,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            user.accessLevel.labelEn,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                if (user.twoFactorEnabled) {
                                    Surface(color = StatusReadyBg, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            "2FA Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusReadyFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (user.mobile.isNotBlank() || user.email.isNotBlank()) {
                                Text(
                                    text = listOfNotNull(
                                        user.mobile.takeIf { it.isNotBlank() }?.let { "Mobile: $it" },
                                        user.email.takeIf { it.isNotBlank() }?.let { "Email: $it" }
                                    ).joinToString("  •  "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = "Created: ${if (user.createdAt > 0) dateFmt.format(Date(user.createdAt)) else "-"}  •  Last Login: ${
                                    if (user.lastLoginAt > 0) dateFmt.format(Date(user.lastLoginAt)) else "Never"
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { editingUser = user },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                                OutlinedButton(
                                    onClick = { resetPasswordTarget = user },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset Pass")
                                }
                            }
                            if (user.twoFactorEnabled) {
                                TextButton(onClick = { onDisableUserTwoFactor(user.id) }) {
                                    Text("Reset / Disable User 2FA")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateUserDialog(
            onDismiss = { showCreateDialog = false },
            onSubmit = { uid, name, pass, mobile, email, level, req2fa, setError ->
                onCreateUser(uid, name, pass, mobile, email, level, req2fa) { res ->
                    res.onSuccess { showCreateDialog = false }
                        .onFailure { setError(it.localizedMessage ?: "Failed to create user") }
                }
            }
        )
    }

    editingUser?.let { target ->
        EditUserDialog(
            user = target,
            onDismiss = { editingUser = null },
            onSave = { name, mobile, email, level, status, req2fa, setError ->
                onUpdateUser(target.id, name, mobile, email, level, status, req2fa) { res ->
                    res.onSuccess { editingUser = null }
                        .onFailure { setError(it.localizedMessage ?: "Failed to update user") }
                }
            }
        )
    }

    resetPasswordTarget?.let { target ->
        ResetPasswordDialog(
            user = target,
            onDismiss = { resetPasswordTarget = null },
            onReset = { newPass, setError ->
                onResetPassword(target.id, newPass) { res ->
                    res.onSuccess { resetPasswordTarget = null }
                        .onFailure { setError(it.localizedMessage ?: "Password reset failed") }
                }
            }
        )
    }
}

@Composable
private fun CreateUserDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, AccessLevel, Boolean, (String) -> Unit) -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var userId by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var accessLevel by remember { mutableStateOf(AccessLevel.STAFF) }
    var require2fa by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New User") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, singleLine = true)
                OutlinedTextField(value = userId, onValueChange = { userId = it }, label = { Text("Unique User ID *") }, singleLine = true)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Initial Password *") },
                    supportingText = { Text("Min 8 chars, upper, lower, digit (hashed securely)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number (Optional)") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (Optional, not for login)") }, singleLine = true)
                Text("Access Level", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccessLevel.entries.forEach { level ->
                        FilterChip(
                            selected = accessLevel == level,
                            onClick = { accessLevel = level },
                            label = { Text(level.code, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Require 2FA (Future Policy)", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = require2fa, onCheckedChange = { require2fa = it })
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                error = null
                onSubmit(userId, fullName, password, mobile, email, accessLevel, require2fa) { error = it }
            }) { Text("Create User") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditUserDialog(
    user: UserAccount,
    onDismiss: () -> Unit,
    onSave: (String, String, String, AccessLevel, AccountStatus, Boolean, (String) -> Unit) -> Unit
) {
    var fullName by remember { mutableStateOf(user.fullName) }
    var mobile by remember { mutableStateOf(user.mobile) }
    var email by remember { mutableStateOf(user.email) }
    var accessLevel by remember { mutableStateOf(user.accessLevel) }
    var isActive by remember { mutableStateOf(user.isActive) }
    var require2fa by remember { mutableStateOf(user.twoFactorRequiredByAdmin) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit User: ${user.userId}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, singleLine = true)
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (Optional)") }, singleLine = true)
                Text("Access Level", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccessLevel.entries.forEach { level ->
                        FilterChip(
                            selected = accessLevel == level,
                            onClick = { accessLevel = level },
                            label = { Text(level.code, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Account Active", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enforce 2FA Policy", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = require2fa, onCheckedChange = { require2fa = it })
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                error = null
                onSave(
                    fullName,
                    mobile,
                    email,
                    accessLevel,
                    if (isActive) AccountStatus.ACTIVE else AccountStatus.INACTIVE,
                    require2fa
                ) { error = it }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ResetPasswordDialog(
    user: UserAccount,
    onDismiss: () -> Unit,
    onReset: (String, (String) -> Unit) -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset Password for ${user.userId}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Existing passwords are never stored in plain text or displayed. Enter a new strong password below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("New Password *") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm New Password *") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                error = null
                if (newPassword != confirmPassword) {
                    error = "Passwords do not match."
                    return@Button
                }
                onReset(newPassword) { error = it }
            }) { Text("Reset Password") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
