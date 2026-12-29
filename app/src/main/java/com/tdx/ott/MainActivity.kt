package com.tdx.ott

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(24, 40, 24, 24)
        layout.setBackgroundColor(Color.rgb(15, 15, 25))

        val title = TextView(this)
        title.text = "🎬 TD X OTT"
        title.textSize = 30f
        title.setTextColor(Color.WHITE)
        title.gravity = Gravity.CENTER
        layout.addView(title)

        val subtitle = TextView(this)
        subtitle.text = "Movies • Anime • Web Series"
        subtitle.textSize = 16f
        subtitle.setTextColor(Color.LTGRAY)
        subtitle.gravity = Gravity.CENTER
        layout.addView(subtitle)

        val search = EditText(this)
        search.hint = "Search movies or anime..."
        search.setTextColor(Color.WHITE)
        search.setHintTextColor(Color.GRAY)
        layout.addView(search)

        val items = listOf(
            "🎥 Movies",
            "🍥 Anime",
            "📺 Web Series",
            "⭐ Popular"
        )

        items.forEach { item ->
            val button = Button(this)
            button.text = item
            layout.addView(button)
        }

        setContentView(layout)
    }
}