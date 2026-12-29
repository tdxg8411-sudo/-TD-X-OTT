package com.tdx.ott

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val page = Color(0xFF090B12)
private val tile = Color(0xFF171B28)
private val violet = Color(0xFF7C5CFF)
private data class TitleCard(val name: String, val genre: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OttHome() }
    }
}

@Composable
private fun OttHome() {
    val titles = listOf(
        TitleCard("The Last Orbit", "Sci-Fi"),
        TitleCard("Shadow City", "Action"),
        TitleCard("Little Dragon", "Anime"),
        TitleCard("Ocean Secrets", "Drama"),
        TitleCard("Neon Racer", "Anime")
    )
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<TitleCard?>(null) }
    MaterialTheme(colorScheme = darkColorScheme(primary = violet, background = page, surface = tile)) {
        Surface(Modifier.fillMaxSize(), color = page) {
            Column(Modifier.padding(18.dp)) {
                Text("TD X OTT", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
                Text("Movies • Web Series • Anime", color = Color.LightGray)
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text("Search titles...") }, singleLine = true)
                Spacer(Modifier.height(18.dp))
                if (selected != null) {
                    Text(selected!!.name, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Demo detail page. Connect licensed video sources for playback.", color = Color.LightGray)
                    Button(onClick = { selected = null }) { Text("Back") }
                } else {
                    Text("Featured", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(titles.filter { it.name.contains(search, true) || it.genre.contains(search, true) }) { item ->
                            Column(Modifier.width(150.dp).background(tile).clickable { selected = item }.padding(12.dp)) {
                                Box(Modifier.fillMaxWidth().height(95.dp).background(Color(0xFF303653)),
                                    contentAlignment = Alignment.Center) { Text("▶", color = Color.White, fontSize = 30.sp) }
                                Spacer(Modifier.height(8.dp))
                                Text(item.name, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(item.genre, color = Color.LightGray, fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("Browse", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    listOf("Movies", "Web Series", "Anime").forEach {
                        Text(it, color = Color.LightGray, modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }
    }
}
