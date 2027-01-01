package de.techtimo.gpxopener

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log

private const val TAG = "GpxOpener"

enum class DefaultState { NOT_SET, CLEARED, STILL_SET }

fun viewIntent(uri: Uri, mime: String): Intent = Intent(Intent.ACTION_VIEW)
    .setDataAndType(uri, mime)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // Eigener Task, sonst erbt die Ziel-App unser excludeFromRecents.
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    .apply { clipData = ClipData.newRawUri(null, uri) }

/** [chosen] ist die App, die Android ohne Rückfrage öffnet, oder null, wenn es fragt. */
class Candidates(val apps: List<ResolveInfo>, val chosen: ResolveInfo?) {
    val isOnlyApp get() = apps.size == 1
}

fun sampleName(mime: String) = if (mime == GPX_MIME) SAMPLE_NAME else SAMPLE_NAME_MISLABELED

/** Standort-Link, wie ihn Messenger und Kalender verwenden. Zeigt auf die Zugspitze. */
fun geoIntent(): Intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:47.4211,10.9853?q=47.4211,10.9853(Zugspitze)"))

fun Context.candidatesFor(mime: String): Candidates =
    candidatesFor(viewIntent(Uri.parse("content://$packageName.files/gpx/${sampleName(mime)}"), mime))

fun Context.candidatesFor(intent: Intent): Candidates {
    val apps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
    // Ohne „Immer“ liefert Android hier den Auswahldialog selbst, der nicht in der Liste steht.
    val chosen = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.takeIf { found ->
        apps.any {
            it.activityInfo.packageName == found.activityInfo.packageName &&
                it.activityInfo.name == found.activityInfo.name
        }
    }
    return Candidates(apps, chosen)
}

/** Ob GPX Opener für mindestens einen Dateityp mit „Immer“ gewählt wurde. */
@Suppress("DEPRECATION")
fun Context.isDefault(): Boolean {
    val activities = mutableListOf<ComponentName>()
    packageManager.getPreferredActivities(mutableListOf<IntentFilter>(), activities, packageName)
    return activities.isNotEmpty()
}

@Suppress("DEPRECATION")
fun Context.clearDefault(): DefaultState {
    if (!isDefault()) return DefaultState.NOT_SET
    try {
        packageManager.clearPackagePreferredActivities(packageName)
    } catch (e: RuntimeException) {
        Log.w(TAG, "Standard-Zuordnung nicht löschbar", e)
    }
    return if (isDefault()) DefaultState.STILL_SET else DefaultState.CLEARED
}

/** Öffnet „Standardmäßig öffnen“ der App [forPackage]; nur dort lässt sich eine fremde Zuordnung löschen. */
@Suppress("DEPRECATION")
fun Activity.openDefaultSettings(forPackage: String = packageName, requestCode: Int = -1) {
    val action =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS
        else Settings.ACTION_APPLICATION_DETAILS_SETTINGS
    val target = Uri.fromParts("package", forPackage, null)
    try {
        startActivityForResult(Intent(action, target), requestCode)
    } catch (_: ActivityNotFoundException) {
        startActivityForResult(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, target), requestCode)
    }
}
