package de.techtimo.gpxopener

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.util.Xml
import android.view.View
import android.view.ViewGroup
import android.webkit.MimeTypeMap
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private class AppEntry(val component: ComponentName, val label: CharSequence, val icon: Drawable)

    private sealed interface Result {
        class Gpx(val uri: Uri) : Result
        class Other(
            val source: Uri,
            val name: String?,
            val mime: String,
            val typeLabel: String,
            val apps: List<AppEntry>,
        ) : Result
        class Failed(val message: Int) : Result
    }

    /** Überlebt eine Drehung: Beim zweiten Durchlauf ist die Zuordnung ja schon gelöscht. */
    private var defaultWasCleared = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        defaultWasCleared = savedInstanceState?.getBoolean(KEY_CLEARED) ?: false

        // Beispieldatei vom Startbildschirm: Die Auswahl im Dialog ist getroffen, mehr war nicht gefragt.
        if (sourceUri()?.authority == "$packageName.files") {
            onlyOnceType = intent.type
            finish()
            return
        }

        thread(name = "inspect") {
            val result = try {
                process()
            } catch (e: Exception) {
                // Fremde Provider können beliebige Exceptions durchreichen.
                Log.w(TAG, "Datei nicht lesbar", e)
                Result.Failed(R.string.unreadable)
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) show(result)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_CLEARED, defaultWasCleared)
    }

    private fun show(result: Result) = when (result) {
        is Result.Gpx -> forward(result.uri)
        is Result.Other -> showNotGpx(result)
        is Result.Failed -> showFailed(result.message)
    }

    // region Hintergrund-Thread

    private fun process(): Result {
        val cacheRoot = File(cacheDir, "gpx")
        deleteOldFiles(cacheRoot)

        val source = sourceUri() ?: return Result.Failed(R.string.unreadable)
        val name = displayName(source)
        val stream = contentResolver.openInputStream(source)
            ?: return Result.Failed(R.string.unreadable)

        stream.use { input ->
            // Nur einmal öffnen: Manche Provider liefern den Inhalt kein zweites Mal.
            val head = input.readHead()
            val root = rootElement(head, Xml.newPullParser())
            if (root != "gpx") return describe(source, name, head, root)

            val dir = File(cacheRoot, UUID.randomUUID().toString())
            try {
                check(dir.mkdirs())
                val file = File(dir, safeGpxName(name))
                file.outputStream().use {
                    it.write(head)
                    input.copyTo(it)
                }
                return Result.Gpx(FileProvider.getUriForFile(this, "$packageName.files", file))
            } catch (e: Exception) {
                Log.w(TAG, "Kopieren fehlgeschlagen", e)
                dir.deleteRecursively()
                return Result.Failed(R.string.copy_failed)
            }
        }
    }

    /** Nur content-URIs: Über file:// könnte eine fremde App auf unsere privaten Dateien zeigen. */
    private fun sourceUri(): Uri? {
        val uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND ->
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        return uri?.takeIf { it.scheme == "content" }
    }

    private fun displayName(uri: Uri): String? = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            val column = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && it.moveToFirst()) it.getString(column) else null
        }
    } catch (e: Exception) {
        Log.w(TAG, "Kein Dateiname", e)
        null
    }

    private fun describe(source: Uri, name: String?, head: ByteArray, root: String?): Result.Other {
        val mime = detectMime(head, root, name, MimeTypeMap.getSingleton()::getMimeTypeFromExtension)
        val typeLabel =
            if (mime == UNKNOWN_MIME) getString(R.string.type_unknown)
            else contentResolver.getTypeInfo(mime).label.toString()

        val apps = packageManager
            .queryIntentActivities(viewIntent(source, mime), PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo }
            .filter { it.packageName != packageName && it.exported }
            .map {
                AppEntry(
                    ComponentName(it.packageName, it.name),
                    it.loadLabel(packageManager),
                    it.loadIcon(packageManager),
                )
            }
        return Result.Other(source, name, mime, typeLabel, apps)
    }

    /** Nicht direkt nach der Übergabe löschen: Die Karten-App liest eventuell erst später. */
    private fun deleteOldFiles(cacheRoot: File) {
        val limit = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
        cacheRoot.listFiles()?.filter { it.lastModified() < limit }?.forEach { it.deleteRecursively() }
    }

    // endregion

    /**
     * Ein versehentliches „Immer“ für die Karten-App fällt sonst erst auf, wenn die Auswahl fehlt. Der Hinweis
     * kommt einmal je App und bietet die Auswahl gleich an. Gibt zurück, ob er angezeigt wird.
     */
    private fun showFixedMapApp(uri: Uri): Boolean {
        val map = candidatesFor(GPX_MIME)
        val fixed = map.chosen?.takeUnless { map.isOnlyApp }
        val name = fixed?.activityInfo?.packageName
        if (name == null) warnedMapApp = null
        if (fixed == null || name == null || name == warnedMapApp) return false

        val label = fixed.loadLabel(packageManager)
        setScreen(R.layout.not_gpx)
        findViewById<TextView>(R.id.title).text = getString(R.string.map_fixed_title, label)
        findViewById<View>(R.id.close).setOnClickListener { finish() }
        findViewById<TextView>(R.id.apps_title).apply {
            setText(R.string.map_fixed_open_with)
            visibility = View.VISIBLE
        }
        val list = findViewById<ViewGroup>(R.id.apps)
        for (app in map.apps.filter { it.activityInfo.exported }) {
            addRow(list, app.loadLabel(packageManager), icon = app.loadIcon(packageManager)) {
                warnedMapApp = name
                val target = ComponentName(app.activityInfo.packageName, app.activityInfo.name)
                startActivity(viewIntent(uri, GPX_MIME).setComponent(target))
                finish()
            }
        }
        showNotice(R.string.map_restore, R.string.map_restore_text, R.string.android_settings) {
            openDefaultSettings(name)
        }
        return true
    }

    private fun forward(uri: Uri) {
        if (showFixedMapApp(uri)) return
        try {
            // Bewusst ohne Chooser, damit der System-Dialog "Immer" anbietet.
            startActivity(viewIntent(uri, GPX_MIME))
        } catch (_: ActivityNotFoundException) {
            val send = Intent(Intent.ACTION_SEND)
                .setType(GPX_MIME)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .apply { clipData = ClipData.newRawUri(null, uri) }
            startActivity(
                Intent.createChooser(send, null)
                    .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(componentName))
            )
        }
        finish()
    }

    // region Nicht-GPX-Screen

    private fun showNotGpx(file: Result.Other) {
        val state = clearDefault()
        if (state == DefaultState.CLEARED) defaultWasCleared = true

        showScreen(R.string.not_gpx)
        findViewById<View>(R.id.file).visibility = View.VISIBLE
        findViewById<TextView>(R.id.file_name).text = file.name ?: getString(R.string.file_unnamed)
        findViewById<TextView>(R.id.file_type).text = file.typeLabel

        findViewById<TextView>(R.id.apps_title).apply {
            setText(R.string.open_with)
            visibility = View.VISIBLE
        }
        val list = findViewById<ViewGroup>(R.id.apps)
        if (file.apps.isEmpty()) addRow(list, getString(R.string.no_apps))
        for (app in file.apps) addRow(list, app.label, icon = app.icon) { openWith(app, file) }

        if (state == DefaultState.STILL_SET) {
            showNotice(R.string.still_set_title, R.string.still_set_text, R.string.android_settings) {
                openDefaultSettings()
            }
        } else if (defaultWasCleared) {
            showNotice(R.string.cleared_title, R.string.cleared_text, R.string.cleared_action) {
                // CLEAR_TOP schließt Einstellungen, die dort noch offen sein können.
                startActivity(
                    Intent(this, StartActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
                finish()
            }
        }
    }

    private fun showNotice(title: Int, text: Int, action: Int, onClick: () -> Unit) {
        findViewById<View>(R.id.notice).visibility = View.VISIBLE
        findViewById<TextView>(R.id.notice_title).setText(title)
        findViewById<TextView>(R.id.notice_text).setText(text)
        findViewById<Button>(R.id.notice_action).apply {
            setText(action)
            setOnClickListener { onClick() }
        }
    }

    private fun showFailed(message: Int) {
        showScreen(R.string.failed)
        findViewById<TextView>(R.id.message).apply {
            setText(message)
            visibility = View.VISIBLE
        }
    }

    private fun showScreen(title: Int) {
        setScreen(R.layout.not_gpx)
        findViewById<TextView>(R.id.title).setText(title)
        findViewById<View>(R.id.close).setOnClickListener { finish() }
    }

    private fun openWith(app: AppEntry, file: Result.Other) {
        try {
            startActivity(viewIntent(file.source, file.mime).setComponent(app.component))
            finish()
        } catch (e: Exception) {
            // App inzwischen deinstalliert oder Leserecht nicht übertragbar.
            Log.w(TAG, "Start fehlgeschlagen", e)
            Toast.makeText(this, R.string.open_failed, Toast.LENGTH_LONG).show()
        }
    }

    // endregion

    companion object {
        private const val TAG = "GpxOpener"
        private const val KEY_CLEARED = "default_cleared"

        /** Dateityp, für den beim Einrichten GPX Opener gewählt wurde. Ob mit „Immer“, prüft StartActivity. */
        var onlyOnceType: String? = null
    }
}
