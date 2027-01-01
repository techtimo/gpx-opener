package de.techtimo.gpxfix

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
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Startbildschirm über das Launcher-Symbol.
 *
 * „Immer“ und „Nur einmal“ kann eine App nicht selbst setzen. Die Knöpfe öffnen deshalb mit einer
 * Beispieldatei den Dialog von Android oder die Einstellungen, in denen sich die Wahl löschen lässt.
 */
class StartActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.start)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        findViewById<Button>(R.id.fix_reset).setOnClickListener {
            if (clearDefault() == DefaultState.STILL_SET) openDefaultSettings()
            refresh()
        }
        findViewById<Button>(R.id.map_choose).setOnClickListener { openSample(GPX_MIME) }
        findViewById<Button>(R.id.privacy).setOnClickListener { openPrivacyPolicy() }
    }

    /** Auch nach der Rückkehr aus Dialog oder Einstellungen den aktuellen Stand zeigen. */
    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        refreshTypes()
        findViewById<View>(R.id.fix_reset).visibility = visibleIf(isDefault())
        refreshMapApp()
    }

    /** Android merkt sich „Immer“ je Dateityp, daher eine Zeile für jeden. */
    private fun refreshTypes() {
        val list = findViewById<ViewGroup>(R.id.fix_types)
        list.removeAllViews()
        for (mime in MISLABELED_TYPES) {
            val chosen = handlerFor(mime).chosen
            val row = layoutInflater.inflate(R.layout.type_row, list, false)
            row.findViewById<TextView>(R.id.type).text = mime
            row.findViewById<TextView>(R.id.state).text = when (chosen?.activityInfo?.packageName) {
                null -> getString(R.string.type_ask)
                packageName -> getString(R.string.type_fix)
                else -> getString(R.string.type_other, chosen.loadLabel(packageManager))
            }
            row.setOnClickListener {
                // Steht eine andere App auf „Immer“, käme kein Dialog. Erst dort zurücksetzen.
                if (chosen == null || chosen.activityInfo.packageName == packageName) openSample(mime)
                else openDefaultSettings(chosen.activityInfo.packageName)
            }
            list.addView(row)
        }
    }

    private class Handler(val apps: List<ResolveInfo>, val chosen: ResolveInfo?)

    /** [Handler.chosen] ist die App, die Android ohne Rückfrage öffnet, oder null, wenn es fragt. */
    private fun handlerFor(mime: String): Handler {
        val intent = viewIntent(Uri.parse("content://$packageName.files/gpx/$SAMPLE_NAME"), mime)
        val apps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        // Ohne „Immer“ liefert Android hier den Auswahldialog selbst, der nicht in der Liste steht.
        val chosen = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.takeIf { found -> apps.any { it.isSameAs(found) } }
        return Handler(apps, chosen)
    }

    private fun refreshMapApp() {
        val handler = handlerFor(GPX_MIME)
        val apps = handler.apps
        val chosen = handler.chosen
        val isOnlyApp = apps.size == 1

        findViewById<TextView>(R.id.map_status).text = when {
            apps.isEmpty() -> getString(R.string.map_none)
            chosen == null -> getString(R.string.map_ask)
            isOnlyApp -> getString(R.string.map_only, chosen.loadLabel(packageManager))
            else -> getString(R.string.map_always, chosen.loadLabel(packageManager))
        }
        findViewById<Button>(R.id.map_choose).apply {
            visibility = visibleIf(apps.isNotEmpty())
            setText(if (chosen == null) R.string.map_choose else R.string.map_test)
        }
        findViewById<Button>(R.id.map_settings).apply {
            visibility = visibleIf(chosen != null && !isOnlyApp)
            if (chosen != null) {
                text = getString(R.string.map_settings, chosen.loadLabel(packageManager))
                setOnClickListener { openDefaultSettings(chosen.activityInfo.packageName) }
            }
        }
    }

    private fun openSample(mime: String) {
        try {
            // Neuer Ordner je Aufruf: MainActivity räumt Ordner auf, die älter als einen Tag sind.
            val dir = File(File(cacheDir, "gpx"), UUID.randomUUID().toString())
            if (!dir.mkdirs()) throw IOException("Ordner nicht angelegt: $dir")
            val file = File(dir, SAMPLE_NAME)
            file.writeText(SAMPLE_GPX)
            startActivity(viewIntent(FileProvider.getUriForFile(this, "$packageName.files", file), mime))
        } catch (e: IOException) {
            Log.w(TAG, "Beispieldatei nicht geschrieben", e)
            Toast.makeText(this, R.string.copy_failed, Toast.LENGTH_LONG).show()
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_apps, Toast.LENGTH_LONG).show()
        }
    }

    private fun openPrivacyPolicy() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, PRIVACY_URL, Toast.LENGTH_LONG).show()
        }
    }

    private fun ResolveInfo.isSameAs(other: ResolveInfo) =
        activityInfo.packageName == other.activityInfo.packageName &&
            activityInfo.name == other.activityInfo.name

    private fun visibleIf(condition: Boolean) = if (condition) View.VISIBLE else View.GONE

    private companion object {
        /** Typen, mit denen Messenger GPX-Dateien melden. Muss zu den Filtern im Manifest passen. */
        val MISLABELED_TYPES = listOf(
            UNKNOWN_MIME,
            "application/xml",
            "text/xml",
            "application/gpx",
            "application/x-gpx+xml",
        )

        const val TAG = "GpxFix"
        const val PRIVACY_URL = "https://github.com/techtimo/gpx-opener/blob/main/DATENSCHUTZ.md"
    }
}
