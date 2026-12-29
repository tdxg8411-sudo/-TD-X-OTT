package com.tdx.ott

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.Editable
import android.text.TextWatcher

class MainActivity : Activity() {

    private val bg = Color.rgb(12, 14, 22)
    private val card = Color.rgb(27, 30, 43)
    private val white = Color.WHITE
    private val accent = Color.rgb(229, 35, 65)

    private data class Film(
        val name: String,
        val category: String,
        val emoji: String,
        val year: String
    )

    private val films = listOf(
        Film("The Adventure", "Movie", "🏔️", "2026"),
        Film("Space Journey", "Movie", "🚀", "2026"),
        Film("The Last Kingdom", "Movie", "⚔️", "2025"),
        Film("Hidden Mystery", "Movie", "🕵️", "2025"),
        Film("Wild Rescue", "Movie", "🐯", "2025"),
        Film("City Lights", "Movie", "🌃", "2024"),
        Film("Anime Legends", "Anime", "🔥", "2026"),
        Film("Ninja World", "Anime", "🥷", "2025"),
        Film("Spirit Quest", "Anime", "👻", "2025"),
        Film("Dark Secrets", "Series", "🖤", "2026"),
        Film("The Detectives", "Series", "🔎", "2025"),
        Film("New Beginnings", "Series", "🌅", "2025")
    )

    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showHome()
    }

    private fun text(
        value: String,
        size: Float = 16f,
        color: Int = white,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(12, 8, 12, 8)
        }
    }

    private fun button(
        value: String,
        action: () -> Unit
    ): TextView {
        return text(value, 15f, white, true).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(card)
            setOnClickListener { action() }
        }
    }

    private fun setup(title: String) {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        root.addView(
            text(title, 25f, accent, true)
        )

        setContentView(root)
    }

    private fun showHome() {
        setup("TD X OTT")

        val scroll = ScrollView(this)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 8, 10, 20)
        }

        root.addView(
            scroll,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )
        scroll.addView(page)

        val search = EditText(this).apply {
            hint = "Search movies or anime..."
            setHintTextColor(Color.LTGRAY)
            setTextColor(white)
            textSize = 16f
            setSingleLine(true)
            setPadding(16, 12, 16, 12)
            setBackgroundColor(card)
        }

        page.addView(search)

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                if (!s.isNullOrBlank()) {
                    showSearch(s.toString())
                }
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        val categories = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        listOf("Home", "Movies", "Anime", "Series").forEach { name ->
            categories.addView(
                button(name) {
                    when (name) {
                        "Home" -> showHome()
                        "Movies" -> showCatalog("Movie")
                        "Anime" -> showCatalog("Anime")
                        "Series" -> showCatalog("Series")
                    }
                },
                LinearLayout.LayoutParams(0, -2, 1f)
            )
        }

        page.addView(categories)

        val hero = TextView(this).apply {
            text = "🔥 TRENDING NOW\n\nTHE ADVENTURE\n\nDiscover your next favourite story."
            textSize = 21f
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(20, 35, 20, 35)
            setBackgroundColor(card)
            setOnClickListener {
                showDetails(films[0])
            }
        }

        page.addView(
            hero,
            LinearLayout.LayoutParams(-1, 210).apply {
                setMargins(0, 15, 0, 15)
            }
        )

        addPosterSection(page, "🔥 Popular Movies", "Movie")
        addPosterSection(page, "🍥 Popular Anime", "Anime")
        addPosterSection(page, "📺 Web Series", "Series")

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        listOf("Home", "Movies", "Anime", "Series").forEach { name ->
            bottom.addView(
                button(name) {
                    when (name) {
                        "Home" -> showHome()
                        "Movies" -> showCatalog("Movie")
                        "Anime" -> showCatalog("Anime")
                        "Series" -> showCatalog("Series")
                    }
                },
                LinearLayout.LayoutParams(0, 55, 1f)
            )
        }

        root.addView(bottom)
    }

    private fun addPosterSection(
        page: LinearLayout,
        heading: String,
        category: String
    ) {
        page.addView(text(heading, 20f, white, true))

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        films.filter { it.category == category }.forEach { film ->
            row.addView(
                poster(film),
                LinearLayout.LayoutParams(125, 175).apply {
                    setMargins(5, 5, 5, 12)
                }
            )
        }

        val scroll = HorizontalScrollView(this)
        scroll.addView(row)
        page.addView(scroll)
    }

    private fun poster(film: Film): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(5, 12, 5, 8)
            setBackgroundColor(card)
            setOnClickListener { showDetails(film) }
        }

        box.addView(text(film.emoji, 43f))
        box.addView(text(film.name, 14f, white, true))
        box.addView(text(film.year, 12f, Color.LTGRAY))

        return box
    }

    private fun showCatalog(category: String) {
        setup("TD X OTT")

        root.addView(button("← Back") { showHome() })

        root.addView(
            text(
                when (category) {
                    "Movie" -> "🎬 Movies"
                    "Anime" -> "🍥 Anime"
                    else -> "📺 Web Series"
                },
                23f,
                accent,
                true
            )
        )

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        films.filter { it.category == category }.forEach { film ->
            list.addView(poster(film))
        }

        scroll.addView(list)
        root.addView(scroll)
    }

    private fun showSearch(query: String) {
        setup("Search Results")
        root.addView(button("← Back") { showHome() })

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        films.filter {
            it.name.contains(query, ignoreCase = true)
        }.forEach { film ->
            list.addView(poster(film))
        }

        if (list.childCount == 0) {
            list.addView(text("No results found", 18f))
        }

        scroll.addView(list)
        root.addView(scroll)
    }

    private fun showDetails(film: Film) {
        setup("TD X OTT")

        root.addView(button("← Back") { showHome() })

        root.addView(
            text(film.emoji, 75f)
        )

        root.addView(
            text(film.name, 27f, white, true)
        )

        root.addView(
            text("${film.category}  •  ${film.year}", 15f, Color.LTGRAY)
        )

        root.addView(
            text(
                "Discover this title and find legal streaming options.",
                16f
            )
        )

        root.addView(
            button("▶ Find Legal Streaming Options") {
                val url = "https://www.justwatch.com/in/search?q=" +
                    Uri.encode(film.name)

                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                startActivity(intent)
            }
        )
    }
}