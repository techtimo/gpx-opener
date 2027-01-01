package de.techtimo.gpxopener

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Startbildschirm über das Launcher-Symbol: oben der Stand mit dem nächsten Schritt, darunter die Details.
 *
 * „Immer“ und „Nur einmal“ kann eine App nicht selbst setzen. Die Knöpfe öffnen deshalb mit einer
 * Beispieldatei den Dialog von Android oder die Einstellungen, in denen sich die Wahl löschen lässt.
 */
class StartActivity : Activity() {

    /** Dateitypen, die für Nutzer dasselbe bedeuten. Android merkt sich „Immer“ trotzdem für jeden einzeln. */
    private class TypeGroup(val label: Int, val mimes: List<String>)

    private val handler = Handler(Looper.getMainLooper())

    private class TypeState(val mime: String, val chosen: ResolveInfo?)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setScreen(R.layout.start)
        findViewById<View>(R.id.more).setOnClickListener(::showMenu)
    }

    /** Auch nach der Rückkehr aus Dialog oder Einstellungen den aktuellen Stand zeigen. */
    override fun onResume() {
        super.onResume()
        handler.removeCallbacksAndMessages(null)
        refresh()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun refresh() {
        val types = TYPE_GROUPS.associateWith { group ->
            group.mimes.map { TypeState(it, candidatesFor(it).chosen) }
        }
        val map = candidatesFor(GPX_MIME)
        val geo = candidatesFor(geoIntent())
        showHero(types.values.flatten(), map, geo)
        showTypes(types)
        showMapApp(R.id.map, map, R.string.map_ask) { candidatesFor(GPX_MIME) }
        showMapApp(R.id.geo, geo, R.string.geo_ask) { candidatesFor(geoIntent()) }
        if (geo.chosen == null && geo.apps.isNotEmpty()) addRow(
            findViewById(R.id.geo), getString(R.string.geo_test), trailing = R.drawable.ic_chevron
        ) { startActivity(geoIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    // region Stand und nächster Schritt

    /**
     * Android stellt oft die zuletzt benutzte App mit „Immer“ nach oben und hält daran fest. GPX Opener
     * lässt sich dann nur ohne „Immer“ öffnen. Der Umweg: der oberen App „Immer“ geben, das dort löschen
     * und erst dann GPX Opener wählen. [app] ist bekannt, sobald sie auf „Immer“ stand.
     */
    private class Detour(val mime: String, val app: CharSequence?)

    /** Leitet den Schritt aus dem ab, was Android gerade meldet, damit er auch nach Umwegen stimmt. */
    private fun updateDetour(types: List<TypeState>) {
        val onlyOnce = MainActivity.onlyOnceType
        MainActivity.onlyOnceType = null
        val blocked = types.firstOrNull { it.chosen != null && !it.isOurs }
        detour = when {
            blocked != null -> Detour(blocked.mime, blocked.chosen?.label)
            onlyOnce != null && types.any { it.mime == onlyOnce && it.chosen == null } -> Detour(onlyOnce, null)
            else -> detour?.takeIf { old -> types.any { it.mime == old.mime && it.chosen == null } }
        }
    }

    private fun showHero(types: List<TypeState>, map: Candidates, geo: Candidates) {
        updateDetour(types)
        val next = types.firstOrNull { !it.isOurs }
        val done = types.count { it.isOurs }
        val current = detour
        val blocking = types.firstOrNull { it.mime == current?.mime }?.chosen
        val mapApp = map.chosen
        val geoApp = geo.chosen

        showSteps(current, if (blocking != null) 1 else if (current?.app != null) 2 else 0)
        when {
            map.apps.isEmpty() -> hero(
                getString(R.string.setup_no_map_title), getString(R.string.setup_no_map_text)
            )
            current != null && blocking != null -> hero(
                getString(R.string.step_clear_title),
                getString(R.string.step_clear_text, blocking.label),
                getString(R.string.step_clear_action, blocking.label),
            ) { clearDefaultOf(blocking) { candidatesFor(current.mime) } }
            current != null && current.app != null -> hero(
                getString(R.string.step_choose_title), null, getString(R.string.setup_continue)
            ) { chooseFor(current.mime) }
            current != null -> hero(
                getString(R.string.step_top_title), getString(R.string.step_top_text), getString(R.string.setup_continue)
            ) { chooseFor(current.mime) }
            next != null && done == 0 -> hero(
                getString(R.string.setup_title), getString(R.string.setup_text), getString(R.string.setup_action)
            ) { chooseFor(next.mime) }
            next != null -> hero(
                getString(R.string.setup_progress_title, done, types.size),
                getString(R.string.setup_progress_text),
                getString(R.string.setup_continue),
            ) { chooseFor(next.mime) }
            mapApp != null && !map.isOnlyApp -> hero(
                getString(R.string.map_fixed_title, mapApp.label),
                getString(R.string.map_fixed_text, mapApp.label),
                getString(R.string.step_clear_action, mapApp.label),
            ) { clearDefaultOf(mapApp) { candidatesFor(GPX_MIME) } }
            geoApp != null && !geo.isOnlyApp -> hero(
                getString(R.string.geo_fixed_title, geoApp.label),
                getString(R.string.geo_fixed_text, geoApp.label),
                getString(R.string.step_clear_action, geoApp.label),
            ) { clearDefaultOf(geoApp) { candidatesFor(geoIntent()) } }
            else -> hero(
                getString(R.string.done_title),
                if (mapApp == null) getString(R.string.done_text_ask) else getString(R.string.done_text, mapApp.label),
                getString(R.string.done_action),
                done = true,
            ) { openSample(GPX_MIME) }
        }
    }

    private fun showSteps(detour: Detour?, current: Int) {
        val list = findViewById<ViewGroup>(R.id.hero_steps)
        list.removeAllViews()
        list.visibility = visibleIf(detour != null)
        if (detour == null) return
        val labels = listOf(
            detour.app?.let { getString(R.string.step_top_done, it) } ?: getString(R.string.step_top),
            getString(R.string.step_clear),
            getString(R.string.step_choose),
        )
        labels.forEachIndexed { index, label ->
            val view = layoutInflater.inflate(R.layout.step, list, false) as TextView
            val (icon, state) = when {
                index < current -> R.drawable.ic_check to R.string.step_state_done
                index == current -> R.drawable.ic_step_current to R.string.step_state_current
                else -> R.drawable.ic_step_open to R.string.step_state_open
            }
            view.text = label
            view.contentDescription = getString(state, label)
            view.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
            if (index == current) view.setTypeface(view.typeface, Typeface.BOLD)
            list.addView(view)
        }
    }

    private fun hero(
        title: String,
        text: String?,
        action: String? = null,
        done: Boolean = false,
        onClick: () -> Unit = {},
    ) {
        findViewById<View>(R.id.hero_track).visibility = visibleIf(!done && detour == null)
        findViewById<View>(R.id.hero_check).visibility = visibleIf(done)
        findViewById<TextView>(R.id.hero_title).text = title
        findViewById<TextView>(R.id.hero_text).apply {
            this.text = text
            visibility = visibleIf(text != null)
        }
        findViewById<Button>(R.id.hero_action).apply {
            visibility = visibleIf(action != null)
            this.text = action
            setOnClickListener { onClick() }
        }
    }

    // endregion

    // region Details

    private fun showTypes(groups: Map<TypeGroup, List<TypeState>>) {
        val list = findViewById<ViewGroup>(R.id.types)
        list.removeAllViews()
        for ((group, types) in groups) {
            val label = getString(group.label)
            val next = types.firstOrNull { !it.isOurs }
            val other = next?.chosen
            val done = types.count { it.isOurs }
            when {
                next == null ->
                    addRow(list, label, getString(R.string.state_always), trailing = R.drawable.ic_check)
                // Steht eine andere App auf „Immer“, käme kein Dialog. Erst dort zurücksetzen.
                other != null -> addRow(
                    list, label, getString(R.string.state_other, other.label), trailing = R.drawable.ic_external
                ) { clearDefaultOf(other) { candidatesFor(next.mime) } }
                else -> addRow(
                    list,
                    label,
                    if (done == 0) getString(R.string.state_ask)
                    else getString(R.string.state_partly, done, types.size),
                    trailing = R.drawable.ic_chevron,
                ) { chooseFor(next.mime) }
            }
        }
        if (isDefault()) {
            val reset = addRow(list, getString(R.string.types_reset)) {
                if (clearDefault() == DefaultState.STILL_SET) openDefaultSettings()
                refresh()
            }
            reset.findViewById<TextView>(R.id.label).setTextColor(themeColor(R.attr.appPrimary))
        }
    }

    /**
     * Gewollt ist die Auswahl bei jeder Datei und jedem Link. Eine App auf „Immer“ ist deshalb ein Hinweis
     * wert. [lookup] fragt den Stand neu ab, um das Löschen zu erkennen.
     */
    private fun showMapApp(listId: Int, map: Candidates, askLabel: Int, lookup: () -> Candidates) {
        val list = findViewById<ViewGroup>(listId)
        list.removeAllViews()
        val chosen = map.chosen
        when {
            map.apps.isEmpty() -> addRow(list, getString(R.string.map_none))
            chosen == null -> addRow(
                list, getString(askLabel), getString(R.string.map_ask_hint), trailing = R.drawable.ic_check
            )
            map.isOnlyApp -> addRow(
                list, chosen.label, getString(R.string.map_only), icon = chosen.loadIcon(packageManager)
            )
            else -> {
                addRow(list, chosen.label, getString(R.string.map_always), icon = chosen.loadIcon(packageManager))
                addRow(
                    list,
                    getString(R.string.map_restore),
                    getString(R.string.map_restore_hint),
                    trailing = R.drawable.ic_external,
                ) { clearDefaultOf(chosen, lookup) }
            }
        }
    }

    // endregion

    private fun showMenu(anchor: View) {
        PopupMenu(this, anchor).apply {
            if (canUseSystemColors) {
                menu.add(R.string.system_colors).apply {
                    isCheckable = true
                    isChecked = useSystemColors
                    setOnMenuItemClickListener {
                        useSystemColors = !useSystemColors
                        recreate()
                        true
                    }
                }
            }
            menu.add(R.string.privacy).setOnMenuItemClickListener { openUrl("$REPO_URL/blob/main/DATENSCHUTZ.md") }
            menu.add(R.string.source_code).setOnMenuItemClickListener { openUrl(REPO_URL) }
            show()
        }
    }

    /**
     * Im eigenen Task, damit MainActivity nach der Auswahl hierher zurückkehrt. Bekommt eine andere App
     * „Immer“, öffnet sie die Beispieldatei. Dann geht es von selbst zurück zum nächsten Schritt.
     */
    private fun chooseFor(mime: String) {
        openSample(mime, sameTask = true)
        returnWhen { candidatesFor(mime).chosen.let { it != null && it.activityInfo.packageName != packageName } }
    }

    private fun clearDefaultOf(app: ResolveInfo, lookup: () -> Candidates) {
        openDefaultSettings(app.activityInfo.packageName, REQUEST_STEP)
        returnWhen { lookup().chosen == null }
    }

    /** Prüft im Hintergrund, ob der Schritt erledigt ist, und schließt dann, was für ihn geöffnet wurde. */
    private fun returnWhen(isDone: () -> Boolean) {
        handler.removeCallbacksAndMessages(null)
        val deadline = SystemClock.elapsedRealtime() + WATCH_MILLIS
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (isDone()) {
                    // Die andere App erst starten lassen, sonst träfe es den Dialog von Android.
                    handler.postDelayed({ finishActivity(REQUEST_STEP) }, SETTLE_MILLIS)
                    // Hat sie inzwischen einen weiteren Bildschirm geöffnet, hilft nur, ihn aus dem Task zu räumen.
                    handler.postDelayed({
                        startActivity(
                            Intent(this@StartActivity, StartActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        )
                    }, 2 * SETTLE_MILLIS)
                } else if (SystemClock.elapsedRealtime() < deadline) {
                    handler.postDelayed(this, POLL_MILLIS)
                }
            }
        }, POLL_MILLIS)
    }

    private fun openSample(mime: String, sameTask: Boolean = false) {
        try {
            // Neuer Ordner je Aufruf: MainActivity räumt Ordner auf, die älter als einen Tag sind.
            val dir = File(File(cacheDir, "gpx"), UUID.randomUUID().toString())
            if (!dir.mkdirs()) throw IOException("Ordner nicht angelegt: $dir")
            val file = File(dir, sampleName(mime))
            file.writeText(SAMPLE_GPX)
            val intent = viewIntent(FileProvider.getUriForFile(this, "$packageName.files", file), mime)
            if (sameTask) {
                intent.removeFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQUEST_STEP)
            } else {
                startActivity(intent)
            }
        } catch (e: IOException) {
            Log.w(TAG, "Beispieldatei nicht geschrieben", e)
            Toast.makeText(this, R.string.copy_failed, Toast.LENGTH_LONG).show()
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_apps, Toast.LENGTH_LONG).show()
        }
    }

    private fun openUrl(url: String): Boolean {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, url, Toast.LENGTH_LONG).show()
        }
        return true
    }

    private val TypeState.isOurs get() = chosen?.activityInfo?.packageName == packageName

    private val ResolveInfo.label: CharSequence get() = loadLabel(packageManager)

    private companion object {
        /** Typen, mit denen Messenger GPX-Dateien melden. Muss zu den Filtern im Manifest passen. */
        val TYPE_GROUPS = listOf(
            TypeGroup(R.string.type_generic, listOf(UNKNOWN_MIME)),
            TypeGroup(R.string.type_xml, listOf("application/xml", "text/xml")),
            TypeGroup(R.string.type_special, listOf("application/gpx", "application/x-gpx+xml")),
        )

        /** Überlebt eine Drehung, nicht aber das Ende der App. */
        var detour: Detour? = null

        const val TAG = "GpxOpener"
        const val REQUEST_STEP = 1
        const val POLL_MILLIS = 300L
        const val SETTLE_MILLIS = 700L
        const val WATCH_MILLIS = 120_000L
        const val REPO_URL = "https://github.com/techtimo/gpx-opener"
    }
}
