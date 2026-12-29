package com.tdx.ott

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import coil.load
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val bg = Color.rgb(10, 12, 20)
    private val panel = Color.rgb(25, 29, 43)
    private val accent = Color.rgb(239, 45, 76)
    private val muted = Color.rgb(165, 171, 190)
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("tdxott", MODE_PRIVATE) }
    private var apiKey = ""
    private var activeCategory = "Home"
    private var searchBox: EditText? = null
    private val catalog = mutableListOf<TitleItem>()
    private val favorites = mutableSetOf<String>()

    data class TitleItem(
        val id: Int,
        val name: String,
        val overview: String,
        val poster: String,
        val year: String,
        val kind: String,
        val rating: String
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        apiKey = prefs.getString("tmdb_key", "") ?: ""
        favorites.addAll(prefs.getStringSet("favorites", emptySet()) ?: emptySet())
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showHome()
    }

    private fun label(value: String, size: Float = 15f, color: Int = Color.WHITE, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(12, 8, 12, 8)
        }

    private fun action(value: String, onTap: () -> Unit): TextView =
        label(value, 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(panel)
            setOnClickListener { onTap() }
        }

    private fun base(title: String) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 6, 8, 6)
        }
        header.addView(label("▶ TD X", 25f, Color.WHITE, true))
        header.addView(label("OTT", 25f, accent, true))
        val spacer = Space(this)
        header.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        header.addView(action("⚙") { askApiKey() })
        root.addView(header)
        root.addView(label(title, 18f, muted, true))
        setContentView(root)
        currentRoot = root
    }

    private lateinit var currentRoot: LinearLayout

    private fun showHome() {
        activeCategory = "Home"
        base("Movies  •  Anime  •  Web Series")
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 4, 10, 18)
        }
        val scroll = ScrollView(this)
        scroll.addView(page)
        currentRoot.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val search = EditText(this).apply {
            hint = "Search movies, anime or series..."
            setHintTextColor(muted)
            setTextColor(Color.WHITE)
            textSize = 15f
            isSingleLine = true
            setPadding(16, 12, 16, 12)
            setBackgroundColor(panel)
        }
        searchBox = search
        page.addView(search)
        search.setOnEditorActionListener { v, _, _ ->
            val q = v.text.toString().trim()
            if (q.isNotEmpty()) searchTitles(q)
            true
        }
        search.addTextChangedListener(SimpleWatcher { q ->
            if (q.length >= 2) searchTitles(q)
        })

        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Home", "Movies", "Anime", "Series").forEach { tab ->
            nav.addView(action(tab) {
                when (tab) {
                    "Home" -> showHome()
                    "Movies" -> showCategory("movie")
                    "Anime" -> showCategory("anime")
                    else -> showCategory("tv")
                }
            }, LinearLayout.LayoutParams(0, 48, 1f).apply { setMargins(2, 8, 2, 8) })
        }
        page.addView(nav)

        val hero = TextView(this).apply {
            text = "TD X OTT  •  ENTERTAINMENT\\nDiscover your next favourite\\nMovies  |  Anime  |  Series"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setPadding(20, 25, 20, 25)
            setBackgroundColor(panel)
        }
        page.addView(hero, LinearLayout.LayoutParams(-1, 175).apply { setMargins(0, 8, 0, 12) })

        if (apiKey.isBlank()) {
            val setup = action("Add free TMDB API key to load movies & series") { askApiKey() }
            page.addView(setup)
        }
        addSection(page, "🔥 Trending Movies", "movie")
        addSection(page, "🍥 Popular Anime", "anime")
        addSection(page, "📺 Trending Series", "tv")
        addFavoritesSection(page)
        addBottomNav()
    }

    private fun favoriteKey(item: TitleItem) = item.kind + ":" + item.id

    private fun addFavoritesSection(page: LinearLayout) {
        page.addView(label("♥ My Favorites", 19f, Color.WHITE, true))
        val saved = catalog.filter { favorites.contains(favoriteKey(it)) }
        if (saved.isEmpty()) page.addView(label("Your saved titles will appear here. Open a title and tap Save to Favorites.", 13f, muted))
        else {
            val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val horizontal = HorizontalScrollView(this)
            horizontal.addView(strip)
            page.addView(horizontal)
            saved.forEach { strip.addView(posterCard(it, 132, 210)) }
        }
    }

    private fun addBottomNav() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(panel)
        }
        listOf("⌂ Home", "🎬 Movies", "🍥 Anime", "📺 Series").forEachIndexed { index, title ->
            bar.addView(action(title) {
                when (index) {
                    0 -> showHome()
                    1 -> showCategory("movie")
                    2 -> showCategory("anime")
                    else -> showCategory("tv")
                }
            }, LinearLayout.LayoutParams(0, 52, 1f))
        }
        currentRoot.addView(bar)
    }

    private fun addSection(page: LinearLayout, heading: String, kind: String) {
        page.addView(label(heading, 19f, Color.WHITE, true))
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val horizontal = HorizontalScrollView(this)
        horizontal.addView(strip)
        page.addView(horizontal)
        loadItems(kind, null) { items ->
            strip.removeAllViews()
            if (items.isEmpty()) {
                strip.addView(label(if (kind == "anime") "Anime catalog unavailable. Check internet." else "Add TMDB API key in ⚙ to load this catalog.", 13f, muted))
            } else {
                items.take(12).forEach { item -> strip.addView(posterCard(item, 132, 210)) }
            }
        }
    }

    private fun posterCard(item: TitleItem, width: Int = 150, height: Int = 235): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(panel)
            setPadding(4, 4, 4, 6)
            setOnClickListener { showDetails(item) }
        }
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            load(item.poster) {
                crossfade(true)
                placeholder(android.R.drawable.ic_menu_gallery)
                error(android.R.drawable.ic_menu_report_image)
            }
        }
        card.addView(image, LinearLayout.LayoutParams(-1, height - 54))
        card.addView(label(item.name, 13f, Color.WHITE, true))
        card.addView(label(item.year + "  ★ " + item.rating, 11f, muted))
        return card.apply {
            layoutParams = LinearLayout.LayoutParams(width, height).apply { setMargins(5, 5, 5, 10) }
        }
    }

    private fun showCategory(kind: String) {
        activeCategory = kind
        base(when (kind) { "movie" -> "🎬 Movies"; "anime" -> "🍥 Anime"; else -> "📺 Web Series" })
        currentRoot.addView(action("← Home") { showHome() })
        val scroll = ScrollView(this)
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(8, 8, 8, 16) }
        scroll.addView(grid)
        currentRoot.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        grid.addView(label("Loading ${kind.uppercase()}... Please wait.", 15f, muted))
        loadItems(kind, null) { items ->
            showGrid(grid, items)
            if (items.isEmpty()) {
                grid.addView(action("↻ Retry loading") {
                    grid.removeAllViews()
                    grid.addView(label("Loading ${kind.uppercase()}... Please wait.", 15f, muted))
                    loadItems(kind, null) { retryItems -> showGrid(grid, retryItems) }
                }.apply { setPadding(12, 14, 12, 14) })
                grid.addView(label("If this continues, check mobile data/Wi-Fi and try again in a minute. The free Anime catalog uses Jikan.", 13f, muted))
            }
        }
    }

    private fun showGrid(container: LinearLayout, items: List<TitleItem>) {
        container.removeAllViews()
        if (items.isEmpty()) {
            container.addView(label("No titles found. Check your internet connection or API key.", 15f, muted))
            return
        }
        items.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { item ->
                row.addView(posterCard(item, 0, 245), LinearLayout.LayoutParams(0, 245, 1f))
            }
            container.addView(row)
        }
    }

    private fun searchTitles(query: String) {
        base("Search results: " + query)
        currentRoot.addView(action("← Home") { showHome() })
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(8, 8, 8, 12) }
        scroll.addView(list)
        currentRoot.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val results = mutableListOf<TitleItem>()
        var pending = 0
        fun collect(kind: String) {
            pending++
            loadItems(kind, query) { found ->
                results.addAll(found)
                pending--
                if (pending == 0) showGrid(list, results.distinctBy { it.kind + it.id })
            }
        }
        collect("anime")
        if (apiKey.isNotBlank()) {
            collect("movie")
            collect("tv")
        } else {
            showGrid(list, results)
        }
    }

    private fun loadItems(kind: String, query: String?, done: (List<TitleItem>) -> Unit) {
        worker.execute {
            var failure: String? = null
            val result = try {
                when (kind) {
                    "anime" -> fetchJikan(query)
                    else -> if (apiKey.isBlank()) emptyList() else fetchTmdb(kind, query)
                }
            } catch (e: Exception) {
                failure = e.message?.take(180) ?: e.javaClass.simpleName
                emptyList()
            }
            runOnUiThread {
                catalog.addAll(result)
                if (failure != null) {
                    val hint = when {
                        failure!!.contains("429") -> "Catalog server busy. 30 seconds baad Retry karein."
                        failure!!.contains("401") || failure!!.contains("Invalid API key", true) ->
                            "TMDB API key galat hai. Settings mein apni v3 key dobara save karein."
                        failure!!.contains("Unable to resolve host", true) || failure!!.contains("timeout", true) ->
                            "Internet connection check karein."
                        else -> "Catalog load nahi hua: " + failure
                    }
                    Toast.makeText(this, hint, Toast.LENGTH_LONG).show()
                }
                done(result)
            }
        }
    }

    private fun fetchJikan(query: String?): List<TitleItem> {
        val endpoint = if (query.isNullOrBlank()) "https://api.jikan.moe/v4/top/anime?limit=18&sfw=true" else
            "https://api.jikan.moe/v4/anime?q=" + enc(query) + "&limit=20&sfw=true"
        val json = getJson(endpoint).getJSONArray("data")
        val items = mutableListOf<TitleItem>()
        for (i in 0 until json.length()) {
            val o = json.getJSONObject(i)
            val images = o.optJSONObject("images")?.optJSONObject("jpg")
            val poster = images?.optString("large_image_url").orEmpty()
            items.add(TitleItem(o.optInt("mal_id"), o.optString("title", "Anime"), o.optString("synopsis", ""),
                poster, o.optString("year", ""), "anime", o.optDouble("score", 0.0).toString()))
        }
        return items
    }

    private fun fetchTmdb(kind: String, query: String?): List<TitleItem> {
        val endpoint = if (query.isNullOrBlank())
            "https://api.themoviedb.org/3/trending/" + kind + "/week?api_key=" + enc(apiKey)
        else "https://api.themoviedb.org/3/search/" + kind + "?api_key=" + enc(apiKey) + "&query=" + enc(query)
        val json = getJson(endpoint).getJSONArray("results")
        val items = mutableListOf<TitleItem>()
        for (i in 0 until json.length()) {
            val o = json.getJSONObject(i)
            val name = o.optString(if (kind == "movie") "title" else "name", "Untitled")
            val date = o.optString(if (kind == "movie") "release_date" else "first_air_date", "")
            val posterPath = o.optString("poster_path")
            val poster = if (posterPath.isNotBlank() && posterPath != "null") "https://image.tmdb.org/t/p/w500" + posterPath else ""
            items.add(TitleItem(o.optInt("id"), name, o.optString("overview", ""), poster, date.take(4), kind,
                String.format("%.1f", o.optDouble("vote_average", 0.0))))
        }
        return items
    }

    private fun getJson(endpoint: String): JSONObject {
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        connection.connectTimeout = 20000
        connection.readTimeout = 20000
        connection.setRequestProperty("User-Agent", "TDXOTT/1.1 (Android)")
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = try {
                    JSONObject(body).optJSONObject("status")?.optString("message")
                        ?: JSONObject(body).optJSONObject("error")?.optString("message")
                        ?: body.take(160)
                } catch (_: Exception) { body.take(160) }
                throw java.io.IOException("HTTP $code: " + detail)
            }
            JSONObject(body)
        } finally { connection.disconnect() }
    }

    private fun showDetails(item: TitleItem) {
        base("Title details")
        currentRoot.addView(action("← Back") {
            if (activeCategory == "Home") showHome() else showCategory(activeCategory)
        })
        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(14, 8, 14, 20) }
        scroll.addView(page)
        currentRoot.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        if (item.poster.isNotBlank()) {
            val art = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                load(item.poster)
            }
            page.addView(art, LinearLayout.LayoutParams(-1, 360))
        }
        page.addView(label(item.name, 25f, Color.WHITE, true))
        page.addView(label(item.kind.uppercase() + "  •  " + item.year + "  •  ★ " + item.rating, 13f, muted))
        page.addView(label(item.overview.ifBlank { "Explore this title and its official viewing options." }, 15f))
        page.addView(action(if (favorites.contains(favoriteKey(item))) "♥ Saved to Favorites" else "♡ Save to Favorites") {
            val key = favoriteKey(item)
            if (favorites.contains(key)) favorites.remove(key) else favorites.add(key)
            prefs.edit().putStringSet("favorites", favorites.toSet()).apply()
            showDetails(item)
        })
        page.addView(action("▶ Watch official trailer on YouTube") {
            openUrl("https://www.youtube.com/results?search_query=" + enc(item.name + " official trailer"))
        })
        page.addView(action("Find legal streaming options") {
            openUrl("https://www.justwatch.com/in/search?q=" + enc(item.name))
        })
        page.addView(action("▶ Open my authorized video link") {
            val input = EditText(this).apply {
                hint = "Paste your own authorized video URL"
                setTextColor(Color.WHITE)
                setHintTextColor(muted)
            }
            AlertDialog.Builder(this).setTitle("Play authorized video")
                .setMessage("Use a video URL you own or are licensed to stream.")
                .setView(input)
                .setPositiveButton("Open") { _, _ ->
                    val value = input.text.toString().trim()
                    if (value.startsWith("https://") || value.startsWith("http://")) openUrl(value)
                    else Toast.makeText(this, "Please enter a valid http/https URL", Toast.LENGTH_LONG).show()
                }.setNegativeButton("Cancel", null).show()
        })
        page.addView(label("Full episodes and movies require an authorized streaming source. This app does not host copyrighted video.", 12f, muted))
    }

    private fun askApiKey() {
        val input = EditText(this).apply {
            hint = "TMDB API key (v3 auth)"
            setText(apiKey)
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
        }
        AlertDialog.Builder(this)
            .setTitle("Connect movie & series catalog")
            .setMessage("Add your free TMDB API key. Anime catalog works without a key.")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                apiKey = input.text.toString().trim()
                prefs.edit().putString("tmdb_key", apiKey).apply()
                showHome()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openUrl(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }

    private class SimpleWatcher(val changed: (String) -> Unit) : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed(s?.toString().orEmpty()) }
        override fun afterTextChanged(s: android.text.Editable?) {}
    }
}