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
        findViewById<Button>(R.id.fix_choose).setOnClickListener { openSample(UNKNOWN_MIME) }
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
        val fixIsDefault = isDefault()
        findViewById<TextView>(R.id.fix_status)
            .setText(if (fixIsDefault) R.string.fix_always else R.string.fix_ask)
        findViewById<View>(R.id.fix_choose).visibility = visibleIf(!fixIsDefault)
        findViewById<View>(R.id.fix_reset).visibility = visibleIf(fixIsDefault)
        refreshMapApp()
    }

    private fun refreshMapApp() {
        val intent = viewIntent(Uri.parse("content://$packageName.files/gpx/$SAMPLE_NAME"), GPX_MIME)
        val apps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        // Ohne „Immer“ liefert Android hier den Auswahldialog selbst, der nicht in der Liste steht.
        val chosen = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.takeIf { found -> apps.any { it.isSameAs(found) } }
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
        const val TAG = "GpxFix"
        const val PRIVACY_URL = "https://github.com/techtimo/gpx-opener/blob/main/DATENSCHUTZ.md"
    }
}
