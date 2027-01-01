package de.techtimo.gpxopener

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Bundle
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

    private class Handler(val apps: List<ResolveInfo>, val chosen: ResolveInfo?)

    private class TypeState(val mime: String, val chosen: ResolveInfo?)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setScreen(R.layout.start)
        findViewById<View>(R.id.more).setOnClickListener(::showMenu)
    }

    /** Auch nach der Rückkehr aus Dialog oder Einstellungen den aktuellen Stand zeigen. */
    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val types = TYPE_GROUPS.associateWith { group ->
            group.mimes.map { TypeState(it, handlerFor(it).chosen) }
        }
        val map = handlerFor(GPX_MIME)
        showHero(types.values.flatten(), map)
        showTypes(types)
        showMapApp(map)
    }

    // region Stand und nächster Schritt

    private fun showHero(types: List<TypeState>, map: Handler) {
        // Zeigt Android oben die zuletzt benutzte App, öffnet ein Tipp auf GPX Opener nur einmal und ohne
        // „Immer“ anzubieten. Beim zweiten Mal steht meist GPX Opener oben. Android hält aber manchmal an
        // einem alten Eintrag fest. Den ersetzt nur ein „Immer“ für die App, die oben steht.
        val onlyOnce = types.firstOrNull { it.chosen == null && it.mime == MainActivity.lastSetupType }
        val next = onlyOnce ?: types.firstOrNull { !it.isOurs }
        val done = types.count { it.isOurs }
        val other = next?.chosen
        val mapApp = map.chosen

        when {
            map.apps.isEmpty() -> hero(
                getString(R.string.setup_no_map_title), getString(R.string.setup_no_map_text)
            )
            next != null && other != null -> hero(
                getString(R.string.setup_other_title, other.label),
                getString(R.string.setup_other_text, other.label),
                R.string.android_settings,
            ) { openDefaultSettings(other.activityInfo.packageName) }
            onlyOnce != null -> hero(
                getString(R.string.setup_once_title), getString(R.string.setup_once_text), R.string.setup_continue
            ) { chooseFor(onlyOnce.mime) }
            next != null && done == 0 -> hero(
                getString(R.string.setup_title), getString(R.string.setup_text), R.string.setup_action
            ) { chooseFor(next.mime) }
            next != null -> hero(
                getString(R.string.setup_progress_title, done, types.size),
                getString(R.string.setup_progress_text),
                R.string.setup_continue,
            ) { chooseFor(next.mime) }
            mapApp == null -> hero(
                getString(R.string.setup_map_title), getString(R.string.setup_map_text), R.string.map_choose
            ) { openSample(GPX_MIME) }
            else -> hero(
                getString(R.string.done_title),
                getString(R.string.done_text, mapApp.label),
                R.string.done_action,
                done = true,
            ) { openSample(GPX_MIME) }
        }
    }

    private fun hero(
        title: String,
        text: String,
        action: Int = 0,
        done: Boolean = false,
        onClick: () -> Unit = {},
    ) {
        findViewById<View>(R.id.hero_track).visibility = visibleIf(!done)
        findViewById<View>(R.id.hero_check).visibility = visibleIf(done)
        findViewById<TextView>(R.id.hero_title).text = title
        findViewById<TextView>(R.id.hero_text).text = text
        findViewById<Button>(R.id.hero_action).apply {
            visibility = visibleIf(action != 0)
            if (action != 0) setText(action)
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
                ) { openDefaultSettings(other.activityInfo.packageName) }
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

    private fun showMapApp(map: Handler) {
        val list = findViewById<ViewGroup>(R.id.map)
        list.removeAllViews()
        val chosen = map.chosen
        when {
            map.apps.isEmpty() -> addRow(list, getString(R.string.map_none))
            chosen == null -> addRow(
                list, getString(R.string.map_choose), getString(R.string.state_ask), trailing = R.drawable.ic_chevron
            ) { openSample(GPX_MIME) }
            else -> {
                val isOnlyApp = map.apps.size == 1
                addRow(
                    list,
                    chosen.label,
                    getString(if (isOnlyApp) R.string.map_only else R.string.map_always),
                    icon = chosen.loadIcon(packageManager),
                )
                if (!isOnlyApp) addRow(
                    list,
                    getString(R.string.android_settings),
                    getString(R.string.android_settings_hint),
                    trailing = R.drawable.ic_external,
                ) { openDefaultSettings(chosen.activityInfo.packageName) }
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

    /** [Handler.chosen] ist die App, die Android ohne Rückfrage öffnet, oder null, wenn es fragt. */
    private fun handlerFor(mime: String): Handler {
        val intent = viewIntent(Uri.parse("content://$packageName.files/gpx/${sampleName(mime)}"), mime)
        val apps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        // Ohne „Immer“ liefert Android hier den Auswahldialog selbst, der nicht in der Liste steht.
        val chosen = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.takeIf { found -> apps.any { it.isSameAs(found) } }
        return Handler(apps, chosen)
    }

    private fun sampleName(mime: String) = if (mime == GPX_MIME) SAMPLE_NAME else SAMPLE_NAME_MISLABELED

    /** Im eigenen Task, damit MainActivity nach der Auswahl hierher zurückkehrt. */
    private fun chooseFor(mime: String) = openSample(mime, sameTask = true)

    private fun openSample(mime: String, sameTask: Boolean = false) {
        try {
            // Neuer Ordner je Aufruf: MainActivity räumt Ordner auf, die älter als einen Tag sind.
            val dir = File(File(cacheDir, "gpx"), UUID.randomUUID().toString())
            if (!dir.mkdirs()) throw IOException("Ordner nicht angelegt: $dir")
            val file = File(dir, sampleName(mime))
            file.writeText(SAMPLE_GPX)
            val intent = viewIntent(FileProvider.getUriForFile(this, "$packageName.files", file), mime)
            if (sameTask) intent.removeFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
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

    private fun ResolveInfo.isSameAs(other: ResolveInfo) =
        activityInfo.packageName == other.activityInfo.packageName &&
            activityInfo.name == other.activityInfo.name

    private companion object {
        /** Typen, mit denen Messenger GPX-Dateien melden. Muss zu den Filtern im Manifest passen. */
        val TYPE_GROUPS = listOf(
            TypeGroup(R.string.type_generic, listOf(UNKNOWN_MIME)),
            TypeGroup(R.string.type_xml, listOf("application/xml", "text/xml")),
            TypeGroup(R.string.type_special, listOf("application/gpx", "application/x-gpx+xml")),
        )

        const val TAG = "GpxOpener"
        const val REPO_URL = "https://github.com/techtimo/gpx-opener"
    }
}
