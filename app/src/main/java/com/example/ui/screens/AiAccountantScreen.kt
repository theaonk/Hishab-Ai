package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.formatTaka
import com.example.data.ai.PendingAiTransaction
import com.example.data.ai.VoiceUiState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberAlertLight
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedLight
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenLight
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ChatMessage

@Composable
fun AiAccountantScreen(
    messages: List<ChatMessage>,
    aiThinking: Boolean,
    voiceState: VoiceUiState,
    autoSpeak: Boolean,
    language: AppLanguage,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onSendText: (String) -> Unit,
    onAudioFileSelected: (android.net.Uri) -> Unit,
    onConfirmPending: (String, PendingAiTransaction) -> Unit,
    onDismissPending: (String, String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    var inputText by remember { mutableStateOf("") }
    var permissionDeniedNote by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onStartListening()
        } else {
            permissionDeniedNote = true
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAudioFileSelected(uri)
    }

    LaunchedEffect(messages.size, aiThinking, isImeVisible) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftSlate)
    ) {
        // Voice controls header strip
        Surface(color = CrispWhite, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi("AI ভয়েস হিসাবরক্ষক", "AI Voice Accountant", language),
                    style = MaterialTheme.typography.titleMedium,
                    color = DeepNavy
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (voiceState.isSpeaking) {
                        AssistChip(
                            onClick = onStopSpeaking,
                            label = { Text(bi("থামুন", "Stop", language)) },
                            leadingIcon = { Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    IconButton(
                        onClick = { onToggleAutoSpeak(!autoSpeak) },
                        modifier = Modifier.testTag("tts_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (autoSpeak) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Toggle voice reply",
                            tint = if (autoSpeak) ProfitGreen else TextMuted
                        )
                    }
                }
            }
        }

        // Chat Messages Thread
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CrispWhite),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = bi(
                                    "আসসালামু আলাইকুম! আমি আপনার হিসাব AI।",
                                    "Hello! I am Hishab AI, your business accountant.",
                                    language
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = DeepNavy
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = bi(
                                    "নিচের মাইক্রোফোনে চাপ দিয়ে বাংলায় কথা বলুন অথবা বক্সে লিখে আপনার হিসাব জিজ্ঞাসা করুন।",
                                    "Tap the microphone button below to speak naturally, or type your accounting entry or question.",
                                    language
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    language = language,
                    onSpeak = { onSpeakMessage(msg.text) },
                    onConfirmPending = { pending -> onConfirmPending(msg.id, pending) },
                    onDismissPending = { pendingId -> onDismissPending(msg.id, pendingId) }
                )
            }

            if (aiThinking) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = DeepNavy)
                        Text(
                            bi("হিসাব যাচাই ও বিশ্লেষণ হচ্ছে...", "Calculating & checking ledger...", language),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Live Listening Banner or Error
        if (voiceState.isListening || !voiceState.error.isNullOrBlank() || permissionDeniedNote) {
            Surface(
                color = if (voiceState.isListening) ProfitGreenLight else LossRedLight,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when {
                        voiceState.isListening -> voiceState.partialTranscript.ifBlank {
                            bi("শুনছি... বাংলায় বলুন", "Listening... speak now", language)
                        }
                        permissionDeniedNote -> bi(
                            "ভয়েস ইনপুটের জন্য মাইক্রোফোন অনুমতি প্রয়োজন।",
                            "Microphone permission is needed for voice input.",
                            language
                        )
                        else -> voiceState.error.orEmpty()
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (voiceState.isListening) ProfitGreen else LossRed,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Voice Mic + Text Input Dock
        Surface(color = CrispWhite, shadowElevation = 6.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                        modifier = Modifier.testTag("audio_upload_button")
                    ) {
                        Icon(
                            Icons.Rounded.AudioFile,
                            contentDescription = bi("অডিও ফাইল আপলোড", "Upload audio file", language),
                            tint = DeepNavy
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                bi("বাংলা বা ইংরেজিতে লিখুন...", "Type in Bangla or English...", language),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f).testTag("ai_chat_input")
                    )

                    if (isImeVisible) {
                        IconButton(
                            onClick = {
                                if (voiceState.isListening) {
                                    onStopListening()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onStartListening()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.testTag("ai_compact_mic_button")
                        ) {
                            Icon(
                                imageVector = if (voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = bi("ভয়েস ইনপুট", "Voice input", language),
                                tint = if (voiceState.isListening) LossRed else DeepNavy
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val t = inputText.trim()
                            if (t.isNotBlank()) {
                                inputText = ""
                                onSendText(t)
                            }
                        },
                        enabled = inputText.isNotBlank() && !aiThinking,
                        modifier = Modifier.testTag("ai_send_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = if (inputText.isNotBlank()) DeepNavy else TextMuted
                        )
                    }
                }

                if (!isImeVisible) {
                    Spacer(modifier = Modifier.height(8.dp))

                    // Prominent Large Voice Microphone Button when keyboard is closed
                    LargeMicButton(
                        isListening = voiceState.isListening,
                        language = language,
                        onClick = {
                            if (voiceState.isListening) {
                                onStopListening()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) onStartListening()
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LargeMicButton(
    isListening: Boolean,
    language: AppLanguage,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.08f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isListening) LossRed else DeepNavy,
            contentColor = CrispWhite
        ),
        shape = RoundedCornerShape(30.dp),
        modifier = Modifier
            .scale(pulseScale)
            .fillMaxWidth(0.78f)
            .height(54.dp)
            .testTag("ai_large_mic_button")
    ) {
        Icon(
            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
            contentDescription = "Microphone",
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (isListening) {
                bi("শোনা বন্ধ করুন", "Stop Listening", language)
            } else {
                bi("ট্যাপ করে বাংলায় বলুন", "Tap & Speak Bangla", language)
            },
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    language: AppLanguage,
    onSpeak: () -> Unit,
    onConfirmPending: (PendingAiTransaction) -> Unit,
    onDismissPending: (String) -> Unit
) {
    val align = if (message.isUser) Alignment.End else Alignment.Start
    val bubbleColor = when {
        message.isError -> LossRedLight
        message.isUser -> DeepNavy
        else -> CrispWhite
    }
    val textColor = when {
        message.isError -> LossRed
        message.isUser -> CrispWhite
        else -> DeepNavy
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            shadowElevation = if (message.isUser) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor
                )
                if (!message.isUser && !message.isError) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = onSpeak,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Speak",
                                tint = ProfitGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Recorded transaction receipts
        message.recordedTransactions.forEach { tx ->
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = ProfitGreenLight),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.widthIn(max = 330.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ProfitGreen)
                    Column {
                        Text(
                            text = "${tx.typeEnum.label(language)} ${bi("রেকর্ড হয়েছে", "Recorded", language)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF065F46)
                        )
                        Text(
                            text = "${tx.productName ?: tx.category ?: tx.note ?: ""} — ${formatTaka(tx.amount, language)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF065F46)
                        )
                    }
                }
            }
        }

        // Pending confirmation cards (for ambiguous or duplicate items)
        message.pendingConfirmations.forEach { pending ->
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = AmberAlertLight),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.widthIn(max = 330.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = bi("নিশ্চিত করুন", "Please Confirm", language),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = AmberAlert
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (language == AppLanguage.BN) pending.summaryBn else pending.summaryEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepNavy
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onConfirmPending(pending) },
                            colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(bi("সংরক্ষণ করুন", "Confirm", language))
                        }
                        OutlinedButton(
                            onClick = { onDismissPending(pending.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(bi("বাতিল", "Cancel", language))
                        }
                    }
                }
            }
        }
    }
}
