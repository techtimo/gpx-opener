package de.techtimo.gpxopener

import android.net.Uri
import androidx.core.content.FileProvider

/** Hier liegen nur geprüfte GPX-Dateien; MimeTypeMap kennt .gpx nicht auf jedem Gerät. */
class GpxFileProvider : FileProvider() {
    override fun getType(uri: Uri): String = GPX_MIME
}
