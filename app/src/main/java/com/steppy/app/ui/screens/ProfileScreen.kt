package com.steppy.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.steppy.app.data.backup.Backup
import com.steppy.app.data.cloud.CloudCredentials
import com.steppy.app.platform.backup.QrCodeGenerator
import com.steppy.app.platform.backup.QrScannerDialog
import com.steppy.app.ui.CloudBackupUiState
import com.steppy.app.ui.Mascot
import com.steppy.app.ui.DistanceText
import com.steppy.app.ui.SteppyUiState
import com.steppy.app.ui.components.GoalEditDialog
import com.steppy.app.ui.components.SteppyTopHeader
import com.steppy.app.ui.theme.*
import com.steppy.app.ui.withProgress
import com.steppy.app.ui.withSettings
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Suppress("UNUSED_PARAMETER")
@Composable
fun ProfileScreen(
    uiState: SteppyUiState,
    onUpdateGoal: (Int) -> Unit,
    onUpdateProfile: (String, Mascot) -> Unit,
    onToggleReminders: (Boolean) -> Unit,
    onResetAllData: () -> Unit,
    /** False when Android blocks Steppy's notifications; reminders then can't be shown. */
    notificationsAllowed: Boolean = true,
    onAllowNotifications: () -> Unit = {},
    /** Demo only: shows tonight's reminder now. Null hides the button. */
    onSendTestReminder: (() -> Unit)? = null,
    onBackupToFile: () -> Unit = {},
    onRestoreFromFile: () -> Unit = {},
    onExportSessionQr: () -> String = { "" },
    onSessionQrScanned: (String) -> Unit = {},
    /** Saves the optional height in cm, or clears it with null (PROJECT_PLAN §5 "Estimated distance"). */
    onUpdateHeight: (Int?) -> Unit = {},
    /** The optional account and cloud backup (PROJECT_PLAN §5 "Cloud backup with an account"). */
    cloudState: CloudBackupUiState = CloudBackupUiState(),
    onSignIn: (email: String, password: String) -> Unit = { _, _ -> },
    onSignUp: (email: String, password: String) -> Unit = { _, _ -> },
    onBackUpToCloud: () -> Unit = {},
    onRestoreFromCloud: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {}
) {
    var showGoalDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    val formatter = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }
    var qrPayloadToShow by remember { mutableStateOf<String?>(null) }
    var showQrScannerDialog by remember { mutableStateOf(false) }
    var showHeightDialog by remember { mutableStateOf(false) }
    var showSignInDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    if (showSignInDialog) {
        CloudSignInDialog(
            onDismiss = { showSignInDialog = false },
            onSignIn = onSignIn,
            onSignUp = onSignUp
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountDialog(
            onDismiss = { showDeleteAccountDialog = false },
            onConfirm = onDeleteAccount
        )
    }

    if (showHeightDialog) {
        HeightEditDialog(
            currentHeightCm = uiState.heightCm,
            onDismiss = { showHeightDialog = false },
            onSaveHeight = onUpdateHeight
        )
    }

    if (showGoalDialog) {
        GoalEditDialog(
            currentGoal = uiState.dailyGoal,
            onDismiss = { showGoalDialog = false },
            onSaveGoal = onUpdateGoal
        )
    }

    qrPayloadToShow?.takeIf { it.isNotBlank() }?.let { payload ->
        val qrBitmap = remember(payload) { QrCodeGenerator.generate(payload, sizePx = 512) }
        AlertDialog(
            onDismissRequest = { qrPayloadToShow = null },
            title = { Text("Transfer session via QR", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "Session transfer QR code for ${uiState.username}",
                        modifier = Modifier.size(220.dp)
                    )
                    Text(
                        text = "Scan this QR code on another device with Steppy to continue your progress offline (${payload.length} bytes).",
                        fontSize = 13.sp,
                        color = SteppyTextGray
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { qrPayloadToShow = null },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }

    if (showQrScannerDialog) {
        QrScannerDialog(
            onQrDetected = { raw ->
                showQrScannerDialog = false
                onSessionQrScanned(raw)
            },
            onDismiss = { showQrScannerDialog = false }
        )
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            currentName = uiState.username,
            currentMascot = uiState.selectedMascot,
            onDismiss = { showEditProfileDialog = false },
            onSave = onUpdateProfile
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Data Control", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Steppy stores your daily steps, goal, and mascot locally on your device. No weight, BMI or GPS location is collected. An email address is only used if you create the optional cloud backup account.\n\nYou can permanently erase all your local progress at any time. When you are signed in, the cloud backup is deleted too."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPrivacyDialog = false
                        onResetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SteppyErrorRed),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Delete my data")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPrivacyDialog = false },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Help & Support", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "• Daily Goal: Reach your target steps to grow your streak.\n" +
                            "• Streak Freeze: Protects your streak if you miss a day.\n" +
                            "• Manual Logging: Use '+ Log steps' on Today if your device lacks a step sensor."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showHelpDialog = false },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Got it")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SteppyBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SteppyTopHeader(
            title = "Profile",
            subtitle = uiState.dateLabel,
            mascot = uiState.selectedMascot,
            onNotificationClick = { onToggleReminders(!uiState.remindersEnabled) }
        )

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SteppyCardWhite),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(SteppyMintLight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = uiState.selectedMascot.emoji, fontSize = 36.sp)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = uiState.username,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = SteppyDarkNavy
                    )
                    TextButton(
                        onClick = { showEditProfileDialog = true },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = "Edit profile",
                            color = SteppyTealDark,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SteppyCardWhite),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                SettingsRow(
                    title = "Language",
                    trailingText = uiState.language,
                    onClick = { }
                )
                HorizontalDivider(color = SteppyDivider)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily reminder",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SteppyDarkNavy
                        )
                        Text(
                            text = "At 7:00 pm, only if today's goal isn't reached yet",
                            fontSize = 13.sp,
                            color = SteppyTextGray
                        )
                    }
                    Switch(
                        // Shown off while Android blocks notifications, as no reminder can appear
                        checked = uiState.remindersEnabled && notificationsAllowed,
                        onCheckedChange = onToggleReminders,
                        modifier = Modifier.semantics {
                            contentDescription = "Daily reminder at 7 pm"
                        }
                    )
                }
                if (!notificationsAllowed) {
                    Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                        Text(
                            text = "Notifications are off for Steppy. Everything else works the same.",
                            fontSize = 13.sp,
                            color = SteppyTextGray
                        )
                        TextButton(
                            onClick = onAllowNotifications,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text("Allow notifications", color = SteppyTealDark, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (onSendTestReminder != null) {
                    HorizontalDivider(color = SteppyDivider)
                    SettingsRow(
                        title = "Send a test reminder (demo)",
                        onClick = onSendTestReminder
                    )
                }
                HorizontalDivider(color = SteppyDivider)

                SettingsRow(
                    title = "Daily step goal",
                    trailingText = "${formatter.format(uiState.dailyGoal)}",
                    onClick = { showGoalDialog = true }
                )
                HorizontalDivider(color = SteppyDivider)

                SettingsRow(
                    title = "Height (optional)",
                    trailingText = uiState.heightCm?.let { "$it cm" } ?: "Not set",
                    onClick = { showHeightDialog = true }
                )
                HorizontalDivider(color = SteppyDivider)

                SettingsRow(
                    title = "Show session QR",
                    onClick = { qrPayloadToShow = onExportSessionQr() }
                )
                HorizontalDivider(color = SteppyDivider)

                SettingsRow(
                    title = "Scan session QR",
                    onClick = { showQrScannerDialog = true }
                )
                HorizontalDivider(color = SteppyDivider)

                SettingsRow(
                    title = "Privacy & security",
                    onClick = { showPrivacyDialog = true }
                )
                HorizontalDivider(color = SteppyDivider)

                SettingsRow(
                    title = "Help & support",
                    onClick = { showHelpDialog = true }
                )
            }
        }

        if (cloudState.isAvailable) {
            CloudBackupCard(
                cloudState = cloudState,
                onSignInClick = { showSignInDialog = true },
                onBackUpToCloud = onBackUpToCloud,
                onRestoreFromCloud = onRestoreFromCloud,
                onSignOut = onSignOut,
                onDeleteAccountClick = { showDeleteAccountDialog = true }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onResetAllData,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SteppyMintLight,
                contentColor = SteppyTealDark
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
        ) {
            Text("Log out / Reset app", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    trailingText: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) SteppyDarkNavy else SteppyTextGray
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trailingText != null) {
                Text(
                    text = trailingText,
                    color = SteppyTealDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = SteppyTextGray
            )
        }
    }
}

@Composable
private fun EditProfileDialog(
    currentName: String,
    currentMascot: Mascot,
    onDismiss: () -> Unit,
    onSave: (String, Mascot) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var mascot by remember { mutableStateOf(currentMascot) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display name") },
                    singleLine = true
                )
                Text("Companion mascot:", fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Mascot.entries.forEach { item ->
                        FilterChip(
                            selected = mascot == item,
                            onClick = { mascot = item },
                            label = { Text(item.emoji, fontSize = 20.sp) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, mascot)
                    onDismiss()
                },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Optional height for the estimated distance (PROJECT_PLAN §5 "Estimated distance").
 * An empty field clears the height; the 100–250 cm range is checked by the ViewModel.
 */
@Composable
private fun HeightEditDialog(
    currentHeightCm: Int?,
    onDismiss: () -> Unit,
    onSaveHeight: (Int?) -> Unit
) {
    var heightText by remember { mutableStateOf(currentHeightCm?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Height (optional)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Only used to estimate your walking distance on Today. " +
                            "Leave it empty to use a typical stride instead.",
                    fontSize = 14.sp
                )
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = DistanceText.sanitizeHeightInput(it) },
                    label = { Text("Height in cm (100 - 250)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveHeight(DistanceText.parseHeightInput(heightText))
                    onDismiss()
                },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * The optional account and cloud backup in Profile (PROJECT_PLAN §5 "Cloud backup with an
 * account", §7). Says what is uploaded before any sign-in; the buttons wait while [cloudState]
 * is busy.
 */
@Composable
private fun CloudBackupCard(
    cloudState: CloudBackupUiState,
    onSignInClick: () -> Unit,
    onBackUpToCloud: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccountClick: () -> Unit
) {
    val account = cloudState.account
    val enabled = !cloudState.isBusy

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SteppyCardWhite),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Cloud backup (optional)",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SteppyDarkNavy
                )
                Text(
                    text = CLOUD_BACKUP_EXPLANATION,
                    fontSize = 13.sp,
                    color = SteppyTextGray
                )
                if (account != null) {
                    Text(
                        text = "Signed in as ${account.email ?: "your account"}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SteppyTealDark
                    )
                }
                if (cloudState.isBusy) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "Cloud backup is working, please wait" }
                    )
                }
            }
            HorizontalDivider(color = SteppyDivider)

            if (account == null) {
                SettingsRow(
                    title = "Sign in / create account",
                    enabled = enabled,
                    onClick = onSignInClick
                )
            } else {
                SettingsRow(title = "Back up now", enabled = enabled, onClick = onBackUpToCloud)
                HorizontalDivider(color = SteppyDivider)
                SettingsRow(title = "Restore from cloud", enabled = enabled, onClick = onRestoreFromCloud)
                HorizontalDivider(color = SteppyDivider)
                SettingsRow(title = "Sign out", enabled = enabled, onClick = onSignOut)
                HorizontalDivider(color = SteppyDivider)
                SettingsRow(title = "Delete account", enabled = enabled, onClick = onDeleteAccountClick)
            }
        }
    }
}

/** What the cloud backup uploads and why, shown before an account is created (PROJECT_PLAN §7). */
private const val CLOUD_BACKUP_EXPLANATION =
    "Steppy works fully without an account. If you sign in, your backup (settings, progress and " +
            "full step history, the same as a backup file) is copied to a private cloud copy in " +
            "the EU that only you can read, so you can restore it on a new phone. It is used for " +
            "nothing else. Without an account, nothing leaves this phone."

/**
 * Email and password for the optional account. The buttons are enabled once
 * [CloudCredentials.canSubmit] accepts the fields; sign-in errors appear in the banner.
 */
@Composable
private fun CloudSignInDialog(
    onDismiss: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val canSubmit = CloudCredentials.canSubmit(email, password)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign in / create account", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(CLOUD_BACKUP_EXPLANATION, fontSize = 14.sp)
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    supportingText = {
                        Text("At least ${CloudCredentials.MIN_PASSWORD_LENGTH} characters")
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        onSignUp(email, password)
                        onDismiss()
                    },
                    enabled = canSubmit,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Create account")
                }
                Button(
                    onClick = {
                        onSignIn(email, password)
                        onDismiss()
                    },
                    enabled = canSubmit,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Sign in")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

/** Asks before the account and its cloud backup are deleted; the data on this phone stays. */
@Composable
private fun DeleteAccountDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete your account?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "Your account and its cloud backup will be deleted from the server. " +
                        "The data on this phone stays. This needs an internet connection and can't be undone."
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SteppyErrorRed),
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Delete account")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

/** Asks before imported session data replaces the current progress. */
@Composable
fun RestoreConfirmDialog(
    backup: Backup,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val formatter = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }
    val dateFormatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val restored = remember(backup) {
        SteppyUiState().withSettings(backup.settings).withProgress(backup.progress)
    }
    val days = backup.history.days.size
    val streak = restored.currentStreak

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Replace your current progress?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "Session from ${backup.createdOn.format(dateFormatter)}: " +
                        "${formatter.format(days)} ${if (days == 1) "day" else "days"} of activity, " +
                        "a ${formatter.format(streak)}-day streak and ${formatter.format(restored.totalXP)} XP.\n\n" +
                        "Your current steps, streak, XP, challenges and settings will be replaced. This can't be undone."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = SteppyErrorRed),
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Replace")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}