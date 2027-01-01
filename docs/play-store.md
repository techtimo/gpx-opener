# GPX Fix im Play Store

Texte und Grafiken liegen in [`fastlane/metadata/android/de-DE`](../fastlane/metadata/android/de-DE).

## 1. App anlegen

| Feld | Angabe |
|---|---|
| App-Name | GPX Fix |
| Standardsprache | Deutsch (de-DE) |
| App oder Spiel | App |
| Kostenlos oder kostenpflichtig | Kostenlos (später nicht mehr änderbar) |

## 2. Signatur: vor dem ersten Bundle

In den Einstellungen zur App-Signatur „eigener Schlüssel aus Java-Keystore“ wählen und den
`gpxfix`-Schlüssel mit dem dort angebotenen PEPK-Werkzeug hochladen. Sonst erzeugt Google einen anderen
Schlüssel, und die APK von GitHub und die Version aus Play lassen sich nicht gegenseitig aktualisieren.

## 3. App-Inhalte

| Formular | Angabe |
|---|---|
| Datenschutzerklärung | `https://github.com/techtimo/gpx-opener/blob/main/DATENSCHUTZ.md` |
| App-Zugriff | Alle Funktionen sind ohne Zugangsdaten verfügbar |
| Werbung | Nein |
| Werbe-ID | Nein |
| Altersfreigabe | Kategorie für sonstige Apps/Dienstprogramme, alle Inhaltsfragen „Nein“ |
| Zielgruppe | Ab 13 Jahren; jüngere Gruppen lösen die Familienrichtlinien aus |
| Datensicherheit | Keine Daten erhoben, keine Daten geteilt |
| Behörden-App, Finanzfunktionen, Gesundheit | Jeweils Nein beziehungsweise keine |

Zur Datensicherheit: Die App hat keinen Internetzugriff. Dateien werden nur auf dem Gerät verarbeitet und
nur auf Wunsch des Nutzers an eine andere App übergeben.

## 4. Store-Eintrag

| Feld | Quelle |
|---|---|
| Kurzbeschreibung | `short_description.txt` |
| Vollständige Beschreibung | `full_description.txt` |
| Symbol, 512 × 512 | `images/icon.png` |
| Vorstellungsgrafik, 1024 × 500 | `images/featureGraphic.png` |
| Kategorie | Tools |
| Kontakt | Eigene E-Mail-Adresse, wird öffentlich angezeigt |

Die App gibt es nur auf Deutsch, daher zunächst Deutschland, Österreich und die Schweiz auswählen.

**Screenshots** (mindestens zwei) fehlen noch und müssen vom Gerät kommen:

1. Startbildschirm, solange Android noch fragt
2. Startbildschirm, nachdem eine Karten-App auf „Immer“ steht
3. Hinweis „Das ist keine GPX-Datei“, etwa nach dem Teilen einer Datei mit unbekanntem Typ

## 5. Geschlossener Test

Private Entwicklerkonten, die nach dem 13. November 2023 angelegt wurden, brauchen mindestens 12 Tester,
die 14 Tage am Stück angemeldet sind. Besser 15 bis 20 einladen. Einladung zum Anpassen:

> Hallo! Ich bringe meine kleine App GPX Fix in den Play Store und brauche dafür Android-Tester. Sie
> öffnet GPX-Dateien aus Messengern direkt in der Karten-App.
>
> 1. Schick mir die E-Mail-Adresse deines Google-Kontos im Play Store.
> 2. Öffne danach diesen Link, nimm am Test teil und installiere die App: [LINK]
> 3. Bleib bitte mindestens 14 Tage angemeldet und öffne ab und zu einen Track damit.
>
> Schreib mir kurz, was gut klappt und was nicht. Danke!

Rückmeldungen und daraus entstandene Änderungen mitschreiben: Google fragt beim Antrag auf
Produktionszugriff danach.

## 6. Produktion

Produktionszugriff beantragen, Release anlegen, `.aab` hochladen, Text aus `changelogs/` übernehmen und
zur Prüfung einreichen. Für jeden weiteren Upload `versionCode` erhöhen und
`changelogs/<versionCode>.txt` anlegen.
