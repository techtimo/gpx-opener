# GPX Fix

Messenger wie Signal übergeben GPX-Dateien oft als `application/octet-stream`, als XML oder ganz ohne Typ,
sodass Karten-Apps nicht angeboten werden. GPX Fix nimmt die Datei an, prüft den Inhalt und reicht
sie als `application/gpx+xml` weiter, ohne Zwischenschritt und ohne Berechtigungen.

Ist die Datei kein GPX, löscht die App ihre eigene „Immer“-Zuordnung, nennt den erkannten Typ und
zeigt passende Apps zum Öffnen.

Die App erscheint in „Öffnen mit“ und „Teilen“. Über das Launcher-Symbol öffnet sich ein
Startbildschirm. Er zeigt, ob GPX Fix und eine Karten-App auf „Immer“ stehen, und führt zum
Auswahldialog von Android oder zu den Einstellungen, in denen sich die Wahl zurücksetzen lässt.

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

Für jede Version `versionCode` und `versionName` in `app/build.gradle.kts` erhöhen, committen und
einen passenden Tag pushen:

```
git tag v1.0
git push origin v1.0
```

Der Workflow testet, signiert und legt das Release als Entwurf an. Veröffentlicht wird es erst von
Hand auf der Release-Seite. Das App Bundle (`.aab`) für Google Play liegt beim Workflow-Lauf unter
„Artifacts“ als `play-store-bundle`.

Texte, Grafiken und alle Angaben für die Play Console: [docs/play-store.md](docs/play-store.md)

## Datenschutz

[Datenschutzerklärung](DATENSCHUTZ.md)

## Lizenz

[MIT](LICENSE)
