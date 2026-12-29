package com.tdx.ai

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val Night = Color(0xFF080B14)
private val Panel = Color(0xFF141B2B)
private val Panel2 = Color(0xFF1C263A)
private val Cyan = Color(0xFF42D9F5)
private val Purple = Color(0xFF8A6CFF)

private data class ChatMessage(val id: Long, val text: String, val fromUser: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TdXAiApp() }
    }
}

@Composable
private fun TdXAiApp() {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var listeningError by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf(
            ChatMessage(1L, "नमस्ते! मैं TD X AI हूँ। मैं तुम्हारी मदद के लिए तैयार हूँ। नीचे से कोई सवाल चुनो या अपना संदेश लिखो।", false)
        )
    }
    var nextId by remember { mutableLongStateOf(2L) }
    var speechReady by remember { mutableStateOf(false) }
    val tts = remember {
        TextToSpeech(context) { status -> speechReady = status == TextToSpeech.SUCCESS }
    }
    DisposableEffect(Unit) {
        onDispose { tts.stop(); tts.shutdown() }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            input = spoken
            listeningError = ""
        } else {
            listeningError = "आवाज़ समझ नहीं आई। दोबारा कोशिश करो।"
        }
    }

    fun sendMessage(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        messages.add(ChatMessage(nextId++, text, true))
        input = ""
        isLoading = true
        AiClient.send(text) { result ->
            isLoading = false
            val answer = result.getOrElse { error ->
                "AI कनेक्शन अभी तैयार नहीं है: ${error.message ?: "अज्ञात त्रुटि"}"
            }
            messages.add(ChatMessage(nextId++, answer, false))
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            secondary = Purple,
            background = Night,
            surface = Panel,
            onPrimary = Night,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF101A30), Night, Night)))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(48.dp).background(
                        Brush.linearGradient(listOf(Cyan, Purple)), CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) { Text("✦", color = Night, fontSize = 29.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("TD X AI", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).background(Color(0xFFFFC857), CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text(if (BuildConfig.AI_API_URL.isBlank()) "Backend setup required" else "AI backend configured", color = Color(0xFFB9C4D8), fontSize = 11.sp)
                    }
                }
                Text(
                    "NEW CHAT",
                    color = Cyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        messages.clear()
                        messages.add(ChatMessage(nextId++, "नई चैट शुरू हुई। मैं TD X AI हूँ।", false))
                    }.padding(8.dp)
                )
            }

            Surface(
                color = Color(0xFF13283A),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🔒", fontSize = 18.sp)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        "तुम्हारी API key सुरक्षित server पर रहती है। चैट का जवाब TD X AI backend से आएगा।",
                        color = Color(0xFFD5E7F2), fontSize = 11.sp, lineHeight = 16.sp
                    )
                }
            }

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (!msg.fromUser) {
                            Box(Modifier.size(30.dp).background(Panel2, CircleShape), contentAlignment = Alignment.Center) {
                                Text("✦", color = Cyan, fontSize = 17.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Surface(
                            color = if (msg.fromUser) Color(0xFF3444A0) else Panel,
                            shape = RoundedCornerShape(
                                topStart = 18.dp, topEnd = 18.dp,
                                bottomStart = if (msg.fromUser) 18.dp else 5.dp,
                                bottomEnd = if (msg.fromUser) 5.dp else 18.dp
                            ),
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Text(msg.text, color = Color.White, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(13.dp))
                        }
                        if (!msg.fromUser) {
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "🔊",
                                modifier = Modifier.clickable {
                                    if (speechReady) tts.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, "tdx-${msg.id}")
                                }.padding(4.dp),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            if (messages.size == 1) {
                Text("TRY ASKING", color = Color(0xFF8F9CB3), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    listOf("मुझे एक कहानी सुनाओ", "अंग्रेज़ी सिखाओ").forEach { suggestion ->
                        Surface(
                            color = Panel2,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.weight(1f).clickable { sendMessage(suggestion) }
                        ) {
                            Text(suggestion, color = Color(0xFFDCE6F7), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp))
                        }
                    }
                }
            }

            if (isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Cyan, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("TD X AI सोच रहा है…", color = Color(0xFFB9C4D8), fontSize = 11.sp)
                }
            }
            if (listeningError.isNotBlank()) {
                Text(listeningError, color = Color(0xFFFFB4AB), fontSize = 11.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
            Surface(
                color = Panel,
                shape = RoundedCornerShape(25.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
            ) {
                Row(
                    Modifier.padding(start = 8.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        listeningError = ""
                        try {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "TD X AI से बोलें")
                            }
                            voiceLauncher.launch(intent)
                        } catch (_: Exception) {
                            listeningError = "इस फोन में voice recognition उपलब्ध नहीं है।"
                        }
                    }) { Text("🎙️", fontSize = 20.sp) }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("TD X AI से कुछ पूछो…", color = Color(0xFF8492A9), fontSize = 13.sp) },
                        singleLine = false,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Cyan
                        )
                    )
                    IconButton(onClick = { sendMessage(input) }, enabled = input.isNotBlank() && !isLoading) {
                        Box(
                            Modifier.size(42.dp).background(
                                if (input.isNotBlank()) Brush.linearGradient(listOf(Cyan, Purple))
                                else Brush.linearGradient(listOf(Panel2, Panel2)),
                                CircleShape
                            ),
                            contentAlignment = Alignment.Center
                        ) { Text("➤", color = Color.White, fontSize = 20.sp) }
                    }
                }
            }
            Text(
                "TD X AI can make mistakes. Check important information.",
                color = Color(0xFF66738A),
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 7.dp)
            )
        }
    }
}
