# AllTube

YouTube-App für Android-Handys und -Tablets ab Android 8, auf Deutsch und Englisch. AllTube ist ein privates, inoffizielles Projekt und steht in keiner
Verbindung zu YouTube oder Google.

## Was die App kann

- **Start:** eigene Themen aus Suchen oder Kanälen, Lieblingskanäle mit Meldung bei neuen Videos, Weitersehen
- **Suche:** Filter für Datum, Dauer, Art und Merkmale, frei kombinierbar; Suchen lassen sich merken und anheften
- **Videoseite:** Beschreibung, Kapitel, Kommentare samt Antworten, Livechat und geschätzte Dislikes
- **Player:** Bild-in-Bild, Hintergrundton, Mini-Player, Zoom, Gesten, Überspringen markierter Abschnitte (SponsorBlock)
- **Offline:** Videos bis 1080p oder nur den Ton speichern, auch ganze Playlists
- **Sprache:** Videos, die weder deutsch noch englisch sind, laufen auf Englisch, wenn YouTube dafür Tonspur oder Untertitel anbietet
- **Mediathek und Statistik:** feste Plätze und gemeinsame Suche; die Sehzeit wird nur auf dem Gerät ausgewertet
- **Fernseher:** Videos auf dem Fernseher abspielen und vom Handy aus steuern
- **Anpassen:** Menü, Startseite und Knöpfe unter dem Video sind frei belegbar; die Hilfe in der App zeigt, wie

## Installieren

1. Die APK aus dem [neuesten Release](https://github.com/rang3r1/AllTube/releases/latest) laden und öffnen. Sie läuft auf Geräten mit 64-Bit-ARM (arm64).
2. Android fragt beim ersten Mal, ob diese Quelle Apps installieren darf.
3. Auf Wunsch mit dem YouTube-Konto anmelden, für Abos, Verlauf und Playlists.

Neue Versionen findet die App selbst und bietet sie auf der Startseite an.

## Selbst bauen

Nötig sind JDK 17 und das Android SDK.

    git clone --recurse-submodules https://github.com/rang3r1/AllTube.git
    cd AllTube
    ./gradlew :app:testDebugUnitTest :app:assembleDebug

`:app:assembleRelease` baut verkleinert für arm64 und signiert mit dem Schlüssel aus `~/.android/alltube-keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). `:app:assembleMessung` ist derselbe Bau für den Emulator, neben der normalen App.

## Entwickeln

**Live-Tests** laufen auf dem angeschlossenen Gerät gegen YouTube, die ersten drei vor jeder Veröffentlichung von Hand:

- `scripts/live.sh Vertrag VERTRAG`: Antworten von YouTube, nur lesend
- `scripts/live.sh Stoerung STOERUNG`: Verhalten bei einem YouTube-Ausfall
- `scripts/live.sh Spielprobe PROBE`: Pause und Neustart am echten Player
- `scripts/live.sh DirektMessung MESSUNG`, ebenso `SabrMessung` und `LiveMessung`: spielen Videos und messen Abbrüche

**SmartTube-Stand übernehmen:** Das macht GitHub selbst. [SmartTube-Abgleich](.github/workflows/smarttube-abgleich.yml) sucht alle sechs Stunden nach
einer neuen SmartTube-Stable, hebt beide Submodule an, testet, baut und veröffentlicht die nächste Version; scheitert etwas, legt er ein Issue an.
Am eigenen Rechner macht `scripts/smarttube-update.sh` dasselbe ohne Veröffentlichung, dafür mit Live-Test. Eigene
Änderungen an den Submodulen gibt es nicht; alles läuft über `quelle/youtube/`.

**Veröffentlichen:** `versionName` und `versionCode` in `app/build.gradle.kts` erhöhen, Release-APK bauen und als GitHub-Release mit Tag `vX.Y.Z`
hochladen. Vorabversionen („Pre-release“) bietet die App nicht an.

**Weiterlesen:** [Entwurf](docs/superpowers/specs/2026-12-25-alltube-neubau-design.md), [Entscheidungen](docs/adr), [Messungen](docs/messungen)

## Fremde Bestandteile

- [MediaServiceCore](https://github.com/yuliskov/MediaServiceCore) und [SharedModules](https://github.com/yuliskov/SharedModules) aus SmartTube sprechen
  mit YouTube, unverändert als Submodule (MIT).
- `sabr/` stammt aus [NewTube](https://github.com/aleixrodriala/newtube) (MIT, Teile Apache 2.0), siehe [Herkunft](sabr/PROVENANCE.md).

## Lizenz

AllTube steht unter der [MIT-Lizenz](LICENSE). Für die fremden Bestandteile gelten deren eigene Lizenzen.
