package de.techtimo.gpxopener

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser

class FileInspectorTest {

    private val gpx = """<gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"></gpx>"""

    private fun root(bytes: ByteArray) = rootElement(bytes, KXmlParser())
    private fun root(text: String) = root(text.toByteArray())

    private fun mime(head: ByteArray, name: String? = null): String = detectMime(head, root(head), name) {
        mapOf("pdf" to "application/pdf", "csv" to "text/csv", "docx" to "application/docx")[it]
    }

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test fun plainGpx() = assertEquals("gpx", root(gpx))

    @Test fun sampleIsGpx() = assertEquals("gpx", root(SAMPLE_GPX))

    @Test fun declarationCommentsAndDoctype() = assertEquals(
        "gpx",
        root("""<?xml version="1.0" encoding="UTF-8"?><!-- <kml> --><!DOCTYPE gpx>
            <?pi x?><!-- b -->$gpx"""),
    )

    @Test fun utf8Bom() = assertEquals("gpx", root("\uFEFF<?xml version=\"1.0\"?>$gpx"))

    @Test fun utf16() {
        val text = "<?xml version=\"1.0\" encoding=\"UTF-16\"?>$gpx"
        assertEquals("gpx", root("\uFEFF$text".toByteArray(Charsets.UTF_16LE)))
        assertEquals("gpx", root("\uFEFF$text".toByteArray(Charsets.UTF_16BE)))
        assertEquals("gpx", root(text.toByteArray(Charsets.UTF_16LE)))
        assertEquals("gpx", root(text.toByteArray(Charsets.UTF_16BE)))
    }

    @Test fun namespacePrefix() {
        assertEquals("gpx", root("""<g:gpx xmlns:g="http://www.topografix.com/GPX/1/1"/>"""))
        assertEquals("gpx", root("<g:gpx/>"))
    }

    @Test fun truncatedAfterRoot() = assertEquals("gpx", root("<gpx version=\"1.1\"><trk><trkpt lat=\"4"))

    @Test fun notGpx() {
        assertEquals("kml", root("<kml><gpx/></kml>"))
        assertNull(root("Text mit <gpx> darin"))
        assertNull(root(""))
        assertNull(root(ByteArray(1000) { it.toByte() }))
    }

    @Test fun contentBeatsExtension() {
        assertEquals("application/pdf", mime("%PDF-1.7".toByteArray(), "tour.gpx"))
        assertEquals("image/jpeg", mime(bytes(0xFF, 0xD8, 0xFF, 0xE0), "tour.pdf"))
        assertEquals("application/vnd.google-earth.kml+xml", mime("<kml/>".toByteArray(), "tour.gpx"))
    }

    @Test fun extensionAndTextFallback() {
        assertEquals("text/csv", mime("a,b".toByteArray(), "x.CSV"))
        assertEquals("text/plain", mime("hallo".toByteArray(), "x.gpx"))
        assertEquals("text/xml", mime("<foo/>".toByteArray(), "x"))
        assertEquals(UNKNOWN_MIME, mime(bytes(0, 1, 2, 3)))
        assertEquals(UNKNOWN_MIME, mime(ByteArray(0)))
    }

    @Test fun zipContainers() {
        val zip = bytes(0x50, 0x4B, 3, 4)
        assertEquals("application/zip", mime(zip, "x.gpx"))
        assertEquals("application/docx", mime(zip, "x.docx"))
        assertEquals("application/vnd.google-earth.kmz", mime(zip, "x.kmz"))
    }

    @Test fun names() {
        assertEquals("Tour.gpx", safeGpxName("Tour.gpx"))
        assertEquals("Tour.gpx", safeGpxName("Tour.GPX"))
        assertEquals("Tour.gpx", safeGpxName("Tour.xml"))
        assertEquals("Tour 3.5.gpx", safeGpxName("Tour 3.5"))
        assertEquals("evil.gpx", safeGpxName("../../databases/evil"))
        assertEquals("evil.gpx", safeGpxName("..\\evil.gpx"))
        assertEquals("track.gpx", safeGpxName(".."))
        assertEquals("track.gpx", safeGpxName("a/"))
        assertEquals("track.gpx", safeGpxName(null))
        assertEquals("a_b.gpx", safeGpxName("a\u0000b"))
        assertEquals("a_xpg.gpx", safeGpxName("a\u202Expg"))
    }

    @Test fun longNamesFitTheFileSystem() {
        val name = safeGpxName("🚴".repeat(200))
        assertTrue(name.toByteArray().size <= 255)
        assertEquals(name, String(name.toByteArray()))
    }
}
