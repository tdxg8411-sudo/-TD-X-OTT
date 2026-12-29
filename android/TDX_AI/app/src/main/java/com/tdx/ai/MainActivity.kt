package com.tdx.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val page = Color(0xFF090B12)
private val panel = Color(0xFF171B28)
private val violet = Color(0xFF7C5CFF)
private data class ChatMessage(val body: String, val user: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AiChat() }
    }
}

@Composable
private fun AiChat() {
    var input by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf(
        ChatMessage("नमस्ते! मैं TD X AI हूँ। मुझसे कुछ भी पूछें।", false)
    ) }
    MaterialTheme(colorScheme = darkColorScheme(primary = violet, background = page, surface = panel)) {
        Surface(Modifier.fillMaxSize(), color = page) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).background(violet, CircleShape), contentAlignment = Alignment.Center) {
                        Text("🤖", fontSize = 25.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("TD X AI", color = Color.White, fontSize = 24.sp)
                        Text("Your personal assistant", color = Color.LightGray, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(16.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(messages) { msg ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement =
                            if (msg.user) Arrangement.End else Arrangement.Start) {
                            Surface(color = if (msg.user) violet else panel, shape = MaterialTheme.shapes.large) {
                                Text(msg.body, color = Color.White, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(input, { input = it }, Modifier.weight(1f),
                        placeholder = { Text("Message TD X AI...") }, singleLine = true)
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val text = input.trim()
                        if (text.isNotEmpty()) {
                            messages.add(ChatMessage(text, true))
                            messages.add(ChatMessage("यह डेमो UI है। असली AI जवाबों के लिए सुरक्षित backend API जोड़ना बाकी है।", false))
                            input = ""
                        }
                    }) { Text("Send") }
                }
            }
        }
    }
}
