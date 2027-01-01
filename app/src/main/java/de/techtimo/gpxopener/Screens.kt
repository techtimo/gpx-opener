package de.techtimo.gpxopener

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

private const val KEY_SYSTEM_COLORS = "system_colors"
private const val KEY_WARNED_MAP_APP = "warned_map_app"

private val Context.settings: SharedPreferences
    get() = getSharedPreferences("settings", Context.MODE_PRIVATE)

/** Farben aus dem Hintergrundbild gibt es erst ab Android 12. */
val canUseSystemColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

var Context.useSystemColors: Boolean
    get() = canUseSystemColors && settings.getBoolean(KEY_SYSTEM_COLORS, false)
    set(value) = settings.edit().putBoolean(KEY_SYSTEM_COLORS, value).apply()

/** Karten-App, auf deren „Immer“ schon hingewiesen wurde, damit der Hinweis nicht bei jeder Datei kommt. */
var Context.warnedMapApp: String?
    get() = settings.getString(KEY_WARNED_MAP_APP, null)
    set(value) = settings.edit().putString(KEY_WARNED_MAP_APP, value).apply()

/** Setzt ein Layout mit fester Kopfzeile (root) und Inhalt (scroll), der unter die Navigationsleiste scrollt. */
fun Activity.setScreen(layout: Int) {
    if (useSystemColors) theme.applyStyle(R.style.SystemColors, true)
    setContentView(layout)
    // MainActivity ist durchsichtig: Ohne Hintergrund schiene die App dahinter unter den Systemleisten durch.
    window.setBackgroundDrawable(ColorDrawable(themeColor(android.R.attr.colorBackground)))
    val scroll = findViewById<View>(R.id.scroll)
    ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        view.setPadding(bars.left, bars.top, bars.right, 0)
        scroll.setPadding(0, 0, 0, bars.bottom)
        insets
    }
}

fun Context.themeColor(attribute: Int): Int =
    TypedValue().also { theme.resolveAttribute(attribute, it, true) }.data

/** Hängt eine Listenzeile an. Ohne [onClick] ist sie reine Anzeige. */
fun Activity.addRow(
    list: ViewGroup,
    label: CharSequence,
    state: CharSequence? = null,
    icon: Drawable? = null,
    trailing: Int = 0,
    onClick: (() -> Unit)? = null,
): View {
    val row = layoutInflater.inflate(R.layout.row, list, false)
    row.findViewById<TextView>(R.id.label).text = label
    row.findViewById<TextView>(R.id.state).apply {
        text = state
        visibility = visibleIf(state != null)
    }
    row.findViewById<ImageView>(R.id.icon).apply {
        setImageDrawable(icon)
        visibility = visibleIf(icon != null)
    }
    row.findViewById<ImageView>(R.id.trailing).apply {
        setImageResource(trailing)
        visibility = visibleIf(trailing != 0)
    }
    if (onClick != null) row.setOnClickListener { onClick() }
    // Rundet die äußeren Ecken der Liste. Als XML-Attribut gibt es das erst ab Android 12.
    list.clipToOutline = true
    list.addView(row)
    return row
}

fun visibleIf(condition: Boolean) = if (condition) View.VISIBLE else View.GONE
