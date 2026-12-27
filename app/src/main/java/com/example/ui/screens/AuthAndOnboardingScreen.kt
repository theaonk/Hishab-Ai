package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.AppLanguage
import com.example.core.attemptAutoSignIn
import com.example.core.bi
import com.example.core.parseLocalizedDouble
import com.example.ui.components.GoogleSignInButton
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.NavyLight
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.TextSecondary

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var language by remember { mutableStateOf(AppLanguage.BN) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { /* Interactive button ready */ },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepNavy, NavyLight, SoftSlate)
                )
            )
            .systemBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    onClick = {
                        language = if (language == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = CrispWhite.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (language == AppLanguage.BN) "English" else "বাংলা",
                        color = CrispWhite,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(26.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.hishab_brand_mark),
                        contentDescription = "Hishab AI",
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = bi("হিসাব AI", "Hishab AI", language),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepNavy
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bi(
                            "কথায় কথায় ব্যবসার সহজ ও নির্ভুল হিসাব",
                            "Effortless Bangla voice-first accounting for your business",
                            language
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    FeatureBullet(
                        icon = Icons.Rounded.Mic,
                        title = bi("বাংলায় বলুন, হিসাব রাখুন", "Speak naturally in Bangla", language),
                        subtitle = bi("বিক্রি, খরচ, বাকি ও মজুদ স্বয়ংক্রিয়ভাবে লিখুন", "Record sales, expenses, dues & stock by voice", language)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FeatureBullet(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = bi("নির্ভুল লাভ-ক্ষতি ও ক্যাশবুক", "Accurate double-entry accounting", language),
                        subtitle = bi("দৈনিক, মাসিক ও বাৎসরিক AI আর্থিক রিপোর্ট", "Daily, monthly & year-end AI insights", language)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FeatureBullet(
                        icon = Icons.Rounded.Security,
                        title = bi("আপনার ব্যবসার সম্পূর্ণ সুরক্ষা", "Private & isolated business ledger", language),
                        subtitle = bi("অফলাইনে কাজ করে এবং নিরাপদে ক্লাউডে সিঙ্ক হয়", "Works offline and syncs securely to cloud", language)
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage!!,
                            color = LossRed,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }

                    GoogleSignInButton(
                        language = language,
                        onAuthSuccess = {
                            errorMessage = null
                            onAuthSuccess()
                        },
                        onAuthError = { msg -> errorMessage = msg }
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureBullet(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = DeepNavy, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = DeepNavy)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusinessOnboardingScreen(
    defaultName: String,
    defaultEmail: String?,
    initialLanguage: AppLanguage,
    onComplete: (
        ownerName: String,
        phone: String?,
        email: String?,
        businessName: String,
        category: String,
        address: String?,
        openingCash: Double,
        lang: AppLanguage
    ) -> Unit
) {
    var lang by remember { mutableStateOf(initialLanguage) }
    var ownerName by remember { mutableStateOf(defaultName) }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(defaultEmail.orEmpty()) }
    var businessName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("মুদি দোকান") }
    var address by remember { mutableStateOf("") }
    var openingCashText by remember { mutableStateOf("0") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val categories = listOf("মুদি দোকান", "ফার্মেসি", "কাপড় ও ফ্যাশন", "ইলেকট্রনিক্স", "রেস্টুরেন্ট", "সার্ভিস / অন্যান্য")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftSlate)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Storefront, contentDescription = null, tint = DeepNavy, modifier = Modifier.size(30.dp))
                    Text(
                        bi("আপনার ব্যবসা সেটআপ করুন", "Set Up Your Business", lang),
                        style = MaterialTheme.typography.headlineSmall,
                        color = DeepNavy
                    )
                }
                FilterChip(
                    selected = lang == AppLanguage.BN,
                    onClick = { lang = if (lang == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN },
                    label = { Text(if (lang == AppLanguage.BN) "বাংলা" else "EN") }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text(bi("মালিকের নাম *", "Owner Name *", lang)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_owner_name")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(bi("মোবাইল নম্বর", "Phone Number", lang)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_phone")
                    )

                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text(bi("দোকান বা ব্যবসার নাম *", "Business Name *", lang)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_business_name")
                    )

                    Text(
                        bi("ব্যবসার ধরন", "Business Category", lang),
                        style = MaterialTheme.typography.labelLarge,
                        color = DeepNavy
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(bi("ঠিকানা (ঐচ্ছিক)", "Business Address (Optional)", lang)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = openingCashText,
                        onValueChange = { openingCashText = it },
                        label = { Text(bi("শুরুর নগদ টাকা (৳)", "Opening Cash Balance (৳)", lang)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_opening_cash")
                    )

                    if (!validationError.isNullOrBlank()) {
                        Text(validationError!!, color = LossRed, style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = {
                            if (ownerName.isBlank() || businessName.isBlank()) {
                                validationError = bi(
                                    "অনুগ্রহ করে মালিকের নাম ও ব্যবসার নাম লিখুন।",
                                    "Please enter owner name and business name.",
                                    lang
                                )
                            } else {
                                val cash = (parseLocalizedDouble(openingCashText) ?: 0.0).coerceAtLeast(0.0)
                                onComplete(
                                    ownerName.trim(),
                                    phone.trim().takeIf { it.isNotBlank() },
                                    email.trim().takeIf { it.isNotBlank() },
                                    businessName.trim(),
                                    category,
                                    address.trim().takeIf { it.isNotBlank() },
                                    cash,
                                    lang
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen, contentColor = CrispWhite),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_submit_button")
                    ) {
                        Text(
                            bi("ব্যবসা শুরু করুন", "Start Business Accounting", lang),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
