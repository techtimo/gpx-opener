# GPX Fix

Messenger wie Signal übergeben GPX-Dateien oft als `application/octet-stream`, als XML oder ganz ohne Typ,
sodass Karten-Apps nicht angeboten werden. GPX Fix nimmt die Datei an, prüft den Inhalt und reicht
sie als `application/gpx+xml` weiter, ohne eigene Oberfläche und ohne Berechtigungen.

Ist die Datei kein GPX, löscht die App ihre eigene „Immer“-Zuordnung, nennt den erkannten Typ und
zeigt passende Apps zum Öffnen.

Die App hat kein Launcher-Symbol. Sie erscheint nur in „Öffnen mit“ und „Teilen“.

## Bauen

Benötigt JDK 17+ und das Android SDK (Plattform 37).

```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
```

`assembleRelease` erzeugt ein unsigniertes APK.
