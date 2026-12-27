package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.formatTaka
import com.example.core.parseLocalizedDouble
import com.example.data.local.PendingMutationEntity
import com.example.domain.BusinessProfile
import com.example.domain.UserProfile
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberAlertLight
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    userProfile: UserProfile?,
    businesses: List<BusinessProfile>,
    activeBusiness: BusinessProfile?,
    language: AppLanguage,
    autoSpeak: Boolean,
    demoMode: Boolean,
    isOnline: Boolean,
    pendingMutations: List<PendingMutationEntity>,
    onLanguageChange: (AppLanguage) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    onSwitchBusiness: (String) -> Unit,
    onCreateBusiness: (name: String, category: String, address: String?, phone: String?, openingCash: Double) -> Unit,
    onManualSync: () -> Unit,
    onResolveKeepLocal: (String) -> Unit,
    onResolveDiscardLocal: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var showNewBizDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(SoftSlate),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Owner Account Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        userProfile?.name ?: bi("ব্যবহারকারী", "Account Owner", language),
                        style = MaterialTheme.typography.titleLarge,
                        color = DeepNavy
                    )
                    if (!userProfile?.email.isNullOrBlank()) {
                        Text(userProfile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    if (!userProfile?.phoneNumber.isNullOrBlank()) {
                        Text(userProfile?.phoneNumber.orEmpty(), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        // Businesses & Multi-Business Isolation Switcher
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            bi("আপনার ব্যবসাসমূহ", "Your Businesses", language),
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepNavy
                        )
                        TextButton(onClick = { showNewBizDialog = true }) {
                            Icon(Icons.Rounded.AddBusiness, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(bi("নতুন ব্যবসা", "Add", language))
                        }
                    }

                    businesses.forEach { biz ->
                        val isSelected = biz.id == activeBusiness?.id && !demoMode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer else SoftSlate,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onSwitchBusiness(biz.id) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Storefront, contentDescription = null, tint = DeepNavy)
                                Column {
                                    Text(biz.businessName, style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                                    Text(
                                        "${biz.category} • ${bi("শুরুর ক্যাশ:", "Opening:", language)} ${formatTaka(biz.openingCash, language)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = ProfitGreen)
                            }
                        }
                    }
                }
            }
        }

        // Language & Voice Preferences
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(bi("ভাষা ও ভয়েস সেটিংস", "Language & Voice", language), style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = language == AppLanguage.BN,
                            onClick = { onLanguageChange(AppLanguage.BN) },
                            label = { Text("বাংলা (Bangla)") }
                        )
                        FilterChip(
                            selected = language == AppLanguage.EN,
                            onClick = { onLanguageChange(AppLanguage.EN) },
                            label = { Text("English") }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bi("ভয়েসে উত্তর শোনান (TTS)", "Speak AI Replies Aloud", language), style = MaterialTheme.typography.bodyMedium)
                            Text(bi("AI হিসাবরক্ষকের উত্তর বাংলা কণ্ঠে শোনাবে", "Reads AI accountant responses aloud", language), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        Switch(checked = autoSpeak, onCheckedChange = onAutoSpeakChange)
                    }
                }
            }
        }

        // Offline Sync & Conflict Resolution
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null, tint = DeepNavy)
                        Text(bi("সিঙ্ক ও ব্যাকআপ অবস্থা", "Sync & Backup Status", language), style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                    }
                    Text(
                        text = if (isOnline) {
                            bi("ইন্টারনেট সংযোগ সক্রিয়। পেন্ডিং আইটেম: ${pendingMutations.size}", "Online. Pending queue: ${pendingMutations.size}", language)
                        } else {
                            bi("অফলাইন মোড। নতুন লেনদেন লোকাল স্টোরেজে নিরাপদ থাকবে।", "Offline. Transactions are cached locally until online.", language)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = onManualSync,
                        enabled = isOnline,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(bi("এখনই ক্লাউডে সিঙ্ক করুন", "Sync Now", language))
                    }

                    pendingMutations.filter { it.hasConflict }.forEach { conflict ->
                        Card(colors = CardDefaults.cardColors(containerColor = AmberAlertLight)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(bi("সিঙ্ক কনফ্লিক্ট পাওয়া গেছে", "Sync Conflict Detected", language), style = MaterialTheme.typography.labelLarge, color = AmberAlert)
                                Text(conflict.errorMessage ?: conflict.targetDocId, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onResolveKeepLocal(conflict.mutationId) }, modifier = Modifier.weight(1f)) {
                                        Text(bi("লোকাল রাখুন", "Keep Local", language))
                                    }
                                    OutlinedButton(onClick = { onResolveDiscardLocal(conflict.mutationId) }, modifier = Modifier.weight(1f)) {
                                        Text(bi("ক্লাউড রাখুন", "Keep Cloud", language))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Demo Mode Toggle (Clearly Isolated)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Science, contentDescription = null, tint = AmberAlert)
                        Column {
                            Text(bi("ডেমো মোড (নমুনা ডেটা)", "Demo Mode (Sample Data)", language), style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                            Text(
                                bi("নমুনা ব্যবসার হিসাব ও চার্ট দেখুন; আপনার আসল ডেটা সুরক্ষিত থাকবে।", "Explore sample business data safely without touching real records.", language),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                    Switch(
                        checked = demoMode,
                        onCheckedChange = onDemoModeChange,
                        modifier = Modifier.testTag("demo_mode_switch")
                    )
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LossRed),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(bi("সাইন আউট করুন", "Sign Out", language))
            }
        }
    }

    if (showNewBizDialog) {
        CreateBusinessDialog(
            language = language,
            onDismiss = { showNewBizDialog = false },
            onCreate = { name, cat, addr, phone, cash ->
                onCreateBusiness(name, cat, addr, phone, cash)
                showNewBizDialog = false
            }
        )
    }
}

@Composable
private fun CreateBusinessDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onCreate: (String, String, String?, String?, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("মুদি দোকান") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var cash by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(bi("নতুন ব্যবসা তৈরি করুন", "Create New Business", language), color = DeepNavy) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(bi("ব্যবসার নাম *", "Business Name *", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(bi("ধরন", "Category", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(bi("ফোন (ঐচ্ছিক)", "Phone (Optional)", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(bi("ঠিকানা (ঐচ্ছিক)", "Address (Optional)", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cash,
                    onValueChange = { cash = it },
                    label = { Text(bi("প্রারম্ভিক নগদ (৳)", "Opening Cash (৳)", language)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(
                            name.trim(),
                            category.trim().ifBlank { "General" },
                            address.trim().takeIf { it.isNotBlank() },
                            phone.trim().takeIf { it.isNotBlank() },
                            (parseLocalizedDouble(cash) ?: 0.0).coerceAtLeast(0.0)
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen)
            ) {
                Text(bi("তৈরি করুন", "Create", language))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(bi("বাতিল", "Cancel", language)) }
        }
    )
}
