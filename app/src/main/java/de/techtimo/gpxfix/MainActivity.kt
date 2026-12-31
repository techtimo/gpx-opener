package de.techtimo.gpxfix

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Log
import android.util.Xml
import android.view.View
import android.view.ViewGroup
import android.webkit.MimeTypeMap
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private enum class DefaultState { NOT_SET, CLEARED, STILL_SET }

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
        is Result.Failed -> showScreen(getString(result.message))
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
            else "${contentResolver.getTypeInfo(mime).label} ($mime)"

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

    private fun viewIntent(uri: Uri, mime: String) = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Eigener Task, sonst erbt die Ziel-App unser excludeFromRecents.
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .apply { clipData = ClipData.newRawUri(null, uri) }

    private fun forward(uri: Uri) {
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

        showScreen(getString(R.string.not_gpx))
        findViewById<TextView>(R.id.details).text = listOfNotNull(
            file.name?.let { getString(R.string.file_name, it) },
            getString(R.string.file_type, file.typeLabel),
        ).joinToString("\n")

        val status = findViewById<TextView>(R.id.default_status)
        if (state == DefaultState.STILL_SET) {
            status.setText(R.string.default_still_set)
            status.visibility = View.VISIBLE
            findViewById<Button>(R.id.settings).apply {
                visibility = View.VISIBLE
                setOnClickListener { openDefaultSettings() }
            }
        } else if (defaultWasCleared) {
            status.setText(R.string.default_cleared)
            status.visibility = View.VISIBLE
        }

        findViewById<TextView>(R.id.apps_title).apply {
            setText(if (file.apps.isEmpty()) R.string.no_apps else R.string.open_with)
            visibility = View.VISIBLE
        }
        val list = findViewById<ViewGroup>(R.id.apps)
        for (app in file.apps) {
            val row = layoutInflater.inflate(R.layout.app_row, list, false)
            row.findViewById<ImageView>(R.id.icon).setImageDrawable(app.icon)
            row.findViewById<TextView>(R.id.label).text = app.label
            row.setOnClickListener { openWith(app, file) }
            list.addView(row)
        }
    }

    private fun showScreen(title: String) {
        setContentView(R.layout.not_gpx)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        findViewById<TextView>(R.id.title).text = title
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

    @Suppress("DEPRECATION")
    private fun clearDefault(): DefaultState {
        if (!isDefault()) return DefaultState.NOT_SET
        try {
            packageManager.clearPackagePreferredActivities(packageName)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Standard-Zuordnung nicht löschbar", e)
        }
        return if (isDefault()) DefaultState.STILL_SET else DefaultState.CLEARED
    }

    @Suppress("DEPRECATION")
    private fun isDefault(): Boolean {
        val activities = mutableListOf<ComponentName>()
        packageManager.getPreferredActivities(mutableListOf<IntentFilter>(), activities, packageName)
        return activities.isNotEmpty()
    }

    private fun openDefaultSettings() {
        val action =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS
            else Settings.ACTION_APPLICATION_DETAILS_SETTINGS
        val target = Uri.fromParts("package", packageName, null)
        try {
            startActivity(Intent(action, target))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, target))
        }
    }

    // endregion

    private companion object {
        const val TAG = "GpxFix"
        const val KEY_CLEARED = "default_cleared"
    }
}
