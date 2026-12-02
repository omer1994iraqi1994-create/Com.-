package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.data.ai.VoiceAssistantResponse
import com.example.data.local.StoreSettingsEntity
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.util.Formatters

@Composable
fun VoiceAssistantDialog(
    settings: StoreSettingsEntity,
    strings: AppStrings,
    response: VoiceAssistantResponse?,
    onSendCommand: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var commandText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var micError by remember { mutableStateOf<String?>(null) }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                micError = null
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                micError = if (strings.isArabic) "تعذر التقاط الصوت، يمكنك كتابة الأمر أدناه" else "Voice capture unavailable; type your command below"
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val heard = matches?.firstOrNull()
                if (!heard.isNullOrBlank()) {
                    commandText = heard
                    onSendCommand(heard)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startVoiceListening() {
        if (speechRecognizer == null) {
            micError = if (strings.isArabic) "خدمة التعرف على الصوت غير متوفرة على هذا الجهاز، اكتب الأمر أدناه" else "Speech recognition unavailable on this device"
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (strings.isArabic) "ar-IQ" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceAssistant)
        }
        speechRecognizer.startListening(intent)
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) startVoiceListening()
    }

    val samplePrompts = if (strings.isArabic) {
        listOf(
            "كم مبيعات اليوم",
            "إجمالي الديون",
            "ابحث عن أرز",
            "ابحث عن زبون علي",
            "أضف منتج عصير بسعر 1500 الكمية 24",
            "سجل مصروف كهرباء 20000"
        )
    } else {
        listOf(
            "today sales",
            "total debt",
            "search rice",
            "customer ali",
            "add product juice price 1500 qty 24",
            "record expense electricity 20000"
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.voiceAssistant, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = strings.close) }
                }

                // In-app notice for cloud Gemini AI requirement
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusInfoContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = StatusInfo, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (strings.isArabic) {
                                "الأوامر الصوتية تعمل محلياً مع قاعدة البيانات. ميزة التحليل السحابي عبر Gemini تتطلب تفعيل Firebase."
                            } else {
                                "Voice commands execute locally against your database. Cloud Gemini AI insights require enabling Firebase."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusInfo
                        )
                    }
                }

                // Mic Action Button
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    FloatingActionButton(
                        onClick = {
                            if (isListening) {
                                speechRecognizer?.stopListening()
                                isListening = false
                            } else if (hasAudioPermission) {
                                startVoiceListening()
                            } else {
                                audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        shape = CircleShape,
                        containerColor = if (isListening) StatusDanger else EmeraldPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(68.dp).testTag("voice_mic_button")
                    ) {
                        Icon(
                            if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = strings.voiceAssistant,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Text(
                    text = if (isListening) {
                        if (strings.isArabic) "جاري الاستماع..." else "Listening..."
                    } else {
                        if (strings.isArabic) "اضغط على الميكروفون أو اختر أمراً سريعاً:" else "Tap the mic or try a quick command:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                micError?.let {
                    Text(it, color = StatusDanger, style = MaterialTheme.typography.bodySmall)
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(samplePrompts) { sample ->
                        AssistChip(
                            onClick = {
                                commandText = sample
                                onSendCommand(sample)
                            },
                            label = { Text(sample) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        placeholder = { Text(if (strings.isArabic) "اكتب أمراً صوتياً..." else "Type a voice command...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("voice_command_input")
                    )
                    IconButton(
                        onClick = {
                            if (commandText.isNotBlank()) onSendCommand(commandText)
                        },
                        modifier = Modifier.testTag("voice_send_button")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
                    }
                }

                response?.let { res ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(res.replyText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            res.matchedProducts.forEach { p ->
                                Text(
                                    "• ${p.name} — ${Formatters.formatMoney(p.sellingPrice, settings.currencySymbol)} (${if (strings.isArabic) "الكمية" else "Qty"}: ${p.quantity})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            res.matchedCustomers.forEach { c ->
                                Text(
                                    "• ${c.name} (${c.phone}) — ${Formatters.formatMoney(c.totalDebt, settings.currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
