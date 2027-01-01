package de.techtimo.gpxopener

const val SAMPLE_NAME = "Beispiel.gpx"

/**
 * Ohne Endung, wie in den Adressen vieler Messenger. Manche Apps melden sich nur bei Adressen auf .gpx,
 * und Android verwirft „Immer“, sobald beim Öffnen mehr Apps zur Wahl stehen als beim Festlegen.
 */
const val SAMPLE_NAME_MISLABELED = "Beispiel"

/** Kurzer Track durch München, mit dem sich die Auswahldialoge ohne eigene Datei öffnen lassen. */
const val SAMPLE_GPX = """<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1" creator="GPX Opener" xmlns="http://www.topografix.com/GPX/1/1">
  <trk>
    <name>GPX Opener Beispiel</name>
    <trkseg>
      <trkpt lat="48.1372" lon="11.5756"/>
      <trkpt lat="48.1398" lon="11.5778"/>
      <trkpt lat="48.1426" lon="11.5797"/>
      <trkpt lat="48.1459" lon="11.5858"/>
      <trkpt lat="48.1499" lon="11.5903"/>
    </trkseg>
  </trk>
</gpx>
"""
