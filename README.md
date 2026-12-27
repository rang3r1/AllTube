# AllTube 2

YouTube-App für Android-Handys und -Tablets (ab Android 8), auf Deutsch und Englisch. Eigenständig gebaut; nur der Teil, der mit YouTube
spricht, kommt unverändert von SmartTube (`MediaServiceCore`, `SharedModules` als Submodule).

**Kann:** Startseite mit eigenen Themen, Abos, Lieblingskanäle mit Benachrichtigung, Kanalseite mit Beschreibung und Links, Suche mit kombinierbaren Filtern, Videoseite mit Beschreibung, Kapiteln, Kommentaren
und Livechat, Offline-Speichern, SponsorBlock, geschätzte Dislikes, Zoom im Bild, Bild-in-Bild, Hintergrundton, Fernseher, Mediathek mit
festen Plätzen und gemeinsamer Suche, Statistik der eigenen Sehzeit (nur auf dem Gerät), frei belegbares Menü, Hilfe zum Anpassen und Üben.
Fremdsprachige Videos laufen auf Englisch, wenn YouTube eine Tonspur oder Untertitel dafür anbietet.

## Bauen

    git submodule update --init
    ./gradlew :app:testDebugUnitTest :app:assembleDebug

JDK 17. `:app:assembleRelease` baut verkleinert für arm64 und signiert mit dem Schlüssel aus `~/.android/alltube-keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). `:app:assembleMessung` ist derselbe Bau für den Emulator, neben der normalen App.

## Prüfen

- `scripts/live.sh Vertrag VERTRAG`: fragt YouTube auf dem angeschlossenen Gerät ab, nur lesend. Vor jeder Veröffentlichung.
- `scripts/live.sh Stoerung STOERUNG` und `Spielprobe PROBE`: YouTube-Ausfall und Player-Verhalten. Ebenso vor jeder Veröffentlichung.
- `scripts/live.sh DirektMessung MESSUNG`, `SabrMessung`, `LiveMessung`: spielen Videos und messen Abbrüche.

## SmartTube-Stand übernehmen

`scripts/smarttube-update.sh` hebt beide Submodule auf die neueste SmartTube-Stable und lässt die Tests laufen. Eigene Änderungen an den Submodulen
gibt es nicht; alles läuft über `quelle/youtube/`.

## Veröffentlichen

`versionName` und `versionCode` in `app/build.gradle.kts` erhöhen, Release-APK bauen, als GitHub-Release mit Tag `vX.Y.Z` hochladen. Die App findet es
dort selbst. Vorabversionen als „Pre-release“ bietet sie nicht an.

## Weiterlesen

[Entwurf](docs/superpowers/specs/2026-12-25-alltube-neubau-design.md), [Entscheidungen](docs/adr), [Messungen](docs/messungen)
