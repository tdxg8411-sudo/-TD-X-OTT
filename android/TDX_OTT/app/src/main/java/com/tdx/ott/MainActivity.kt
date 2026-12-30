package com.tdx.ott

import android.os.Bundle
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.DisposableEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private val page = Color(0xFF080A10)
private val tile = Color(0xFF171B27)
private val accent = Color(0xFFFF3158)
private data class MediaTitle(val name: String, val subtitle: String, val image: String, val category: String, val overview: String = "", val streamUrl: String = "", val license: String = "")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { OttHome() } }
}

private suspend fun getJson(url: String): String = withContext(Dispatchers.IO) {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15000; c.readTimeout = 15000
    c.setRequestProperty("User-Agent", "TDXOTT/2.0")
    try {
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) error("HTTP $code")
        body
    } finally { c.disconnect() }
}

private suspend fun loadAnime(): List<MediaTitle> = withContext(Dispatchers.IO) {
    // AniList GraphQL replaces the retired Jikan public API.
    val c = (URL("https://graphql.anilist.co").openConnection() as HttpURLConnection)
    c.requestMethod = "POST"
    c.connectTimeout = 20000
    c.readTimeout = 20000
    c.doOutput = true
    c.setRequestProperty("Content-Type", "application/json")
    c.setRequestProperty("Accept", "application/json")
    c.setRequestProperty("User-Agent", "TDXOTT/2.1")
    val query = "query { Page(page: 1, perPage: 24) { media(type: ANIME, sort: TRENDING_DESC, isAdult: false) { title { romaji english } coverImage { extraLarge large } format seasonYear description } } }"
    try {
        val payload = JSONObject().put("query", query).toString()
        c.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) error("AniList HTTP $code")
        val media = JSONObject(body).getJSONObject("data").getJSONObject("Page").getJSONArray("media")
        (0 until media.length()).mapNotNull { i ->
            val o = media.optJSONObject(i) ?: return@mapNotNull null
            val title = o.optJSONObject("title")
            val name = title?.optString("english")?.takeIf { !it.isNullOrBlank() && it != "null" }
                ?: title?.optString("romaji").orEmpty()
            val cover = o.optJSONObject("coverImage")
            val image = cover?.optString("extraLarge")?.takeIf { !it.isNullOrBlank() && it != "null" }
                ?: cover?.optString("large").orEmpty()
            MediaTitle(name, "Anime • " + o.optString("format") + " • " + o.optString("seasonYear"), image, "Anime",
                o.optString("description").replace(Regex("<[^>]*>"), ""))
        }.filter { it.name.isNotBlank() }
    } finally { c.disconnect() }
}
private suspend fun loadSeries(): List<MediaTitle> {
    val data = JSONArray(getJson("https://api.tvmaze.com/shows?page=0"))
    return (0 until minOf(data.length(), 40)).mapNotNull { i ->
        val o = data.optJSONObject(i) ?: return@mapNotNull null
        MediaTitle(o.optString("name"), "TV • " + o.optString("language"),
            o.optJSONObject("image")?.optString("medium").orEmpty(), "TV", o.optString("summary").replace(Regex("<[^>]*>"), ""))
    }
}
private suspend fun loadMovies(): List<MediaTitle> {
    val key = BuildConfig.TMDB_API_KEY
    if (key.isBlank()) return emptyList()
    val data = JSONObject(getJson("https://api.themoviedb.org/3/movie/popular?api_key=" +
        URLEncoder.encode(key, "UTF-8") + "&language=en-US&page=1")).getJSONArray("results")
    return (0 until data.length()).mapNotNull { i ->
        val o = data.optJSONObject(i) ?: return@mapNotNull null
        val p = o.optString("poster_path")
        MediaTitle(o.optString("title"), "Movie • " + o.optString("release_date"),
            if (p.isBlank() || p == "null") "" else "https://image.tmdb.org/t/p/w500$p", "Movie", o.optString("overview"))
    }
}

private suspend fun loadLegalClassics(): List<MediaTitle> = withContext(Dispatchers.IO) {
    // Search only Internet Archive items that declare a public-domain licence.
    val query = URLEncoder.encode("collection:prelinger AND mediatype:movies", "UTF-8")
    val searchUrl = "https://archive.org/advancedsearch.php?q=$query&fl[]=identifier&fl[]=title&fl[]=year&fl[]=licenseurl&rows=24&page=1&output=json&sort[]=downloads+desc"
    val docs = JSONObject(getJson(searchUrl)).getJSONObject("response").getJSONArray("docs")
    val results = mutableListOf<MediaTitle>()
    for (i in 0 until minOf(docs.length(), 24)) {
        val doc = docs.optJSONObject(i) ?: continue
        val id = doc.optString("identifier")
        if (id.isBlank()) continue
        try {
            val meta = JSONObject(getJson("https://archive.org/metadata/" + URLEncoder.encode(id, "UTF-8")))
            val metadata = meta.optJSONObject("metadata") ?: continue
            val license = metadata.optString("licenseurl", doc.optString("licenseurl"))
            if (!license.contains("publicdomain", true)) continue
            val files = meta.optJSONArray("files") ?: continue
            var mp4 = ""
            for (j in 0 until files.length()) {
                val file = files.optJSONObject(j) ?: continue
                val name = file.optString("name")
                if (name.endsWith(".mp4", true) && !name.contains("thumb", true) && !name.contains("_small", true)) {
                    mp4 = name
                    break
                }
            }
            if (mp4.isBlank()) continue
            val encodedName = mp4.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            val stream = "https://archive.org/download/$id/$encodedName"
            results.add(MediaTitle(
                metadata.optString("title", doc.optString("title", id)),
                "Public-domain classic • " + metadata.optString("year", doc.optString("year", "")),
                "https://archive.org/services/img/$id",
                "Free Legal Movie",
                metadata.optString("description").take(500),
                stream,
                license
            ))
        } catch (_: Exception) { /* Skip items with missing metadata or no MP4 */ }
    }
    results
}

@Composable
private fun ArchiveVideoPlayer(url: String) {
    val context = LocalContext.current
    var playbackError by remember(url) { mutableStateOf<String?>(null) }
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playbackError = error.message ?: "Video source could not be played."
                }
            })
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
        update = { it.player = player },
        modifier = Modifier.fillMaxWidth().height(230.dp)
    )
    playbackError?.let { message ->
        Text("Playback error: $message", color = Color(0xFFFF9A9A), fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp))
    }
}

private fun enqueueLegalDownload(context: Context, title: String, url: String): Boolean {
    if (!url.startsWith("https://archive.org/", ignoreCase = true)) return false
    return try {
        val safeName = title.replace(Regex("[^A-Za-z0-9._-]"), "_").take(70).ifBlank { "TDXOTT_video" }
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(title)
            .setDescription("TD X OTT legal video download")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "$safeName.mp4")
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
        true
    } catch (_: Exception) { false }
}


private data class OTTApp(val name: String, val group: String, val url: String, val note: String)

private val ottApps = listOf(
    OTTApp("Netflix", "OTT", "https://www.netflix.com/in/", "Movies, originals & series"),
    OTTApp("Prime Video", "OTT", "https://www.primevideo.com/", "Movies & series"),
    OTTApp("JioHotstar", "OTT", "https://www.jiohotstar.com/", "Movies, series & sports"),
    OTTApp("Sony LIV", "OTT", "https://www.sonyliv.com/", "Shows, movies & sports"),
    OTTApp("ZEE5", "OTT", "https://www.zee5.com/", "Indian movies & shows"),
    OTTApp("Apple TV+", "OTT", "https://tv.apple.com/", "Apple Originals"),
    OTTApp("Lionsgate Play", "OTT", "https://lionsgateplay.com/", "Movies & originals"),
    OTTApp("aha", "OTT", "https://www.aha.video/", "Telugu & Tamil entertainment"),
    OTTApp("Sun NXT", "OTT", "https://www.sunnxt.com/", "South Indian entertainment"),
    OTTApp("Eros Now", "OTT", "https://erosnow.com/", "Indian movies"),
    OTTApp("MX Player", "OTT", "https://www.mxplayer.in/", "Movies & web shows"),
    OTTApp("YouTube", "OTT", "https://www.youtube.com/", "Official movies & channels"),
    OTTApp("Plex", "OTT", "https://watch.plex.tv/", "Free, ad-supported streaming"),
    OTTApp("Crunchyroll", "Anime", "https://www.crunchyroll.com/", "Anime streaming"),
    OTTApp("Muse Asia", "Anime", "https://www.youtube.com/@MuseAsia", "Official anime channel"),
    OTTApp("Ani-One Asia", "Anime", "https://www.youtube.com/@AniOneAsia", "Official anime channel"),
    OTTApp("Bilibili", "Anime", "https://www.bilibili.tv/", "Anime & Asian entertainment"),
    OTTApp("Anime-Planet", "Anime", "https://www.anime-planet.com/", "Anime discovery & watch links"),
    OTTApp("JustWatch India", "Discovery", "https://www.justwatch.com/in", "Find where a title streams legally"),
    OTTApp("Internet Archive", "Free Legal", "https://archive.org/details/feature_films", "Public-domain & openly licensed films")
)

@Composable
private fun AppsDirectory() {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    val context = LocalContext.current
    val filters = listOf("All", "OTT", "Anime", "Discovery", "Free Legal")
    val shown = ottApps.filter {
        (filter == "All" || it.group == filter) &&
        (query.isBlank() || it.name.contains(query, true) || it.note.contains(query, true))
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("ALL OTT APPS", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Text("Official apps & websites • Tap any card to open", color = Color(0xFF9CA8BD), fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
            placeholder = { Text("Search OTT, movies, anime apps") }, singleLine = true,
            shape = RoundedCornerShape(14.dp))
        LazyRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filters) { item ->
                Surface(shape = RoundedCornerShape(18.dp), color = if (filter == item) accent else tile,
                    modifier = Modifier.clickable { filter = item }) {
                    Text(item, color = Color.White, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                }
            }
        }
        Text("${shown.size} platforms", color = Color.Gray, fontSize = 11.sp,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
        shown.forEach { app ->
            Surface(color = tile, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp)
                    .clickable {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(app.url))) }
                        catch (_: Exception) { Toast.makeText(context, "Link open nahi ho saka.", Toast.LENGTH_SHORT).show() }
                    }) {
                Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color(0xFF252B3A), shape = RoundedCornerShape(11.dp)) {
                        Text(when (app.group) { "Anime" -> "✦"; "Free Legal" -> "▶"; "Discovery" -> "⌕"; else -> "▣" },
                            color = accent, fontSize = 22.sp, modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(app.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(app.note, color = Color(0xFF9CA8BD), fontSize = 11.sp,
                            modifier = Modifier.padding(top = 3.dp))
                        Text(app.group.uppercase(), color = Color(0xFFFF7890), fontSize = 9.sp,
                            fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                    }
                    Text("OPEN ↗", color = Color(0xFFFF7890), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text("TD X OTT links open each provider's official service. Subscriptions, availability and playback are controlled by the provider.",
            color = Color.Gray, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
    }
}

@Composable
private fun OttHome() {
    var movies by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    var series by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    var anime by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    var legalClassics by remember { mutableStateOf<List<MediaTitle>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("Home") }
    var selected by remember { mutableStateOf<MediaTitle?>(null) }
    var selectedLanguage by remember { mutableStateOf("Hindi") }
    var bottom by remember { mutableStateOf("Home") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var playerRequested by remember(selected?.name) { mutableStateOf(false) }
    BackHandler(enabled = selected != null) { selected = null }
    suspend fun refresh() {
        loading = true
        try { movies = loadMovies() } catch (_: Exception) {}
        try { series = loadSeries() } catch (_: Exception) {}
        try { anime = loadAnime() } catch (_: Exception) {}
        try { legalClassics = loadLegalClassics() } catch (_: Exception) { legalClassics = emptyList() }
        loading = false
    }
    LaunchedEffect(Unit) { refresh() }
    val q = search.trim()
    val ml = movies.filter { it.name.contains(q, true) }
    val sl = series.filter { it.name.contains(q, true) }
    val al = anime.filter { it.name.contains(q, true) }
    val playableMovies = (ml + legalClassics).filter { it.streamUrl.isNotBlank() }
    val playableSeries = sl.filter { it.streamUrl.isNotBlank() }
    val playableAnime = al.filter { it.streamUrl.isNotBlank() }
    val hero = when (tab) { "Anime" -> playableAnime.firstOrNull(); "TV" -> playableSeries.firstOrNull(); else -> playableMovies.firstOrNull() }

    MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = page, surface = tile)) {
        Surface(Modifier.fillMaxSize(), color = page) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                            androidx.compose.foundation.Image(
                                painter = painterResource(id = R.drawable.ic_launcher),
                                contentDescription = "TD X OTT logo",
                                modifier = Modifier.size(48.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text("TDX OTT", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Text("WHAT TO WATCH", color = Color(0xFF9CA8BD), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                            }
                        }
                        TextButton(onClick = { if (!loading) scope.launch { refresh() } }) {
                            Text("⟳", color = Color.White, fontSize = 21.sp)
                        }
                    }
                    if (selected == null && tab == "Home") {
                        Text("What to watch", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(start = 16.dp, top = 2.dp, bottom = 10.dp))
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            items(ottApps.take(12)) { app ->
                                Surface(Modifier.width(112.dp).height(72.dp).clickable {
                                    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(app.url))) }
                                    catch (_: Exception) { Toast.makeText(context, "Link open nahi ho saka.", Toast.LENGTH_SHORT).show() }
                                }, color = tile, shape = RoundedCornerShape(12.dp)) {
                                    Column(Modifier.fillMaxSize().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center) {
                                        Text(when (app.group) { "Anime" -> "✦"; else -> app.name.take(1) },
                                            color = accent, fontSize = 19.sp, fontWeight = FontWeight.Black)
                                        Text(app.name, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { tab = "Apps"; bottom = "More" },
                                colors = ButtonDefaults.buttonColors(containerColor = accent), modifier = Modifier.weight(1f)) {
                                Text("Join All", fontWeight = FontWeight.Bold)
                            }
                            Text("TOP 10 Today  ›", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.weight(1f).clickable { tab = "Trending" })
                        }
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Movies", "Shows", "Anime", "Asian/Regional")) { label ->
                                Surface(color = if (tab == label) accent else tile, shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.clickable { tab = when (label) { "Movies" -> "Movie"; "Shows" -> "TV"; else -> label } }) {
                                    Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp))
                                }
                            }
                        }
                    }
                    if (selected == null && tab != "Home") {
                        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            placeholder = { Text("Search movies, series & anime") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                        Spacer(Modifier.height(12.dp))
                    }
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp), color = accent)
                    if (tab == "Apps" && selected == null) {
                        AppsDirectory()
                    } else if (selected != null) {
                        val item = selected!!
                        var saved by remember(item.name) { mutableStateOf(false) }
                        Column(Modifier.fillMaxWidth()) {
                            Box(Modifier.fillMaxWidth().height(300.dp)) {
                                AsyncImage(item.image, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), page))))
                                TextButton(onClick = { selected = null }, modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
                                    Text("‹  BACK", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Surface(Modifier.align(Alignment.BottomStart).padding(16.dp), color = accent, shape = RoundedCornerShape(6.dp)) {
                                    Text(item.category.uppercase(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                }
                            }
                            Column(Modifier.padding(horizontal = 16.dp)) {
                                Text(item.name, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                                Text(item.subtitle, color = Color(0xFFFF7890), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                                Text("TD X OTT  •  HD CATALOGUE", color = Color.Gray, fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 8.dp))
                                Row(Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Button(onClick = {
                                        if (item.streamUrl.isNotBlank()) {
                                            playerRequested = true
                                        } else if (item.category in listOf("Anime", "Movie", "TV")) {
                                            val query = URLEncoder.encode(item.name, "UTF-8")
                                            val watchUrl = "https://www.justwatch.com/in/search?q=$query"
                                            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl))) }
                                            catch (_: Exception) { Toast.makeText(context, "Watch source open nahi ho saka.", Toast.LENGTH_SHORT).show() }
                                        }
                                    },
                                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = accent),
                                        enabled = item.category in listOf("Anime", "Movie", "TV") || item.streamUrl.isNotBlank()) {
                                        Text(if (item.category in listOf("Anime", "Movie", "TV")) "▶ WATCH" else if (playerRequested) "▶ PLAYING" else "▶ PLAY")
                                    }
                                    OutlinedButton(onClick = {
                                        val ok = enqueueLegalDownload(context = context, title = item.name, url = item.streamUrl)
                                        Toast.makeText(context,
                                            if (ok) "Download started. Check Downloads notification/folder." else "Is title ka authorized downloadable video source available nahi hai.",
                                            Toast.LENGTH_LONG).show()
                                    }, modifier = Modifier.weight(1f), enabled = item.streamUrl.isNotBlank()) {
                                        Text("⇩ DOWNLOAD")
                                    }
                                    OutlinedButton(onClick = { saved = !saved }, modifier = Modifier.weight(1f)) {
                                        Text(if (saved) "✓ LIST" else "+ LIST")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val query = URLEncoder.encode(item.name, "UTF-8")
                                        val watchUrl = "https://www.justwatch.com/in/search?q=$query"
                                        try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl)))
                                        } catch (_: Exception) {
                                            Toast.makeText(context, "Browser open nahi ho saka.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                ) {
                                    Text("WHERE TO WATCH LEGALLY  ↗")
                                }
                                if (item.streamUrl.isNotBlank() && playerRequested) {
                                    Spacer(Modifier.height(14.dp))
                                    ArchiveVideoPlayer(item.streamUrl)
                                    Text("Source: Internet Archive • uploader-declared public-domain licence",
                                        color = Color.LightGray, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
                                    Text(item.license, color = Color.Gray, fontSize = 9.sp)
                                } else if (item.streamUrl.isBlank()) {
                                    Text("Is title ke liye authorized full-video stream abhi available nahi hai. Play sirf verified/legal stream milne par chalega.",
                                        color = Color(0xFFFFC078), fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
                                }
                                Text("INFO", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Type: ${item.category}", "Language: ${selectedLanguage}").forEach { tag ->
                                        Surface(color = tile, shape = RoundedCornerShape(8.dp)) {
                                            Text(tag, color = Color.LightGray, fontSize = 11.sp,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                                        }
                                    }
                                }
                                Text("STORY", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
                                Text(item.overview.ifBlank { "Is title ki description abhi available nahi hai." },
                                    color = Color(0xFFBEC5D2), fontSize = 13.sp, lineHeight = 19.sp)
                                Text("AUDIO / SUBTITLE LANGUAGE", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 20.dp, bottom = 9.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(listOf("Hindi", "English", "Tamil", "Telugu", "Japanese", "Malayalam", "Kannada", "Bengali")) { lang ->
                                        Surface(shape = RoundedCornerShape(18.dp),
                                            color = if (selectedLanguage == lang) accent else tile,
                                            modifier = Modifier.clickable { selectedLanguage = lang }) {
                                            Text(lang, color = Color.White, fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                                        }
                                    }
                                }
                                Text("Language selection preference hai. Actual audio/subtitles source par depend karte hain.",
                                    color = Color.Gray, fontSize = 10.sp, modifier = Modifier.padding(top = 7.dp))
                                Text("RESOURCES", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                                Surface(color = tile, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(if (item.streamUrl.isNotBlank()) "Available source: Internet Archive" else "No authorized video resource available",
                                        color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(13.dp))
                                }
                                MediaSection("FOR YOU", (if (item.category == "Anime") al else if (item.category == "TV") sl else ml).filter { it.name != item.name }.take(12)) {
                                    selected = it
                                    playerRequested = false
                                }
                                Text("COMMENTS", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                                Text("Comments abhi available nahi hain.", color = Color.Gray, fontSize = 12.sp,
                                    modifier = Modifier.padding(bottom = 28.dp))
                            }
                        }
                    } else if (tab == "Downloads") {
                        Column(Modifier.padding(top = 18.dp)) {
                            Text("DOWNLOADABLE LEGAL VIDEOS", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp))
                            Text("Sirf un titles ka download chalega jinke paas authorized video file source hai.",
                                color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                            MediaSection("Available downloads", legalClassics) { selected = it }
                            if (legalClassics.isEmpty()) Text("Abhi koi legal downloadable video load nahi hua. Internet check karke refresh karein.",
                                color = Color.Gray, modifier = Modifier.padding(16.dp))
                        }
                    } else if (tab == "Football" || tab == "Cricket") {
                        Column(Modifier.padding(24.dp)) {
                            Text(tab, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text("Yeh section authorized data provider connect hone par available hoga.", color = Color.LightGray)
                        }
                    } else {
                        if (hero != null && search.isBlank()) {
                            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(278.dp).clip(RoundedCornerShape(22.dp))) {
                                AsyncImage(hero.image, hero.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF5000000)))))
                                Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                                    Text("✦  FEATURED • " + hero.category.uppercase(), color = Color(0xFFFF5574), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                                    Text(hero.name, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(hero.subtitle, color = Color.LightGray, fontSize = 12.sp)
                                    Button(onClick = { selected = hero }, colors = ButtonDefaults.buttonColors(containerColor = accent)) { Text("View Details") }
                                }
                            }
                        }
                        if (tab == "Home" || tab == "Trending" || tab == "Movie") {
                            MediaSection("TOP 10 Today", (playableMovies + playableSeries + playableAnime).distinctBy { it.name }.take(10)) { selected = it }
                            MediaSection("Movies • PLAYABLE", playableMovies) { selected = it }
                        }
                        if (tab == "Home" || tab == "Trending" || tab == "Movie") {
                            MediaSection("Free Legal Classics • Play", legalClassics) { selected = it }
                        }
                        if (tab == "Home" || tab == "Trending" || tab == "Anime") {
                            MediaSection("Anime • PLAYABLE", playableAnime) { selected = it }
                        }
                        if (tab == "Home" || tab == "Trending" || tab == "TV") {
                            MediaSection("Web Series • PLAYABLE", playableSeries) { selected = it }
                        }
                        Text("Catalogue: TMDB • TVmaze • AniList • Internet Archive", color = Color.Gray, fontSize = 10.sp, modifier = Modifier.padding(18.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().background(Color(0xFF11141D)).navigationBarsPadding().padding(vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("Home", "Search", "Live TV", "History", "More").forEach { item ->
                        Column(Modifier.clickable {
                            bottom = item
                            selected = null
                            tab = when (item) {
                                "Search" -> "Search"
                                "Live TV" -> "Live TV"
                                "History" -> "History"
                                "More" -> "Apps"
                                else -> "Home"
                            }
                        }.padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(when (item) { "Home" -> "⌂"; "Search" -> "⌕"; "Live TV" -> "▣"; "History" -> "◷"; else -> "☰" },
                                color = if (bottom == item) accent else Color.Gray, fontSize = 19.sp)
                            Text(item, color = if (bottom == item) Color.White else Color.Gray, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaSection(title: String, titles: List<MediaTitle>, onSelect: (MediaTitle) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.padding(top = 22.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Box(Modifier.padding(top = 5.dp).width(34.dp).height(3.dp).clip(RoundedCornerShape(4.dp)).background(accent))
            }
            Text("SEE ALL  ›", color = Color(0xFFFF6B86), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        if (titles.isEmpty()) {
            Text("Titles abhi load nahi hue. Internet check karke refresh karein.", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
        } else {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                items(titles) { item ->
                    Column(Modifier.width(132.dp).clickable { onSelect(item) }) {
                        Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(13.dp))) {
                            AsyncImage(item.image, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(66.dp)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE8000000)))))
                            Surface(Modifier.align(Alignment.TopStart).padding(7.dp), color = accent, shape = RoundedCornerShape(5.dp)) {
                                Text(item.category.uppercase(), color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                            }
                            Text("DETAILS  ›", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.BottomStart).padding(9.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(item.subtitle, color = Color(0xFF9CA8BD), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(5.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (item.streamUrl.isNotBlank()) {
                                        onSelect(item)
                                    } else {
                                        val query = URLEncoder.encode(item.name, "UTF-8")
                                        val watchUrl = "https://www.justwatch.com/in/search?q=$query"
                                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(watchUrl))) }
                                        catch (_: Exception) { Toast.makeText(context, "Watch source open nahi ho saka.", Toast.LENGTH_SHORT).show() }
                                    }
                                },
                                modifier = Modifier.weight(1f).height(34.dp),
                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                            ) {
                                Text("▶ WATCH", fontSize = 9.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val ok = enqueueLegalDownload(context, item.name, item.streamUrl)
                                    Toast.makeText(context,
                                        if (ok) "Download started. Check Downloads notification/folder."
                                        else "Is title ka authorized downloadable video source available nahi hai.",
                                        Toast.LENGTH_LONG).show()
                                },
                                enabled = item.streamUrl.isNotBlank(),
                                modifier = Modifier.weight(1f).height(34.dp),
                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                            ) {
                                Text("⇩ DOWNLOAD", fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
