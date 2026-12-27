package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.onGoogleSignInClicked
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberAlertLight
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedLight
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenLight

@Composable
fun GoogleSignInButton(
    language: AppLanguage,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(
            containerColor = DeepNavy,
            contentColor = CrispWhite
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = CrispWhite,
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text = bi("Google দিয়ে সাইন ইন করুন", "Sign in with Google", language),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }
    }
}

@Composable
fun HishabTopBar(
    businessName: String,
    language: AppLanguage,
    isOnline: Boolean,
    pendingCount: Int,
    hasConflict: Boolean,
    demoMode: Boolean,
    onToggleLanguage: () -> Unit,
    onSyncClick: () -> Unit,
    onBusinessClick: () -> Unit
) {
    Surface(
        color = CrispWhite,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onBusinessClick() }
                        .padding(vertical = 4.dp, horizontal = 4.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.hishab_brand_mark),
                        contentDescription = "Hishab AI Logo",
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = businessName.ifBlank { bi("হিসাব AI", "Hishab AI", language) },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DeepNavy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        SyncStatusChip(
                            isOnline = isOnline,
                            pendingCount = pendingCount,
                            hasConflict = hasConflict,
                            demoMode = demoMode,
                            language = language,
                            onClick = onSyncClick
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    onClick = onToggleLanguage,
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("language_toggle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = "Switch Language",
                            tint = DeepNavy,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (language == AppLanguage.BN) "বাংলা" else "EN",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = DeepNavy
                        )
                    }
                }
            }

            if (demoMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AmberAlertLight)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = "Demo Mode",
                        tint = AmberAlert,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = bi(
                            "ডেমো মোড চালু আছে — এটি নমুনা হিসাব (আসল ডেটা আলাদা আছে)",
                            "Demo Mode Active — Sample accounting data (real data is separate)",
                            language
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF92400E)
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncStatusChip(
    isOnline: Boolean,
    pendingCount: Int,
    hasConflict: Boolean,
    demoMode: Boolean,
    language: AppLanguage,
    onClick: () -> Unit
) {
    val (bg, fg, icon, text) = when {
        demoMode -> Quad(AmberAlertLight, AmberAlert, Icons.Rounded.Science, bi("ডেমো", "Demo", language))
        hasConflict -> Quad(LossRedLight, LossRed, Icons.Rounded.SyncProblem, bi("সিঙ্ক কনফ্লিক্ট", "Sync Conflict", language))
        !isOnline && pendingCount > 0 -> Quad(AmberAlertLight, AmberAlert, Icons.Rounded.CloudOff, bi("অফলাইন ($pendingCount পেন্ডিং)", "Offline ($pendingCount pending)", language))
        !isOnline -> Quad(LossRedLight, LossRed, Icons.Rounded.CloudOff, bi("অফলাইন", "Offline", language))
        pendingCount > 0 -> Quad(AmberAlertLight, AmberAlert, Icons.Rounded.SyncProblem, bi("সিঙ্ক হচ্ছে ($pendingCount)", "Syncing ($pendingCount)", language))
        else -> Quad(ProfitGreenLight, ProfitGreen, Icons.Rounded.CloudDone, bi("অনলাইন • সিঙ্কড", "Online • Synced", language))
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = text, tint = fg, modifier = Modifier.size(12.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1)
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
