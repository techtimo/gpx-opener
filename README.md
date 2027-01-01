# GPX Opener

Messenger wie Signal übergeben GPX-Dateien oft als `application/octet-stream`, als XML oder ganz ohne Typ,
sodass Karten-Apps nicht angeboten werden. GPX Opener nimmt die Datei an, prüft den Inhalt und reicht
sie als `application/gpx+xml` weiter, ohne Zwischenschritt und ohne Berechtigungen.

Ist die Datei kein GPX, löscht die App ihre eigene „Immer“-Zuordnung, nennt den erkannten Typ und
zeigt passende Apps zum Öffnen.

Die App erscheint in „Öffnen mit“ und „Teilen“. Über das Launcher-Symbol öffnet sich ein
Startbildschirm. Er zeigt, ob GPX Opener auf „Immer“ steht, führt Schritt für Schritt durch die Auswahldialoge
von Android und prüft jeden Schritt. Steht eine Karten-App auf „Immer“, weist er darauf hin, damit die Auswahl
bei jeder Datei erhalten bleibt. Dasselbe prüft er für Standort-Links (`geo:`). Im Menü lassen sich ab Android 12 die Systemfarben einschalten.

## Bauen

Benötigt JDK 17+ und das Android SDK (Plattform 37).

```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
```

`assembleRelease` erzeugt ein unsigniertes APK, solange `KEYSTORE_FILE` nicht gesetzt ist.

## Veröffentlichen

Einmalig einen Schlüssel erzeugen und zusammen mit dem Passwort sicher aufbewahren. Geht er
verloren, sind keine Updates mehr möglich. Er gehört nicht ins Repository.

```
keytool -genkeypair -v -keystore gpxfix.jks -alias gpxfix -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 gpxfix.jks    # macOS: base64 -i gpxfix.jks
```

In GitHub unter Settings → Secrets and variables → Actions anlegen:

| Secret | Inhalt |
|---|---|
| `KEYSTORE_BASE64` | Ausgabe von `base64` |
| `KEYSTORE_PASSWORD` | Passwort des Keystores |
| `KEY_ALIAS` | `gpxfix` |

Ein Release entsteht, sobald eine neue Version auf `main` landet. Dafür in einem Pull Request:

1. in `app/build.gradle.kts` `versionName` und `versionCode` erhöhen
2. Versionshinweise unter `fastlane/metadata/android/de-DE/changelogs/<versionCode>.txt` anlegen
   (höchstens 500 Zeichen)

Nach dem Merge testet, baut und signiert der Workflow die App, legt den Tag an und **veröffentlicht das
Release sofort**. Tags nicht von Hand setzen. Ohne neue Version wird nur gebaut und getestet.

Ob die Voraussetzungen stimmen, prüft `.github/scripts/release-check.sh` schon im Pull Request. Das App
Bundle (`.aab`) für Google Play liegt beim Workflow-Lauf unter „Artifacts“ als `play-store-bundle`.

Texte, Grafiken und alle Angaben für die Play Console: [docs/play-store.md](docs/play-store.md)

## Datenschutz

[Datenschutzerklärung](DATENSCHUTZ.md)

## Lizenz

[MIT](LICENSE)
