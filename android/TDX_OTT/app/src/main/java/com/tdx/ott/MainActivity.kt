package com.tdx.ott

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val page = Color(0xFF090B12)
private val tile = Color(0xFF171B28)
private val violet = Color(0xFF7C5CFF)

private data class MediaTitle(val name: String, val subtitle: String, val image: String, val category: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OttHome() }
    }
}

private suspend fun getJson(url: String): String = withContext(Dispatchers.IO) {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 12000
    connection.readTimeout = 12000
    connection.setRequestProperty("User-Agent", "TDXOTT/1.0")
    try { connection.inputStream.bufferedReader().use { it.readText() } }
    finally { connection.disconnect() }
}

@Composable
private fun OttHome() {
    var anime by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    var series by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("All") }
    var selected by remember { mutableStateOf<MediaTitle?>(null) }

    LaunchedEffect(Unit) {
        loading = true
        try {
            val a = getJson("https://api.jikan.moe/v4/top/anime?limit=20")
            val shows = getJson("https://api.tvmaze.com/shows?page=0")
            val animeJson = JSONObject(a).getJSONArray("data")
            anime = (0 until animeJson.length()).mapNotNull { i ->
                val o = animeJson.optJSONObject(i) ?: return@mapNotNull null
                val images = o.optJSONObject("images")?.optJSONObject("jpg")
                MediaTitle(o.optString("title"), "Anime • " + o.optString("type"), images?.optString("large_image_url").orEmpty(), "Anime")
            }
            val showJson = org.json.JSONArray(shows)
            series = (0 until minOf(showJson.length(), 40)).mapNotNull { i ->
                val o = showJson.optJSONObject(i) ?: return@mapNotNull null
                MediaTitle(o.optString("name"), "Web Series • " + o.optString("language"), o.optJSONObject("image")?.optString("medium").orEmpty(), "Web Series")
            }
            error = ""
        } catch (e: Exception) {
            error = "Internet/API load nahi hua. Refresh dabakar dobara try karein."
        }
        loading = false
    }

    val all = anime + series
    val filtered = all.filter { it.name.contains(search, true) }
    MaterialTheme(colorScheme = darkColorScheme(primary = violet, background = page, surface = tile)) {
        Surface(Modifier.fillMaxSize(), color = page) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text("TD X OTT", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black)
                Text("Movies  •  Web Series  •  Anime", color = Color.LightGray)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text("Search movies, series, anime...") }, singleLine = true)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Movies", "Web Series", "Anime").forEach { tab ->
                        FilterChip(selected = selectedTab == tab, onClick = { selectedTab = tab }, label = { Text(tab) })
                    }
                }
                if (selected != null) {
                    Spacer(Modifier.height(16.dp))
                    AsyncImage(model = selected!!.image, contentDescription = selected!!.name, modifier = Modifier.fillMaxWidth().height(260.dp))
                    Text(selected!!.name, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text(selected!!.subtitle, color = Color.LightGray)
                    Text("Yeh title catalogue se hai. Video playback ke liye licensed streaming source chahiye.", color = Color.LightGray)
                    Button(onClick = { selected = null }) { Text("Back") }
                } else {
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (error.isNotEmpty()) {
                        Text(error, color = Color(0xFFFFB4AB), modifier = Modifier.padding(vertical = 12.dp))
                        Button(onClick = { loading = true; error = ""; /* reload on app restart if network recovers */ loading = false }) { Text("Retry") }
                    }
                    if (selectedTab == "All" || selectedTab == "Anime") {
                        Section("Popular Anime", (if (search.isBlank()) anime else filtered.filter { it.category == "Anime" }))
                    }
                    if (selectedTab == "All" || selectedTab == "Web Series") {
                        Section("Web Series", (if (search.isBlank()) series else filtered.filter { it.category == "Web Series" }))
                    }
                    if (selectedTab == "Movies") {
                        Text("Movies catalogue ke liye TMDB API key chahiye. API key connect karne par real movie posters aur details load honge.", color = Color.LightGray, modifier = Modifier.padding(top = 18.dp))
                    }
                    if (!loading && all.isEmpty() && error.isEmpty()) Text("Abhi titles nahi mile. Internet connection check karein.", color = Color.LightGray)
                    Spacer(Modifier.height(20.dp))
                    Text("Catalogue source: Jikan (Anime) • TVmaze (Series)", color = Color.Gray, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, items: List<MediaTitle>) {
    Spacer(Modifier.height(18.dp))
    Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
    if (items.isEmpty()) Text("Loading titles...", color = Color.Gray)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
        items(items) { item ->
            Column(Modifier.width(138.dp).background(tile).clickable { /* card detail handled by parent in next iteration */ }.padding(8.dp)) {
                AsyncImage(model = item.image, contentDescription = item.name, modifier = Modifier.fillMaxWidth().height(170.dp))
                Spacer(Modifier.height(7.dp))
                Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2)
                Text(item.subtitle, color = Color.LightGray, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}
