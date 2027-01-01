package de.techtimo.gpxopener

import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

const val GPX_MIME = "application/gpx+xml"
const val UNKNOWN_MIME = "application/octet-stream"

/** So viel vom Dateianfang wird für die Prüfung gelesen. */
const val HEAD_SIZE = 256 * 1024

private const val MAX_NAME_BYTES = 200

fun InputStream.readHead(limit: Int = HEAD_SIZE): ByteArray {
    val buffer = ByteArray(limit)
    var size = 0
    while (size < limit) {
        val n = read(buffer, size, limit - size)
        if (n < 0) break
        size += n
    }
    return buffer.copyOf(size)
}

/**
 * Lokaler Name des Root-Elements oder null, wenn der Inhalt kein XML ist.
 *
 * Der Parser erkennt BOM und Kodierung selbst und überspringt Kommentare und DOCTYPE.
 * Die Namespace-Verarbeitung bleibt aus, damit auch ein nicht deklariertes Präfix durchgeht.
 */
fun rootElement(head: ByteArray, parser: XmlPullParser): String? = try {
    parser.setInput(head.inputStream(), null)
    if (parser.next() == XmlPullParser.START_TAG) parser.name.substringAfterLast(':') else null
} catch (_: Exception) {
    // Bei Binärdaten wirft der Parser nicht nur XmlPullParserException.
    null
}

/** Typ anhand des Inhalts, dann der Endung. [mimeForExtension] ist im Betrieb MimeTypeMap. */
fun detectMime(
    head: ByteArray,
    root: String?,
    fileName: String?,
    mimeForExtension: (String) -> String?,
): String {
    val extension = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
    val byExtension = extension.takeIf { it.isNotEmpty() && it != "gpx" }?.let(mimeForExtension)

    val magic = mimeFromMagic(head)
    if (magic == "application/zip") return zipMime(extension, byExtension)
    if (magic != null) return magic

    return when (root?.lowercase()) {
        null -> byExtension ?: if (looksLikeText(head)) "text/plain" else UNKNOWN_MIME
        "kml" -> "application/vnd.google-earth.kml+xml"
        "trainingcenterdatabase" -> "application/vnd.garmin.tcx+xml"
        "svg" -> "image/svg+xml"
        "html" -> "text/html"
        else -> byExtension ?: "text/xml"
    }
}

/** Viele Formate sind ZIP-Container; welches es ist, sagt nur die Endung. */
private fun zipMime(extension: String, byExtension: String?): String = when (extension) {
    "kmz" -> "application/vnd.google-earth.kmz"
    "docx", "xlsx", "pptx", "odt", "ods", "odp", "epub", "apk", "jar" ->
        byExtension ?: "application/zip"
    else -> "application/zip"
}

private fun mimeFromMagic(b: ByteArray): String? {
    fun at(offset: Int, vararg bytes: Int) =
        b.size >= offset + bytes.size && bytes.indices.all { b[offset + it] == bytes[it].toByte() }

    fun at(offset: Int, text: String) = at(offset, *text.map { it.code }.toIntArray())

    return when {
        at(0, "%PDF-") -> "application/pdf"
        at(0, 0xFF, 0xD8, 0xFF) -> "image/jpeg"
        at(0, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) -> "image/png"
        at(0, "GIF87a") || at(0, "GIF89a") -> "image/gif"
        at(0, "RIFF") && at(8, "WEBP") -> "image/webp"
        at(0, "RIFF") && at(8, "WAVE") -> "audio/x-wav"
        at(4, "ftyp") -> when {
            at(8, "heic") || at(8, "heix") || at(8, "mif1") -> "image/heic"
            at(8, "avif") -> "image/avif"
            at(8, "M4A") -> "audio/mp4"
            at(8, "qt  ") -> "video/quicktime"
            else -> "video/mp4"
        }
        at(0, 0x1A, 0x45, 0xDF, 0xA3) -> "video/x-matroska"
        at(0, "ID3") -> "audio/mpeg"
        at(0, "OggS") -> "audio/ogg"
        at(0, "fLaC") -> "audio/flac"
        at(0, 0x50, 0x4B, 0x03, 0x04) -> "application/zip"
        at(0, 0x1F, 0x8B) -> "application/gzip"
        at(0, 0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C) -> "application/x-7z-compressed"
        at(0, "Rar!") -> "application/vnd.rar"
        at(8, ".FIT") -> "application/vnd.ant.fit"
        else -> null
    }
}

private fun looksLikeText(head: ByteArray): Boolean =
    head.isNotEmpty() && head.none { it in 0..8 || it in 14..26 || it in 28..31 }

/** Macht aus einem fremden Anzeigenamen einen einzelnen, harmlosen Dateinamen auf .gpx. */
fun safeGpxName(displayName: String?): String {
    val base = displayName.orEmpty()
        .substringAfterLast('/')
        .substringAfterLast('\\')
        // Steuer- und unsichtbare Zeichen (auch Bidi-Overrides) sowie auf FAT verbotene Zeichen.
        .replace(Regex("""[\p{Cc}\p{Cf}:*?"<>|]"""), "_")
        .replace(Regex("""\.(gpx|xml|bin|dat|txt)$""", RegexOption.IGNORE_CASE), "")
        .trim { it == '.' || it.isWhitespace() }

    var stem = base
    while (stem.toByteArray().size > MAX_NAME_BYTES) {
        // Kein Surrogatpaar zerschneiden.
        stem = stem.dropLast(if (stem.last().isLowSurrogate()) 2 else 1)
    }
    return stem.ifBlank { "track" } + ".gpx"
}
