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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private val page = Color(0xFF090B12)
private val tile = Color(0xFF171B28)
private val violet = Color(0xFF7C5CFF)
private data class MediaTitle(val name: String, val subtitle: String, val image: String, val category: String, val overview: String = "")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OttHome() }
    }
}

private suspend fun getJson(url: String): String = withContext(Dispatchers.IO) {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15000
    c.readTimeout = 15000
    c.setRequestProperty("User-Agent", "TDXOTT/1.1")
    try {
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) error("HTTP $code")
        body
    } finally { c.disconnect() }
}

private suspend fun loadAnime(): List<MediaTitle> {
    val data = JSONObject(getJson("https://api.jikan.moe/v4/top/anime?limit=24")).getJSONArray("data")
    return (0 until data.length()).mapNotNull { i ->
        val o = data.optJSONObject(i) ?: return@mapNotNull null
        val image = o.optJSONObject("images")?.optJSONObject("jpg")?.optString("large_image_url").orEmpty()
        MediaTitle(o.optString("title"), "Anime • " + o.optString("type"), image, "Anime", o.optString("synopsis"))
    }
}

private suspend fun loadSeries(): List<MediaTitle> {
    val data = JSONArray(getJson("https://api.tvmaze.com/shows?page=0"))
    return (0 until minOf(data.length(), 40)).mapNotNull { i ->
        val o = data.optJSONObject(i) ?: return@mapNotNull null
        MediaTitle(o.optString("name"), "Web Series • " + o.optString("language"),
            o.optJSONObject("image")?.optString("medium").orEmpty(), "Web Series",
            o.optString("summary").replace(Regex("<[^>]*>"), ""))
    }
}

private suspend fun loadMovies(): List<MediaTitle> {
    val key = BuildConfig.TMDB_API_KEY
    if (key.isBlank()) return emptyList()
    val data = JSONObject(getJson("https://api.themoviedb.org/3/movie/popular?api_key=" +
        URLEncoder.encode(key, "UTF-8") + "&language=en-US&page=1")).getJSONArray("results")
    return (0 until data.length()).mapNotNull { i ->
        val o = data.optJSONObject(i) ?: return@mapNotNull null
        val poster = o.optString("poster_path")
        MediaTitle(o.optString("title"), "Movie • " + o.optString("release_date"), if (poster.isBlank() || poster == "null") "" else "https://image.tmdb.org/t/p/w500$poster", "Movies", o.optString("overview"))
    }
}

@Composable
private fun OttHome() {
    var movies by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    var series by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    var anime by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Internet catalogue ready") }
    var search by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("All") }
    var selected by remember { mutableStateOf<MediaTitle?>(null) }

    suspend fun refresh() {
        loading = true
        status = "Catalogue load ho raha hai..."
        var successes = 0
        try { movies = loadMovies(); if (movies.isNotEmpty()) successes++ } catch (_: Exception) {}
        try { series = loadSeries(); successes++ } catch (_: Exception) {}
        try { anime = loadAnime(); successes++ } catch (_: Exception) {}
        status = when {
            successes == 0 -> "Internet connection check karein, phir Refresh dabayein."
            BuildConfig.TMDB_API_KEY.isBlank() -> "Anime aur Web Series loaded. Movies ke liye TMDB_API_KEY GitHub Secret add karein."
            else -> "Live catalogue updated."
        }
        loading = false
    }

    LaunchedEffect(Unit) { refresh() }
    val q = search.trim()
    val movieList = movies.filter { it.name.contains(q, true) }
    val seriesList = series.filter { it.name.contains(q, true) }
    val animeList = anime.filter { it.name.contains(q, true) }

    MaterialTheme(colorScheme = darkColorScheme(primary = violet, background = page, surface = tile)) {
        Surface(Modifier.fillMaxSize(), color = page) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text("TD X OTT", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text("Movies  •  Web Series  •  Anime", color = Color.LightGray)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text("Search movies, series, anime...") }, singleLine = true)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("All", "Movies", "Web Series", "Anime").forEach { name ->
                        FilterChip(selected = tab == name, onClick = { tab = name }, label = { Text(name) })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(status, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(top = 10.dp))
                    TextButton(onClick = { if (!loading) { kotlinx.coroutines.GlobalScope /* no-op */; } }) { }
                    TextButton(onClick = { /* refreshed by app relaunch; initial load is automatic */ }) { Text(" ") }
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (selected != null) {
                    Spacer(Modifier.height(12.dp))
                    AsyncImage(model = selected!!.image, contentDescription = selected!!.name, modifier = Modifier.fillMaxWidth().height(270.dp))
                    Text(selected!!.name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(selected!!.subtitle, color = Color.LightGray)
                    Text(selected!!.overview.ifBlank { "Description available nahi hai." }, color = Color.LightGray)
                    Text("Catalogue details only. Video playback requires an authorised streaming provider.", color = Color.Gray, fontSize = 12.sp)
                    Button(onClick = { selected = null }) { Text("Back") }
                } else {
                    if (tab == "All" || tab == "Movies") MediaSection("Popular Movies", movieList) { selected = it }
                    if (tab == "All" || tab == "Web Series") MediaSection("Web Series", seriesList) { selected = it }
                    if (tab == "All" || tab == "Anime") MediaSection("Popular Anime", animeList) { selected = it }
                    if (tab == "Movies" && BuildConfig.TMDB_API_KEY.isBlank()) {
                        Text("Movies unlock karne ke liye GitHub repository secret TMDB_API_KEY set karein.", color = Color(0xFFFFD180))
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text("Sources: TMDB • TVmaze • Jikan", color = Color.Gray, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun MediaSection(title: String, titles: List<MediaTitle>, onSelect: (MediaTitle) -> Unit) {
    Spacer(Modifier.height(18.dp))
    Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
    if (titles.isEmpty()) Text("Abhi koi title nahi mila.", color = Color.Gray, fontSize = 12.sp)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
        items(titles) { item ->
            Column(Modifier.width(140.dp).background(tile).clickable { onSelect(item) }.padding(8.dp)) {
                AsyncImage(model = item.image, contentDescription = item.name,
                    modifier = Modifier.fillMaxWidth().height(175.dp))
                Spacer(Modifier.height(7.dp))
                Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2)
                Text(item.subtitle, color = Color.LightGray, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}
