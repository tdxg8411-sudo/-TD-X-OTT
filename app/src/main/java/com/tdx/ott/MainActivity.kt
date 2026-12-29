
package com.tdx.ott

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {

    private val dark = Color.rgb(15, 15, 25)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showHome()
    }

    private fun makeText(value: String, size: Float): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 12, 8, 12)
        }
    }

    private fun showHome() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 40, 24, 24)
            setBackgroundColor(dark)
        }

        layout.addView(makeText("🎬 TD X OTT", 30f))
        layout.addView(makeText("Movies • Anime • Web Series", 16f))

        val search = EditText(this).apply {
            hint = "Search movies or anime..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        layout.addView(search)

        addCategoryButton(layout, "🎥 Movies",
            listOf("Popular Movies", "New Movies", "Action Movies"))

        addCategoryButton(layout, "🍥 Anime",
            listOf("Popular Anime", "Action Anime", "Adventure Anime"))

        addCategoryButton(layout, "📺 Web Series",
            listOf("Popular Web Series", "Drama Series", "Thriller Series"))

        addCategoryButton(layout, "⭐ Popular",
            listOf("Popular Movies", "Popular Anime", "Popular Web Series"))

        setContentView(layout)
    }

    private fun addCategoryButton(
        layout: LinearLayout,
        label: String,
        entries: List<String>
    ) {
        val button = Button(this).apply {
            text = label
            setOnClickListener { showCategory(label, entries) }
        }
        layout.addView(button)
    }

    private fun showCategory(title: String, entries: List<String>) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 24)
            setBackgroundColor(dark)
        }

        val back = Button(this).apply {
            text = "← Back"
            setOnClickListener { showHome() }
        }
        layout.addView(back)
        layout.addView(makeText(title, 26f))
        layout.addView(makeText("Choose a section", 16f))

        entries.forEach { entry ->
            val item = Button(this).apply {
                text = entry
                setOnClickListener {
                    Toast.makeText(
                        this@MainActivity,
                        "Content will be added here.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            layout.addView(item)
        }

        setContentView(layout)
    }
}