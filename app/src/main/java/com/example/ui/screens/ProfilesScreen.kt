package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.CountryProfile
import com.example.data.model.TestAccount
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.QuantumPurple
import com.example.ui.theme.RoseError
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfilesScreen(
    countryProfiles: List<CountryProfile>,
    testAccounts: List<TestAccount>,
    onSelectCountry: (CountryProfile) -> Unit,
    onAddCountry: (String, String, String, String, Long, String) -> Unit,
    onAddAccount: (String, String, String, String, Long) -> Unit,
    onRenewAccount: (TestAccount) -> Unit,
    onSignOutAccount: (TestAccount) -> Unit,
    onDeleteAccount: (TestAccount) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddRegionDialog by remember { mutableStateOf(false) }
    var showAddAccountDialog by remember { mutableStateOf(false) }

    if (showAddRegionDialog) {
        AddCountryDialog(
            onDismiss = { showAddRegionDialog = false },
            onSave = { code, name, lang, tz, width, notes ->
                onAddCountry(code, name, lang, tz, width, notes)
                showAddRegionDialog = false
            }
        )
    }

    if (showAddAccountDialog) {
        AddTestAccountDialog(
            onDismiss = { showAddAccountDialog = false },
            onSave = { label, email, platform, secret, hours ->
                onAddAccount(label, email, platform, secret, hours)
                showAddAccountDialog = false
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showAddRegionDialog = true
                    else showAddAccountDialog = true
                },
                containerColor = ElectricBlue,
                contentColor = Color.White,
                modifier = Modifier.testTag("profiles_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Profile")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Regions & Encrypted Accounts",
                        style = MaterialTheme.typography.titleLarge
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("tab_country_profiles")
                        ) {
                            Text("Country Profiles")
                        }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("tab_test_accounts")
                        ) {
                            Text("Test Accounts")
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            color = ElectricBlue.copy(alpha = 0.08f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Applies standard Accept-Language, timezone metadata, and viewport dimensions to authorized test sessions without spoofing identities or bypassing platform security.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    items(countryProfiles, key = { it.id.ifBlank { it.countryCode } }) { profile ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (profile.active) 1.5.dp else 1.dp,
                                    color = if (profile.active) ElectricBlue else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                    shape = MaterialTheme.shapes.medium
                                )
                                .clickable { onSelectCountry(profile) }
                                .testTag("country_card_${profile.countryCode}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Public, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "${profile.countryName} (${profile.countryCode})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "${profile.languageTag} • ${profile.timezoneId} • ${profile.viewportWidthDp}dp",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = QuantumPurple
                                    )
                                    if (profile.regionNotes.isNotBlank()) {
                                        Text(
                                            text = profile.regionNotes,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (profile.active) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Active Profile",
                                        tint = EmeraldOnline
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            color = QuantumPurple.copy(alpha = 0.08f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = QuantumPurple, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Passwords & session tokens are encrypted locally via Android Keystore AES-256-GCM and are never exposed in logs, Firestore, or screenshots.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (testAccounts.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = QuantumPurple, modifier = Modifier.size(32.dp))
                                    Text("No Authorized Test Accounts", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Tap + to store an authorized QA test profile.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    items(testAccounts, key = { it.id.ifBlank { it.email } }) { account ->
                        val expired = account.sessionExpiresAtEpochMs > 0L &&
                            System.currentTimeMillis() > account.sessionExpiresAtEpochMs
                        val displayStatus = if (expired && account.loginStatus == "ACTIVE") "EXPIRED" else account.loginStatus
                        val statusColor = when (displayStatus) {
                            "ACTIVE" -> EmeraldOnline
                            "EXPIRED" -> AmberWarning
                            else -> RoseError
                        }
                        val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.US)

                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), MaterialTheme.shapes.medium)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(account.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(account.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(text = displayStatus, color = statusColor)
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(text = account.platform, color = ElectricBlue)
                                    Text(
                                        text = if (account.hasStoredSecret) "Secret: •••••••• (Keystore AES)" else "No local secret",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = "Session expires: ${fmt.format(Date(account.sessionExpiresAtEpochMs))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onRenewAccount(account) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Renew 24h")
                                    }
                                    OutlinedButton(
                                        onClick = { onSignOutAccount(account) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Expire")
                                    }
                                    IconButton(onClick = { onDeleteAccount(account) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove Account", tint = RoseError)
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

@Composable
private fun AddCountryDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("en-US") }
    var tz by remember { mutableStateOf("UTC") }
    var width by remember { mutableStateOf("390") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Regional Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Country Code (e.g. FR)") }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Country Name") }, singleLine = true)
                OutlinedTextField(value = lang, onValueChange = { lang = it }, label = { Text("Language Tag (e.g. fr-FR)") }, singleLine = true)
                OutlinedTextField(value = tz, onValueChange = { tz = it }, label = { Text("Timezone (e.g. Europe/Paris)") }, singleLine = true)
                OutlinedTextField(value = width, onValueChange = { width = it.filter(Char::isDigit) }, label = { Text("Viewport Width dp") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Testing Notes") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (code.trim().length >= 2 && name.isNotBlank()) {
                        onSave(code, name, lang, tz, width.toLongOrNull() ?: 390L, notes)
                    }
                }
            ) { Text("Save Profile") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddTestAccountDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("YouTube") }
    var secret by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("24") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Encrypted Test Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Profile Label") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Test Email") }, singleLine = true)
                OutlinedTextField(value = platform, onValueChange = { platform = it }, label = { Text("Platform (TikTok / YouTube / Web)") }, singleLine = true)
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text("Password / Session Secret") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(value = hours, onValueChange = { hours = it.filter(Char::isDigit) }, label = { Text("Session TTL (Hours)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (label.isNotBlank() && email.contains("@") && secret.isNotBlank()) {
                        onSave(label, email, platform, secret, hours.toLongOrNull() ?: 24L)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
            ) { Text("Encrypt & Store") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
