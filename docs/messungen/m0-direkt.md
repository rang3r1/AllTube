# Direkte URLs in Media3 über DASH (#20)

Gemessen am 25.12.2026 im Emulator ohne Konto, Bild bis 720p. Je Video 90 s mit doppeltem Tempo (3 Minuten Video), Sprung 10 s vor das
Ende, zurück auf 30 s.

| Video | TV_DOWNGRADED | TV_SAMSUNG | VISIONOS |
|---|---|---|---|
| kurz | ok, 1,9 s | – | ok, 1,7 s |
| musikvideo | ok, 2,0 s | – | ok, 1,2 s |
| normal | ok, 1,4 s | ok, 1,5 s | 403 beim Spielen |
| 4k60 | ok, 1,8 s | ok, 1,4 s | 403 beim Spielen |
| hdr | ok, 2,0 s | – | 403 beim Spielen |
| lang | ok, 2,0 s | ok, 2,0 s | 403 beim Spielen |
| tonspuren | ok, 2,0 s | – | 403 beim Spielen |
| arttrack | Bot-Prüfung | – | 403 beim Spielen |
| kinder | Bot-Prüfung | ok, 1,8 s | nicht verfügbar |
| altersgrenze | Anmeldung nötig | – | Anmeldung nötig |
| exlive | Bot-Prüfung | – | 403 beim Spielen |
| beliebt | Bot-Prüfung | – | 403 beim Spielen |

„–“ heißt nicht gemessen. Die Zeit ist die Dauer bis zum laufenden Bild.

- Die TV-Clients spielten jedes Video, das YouTube ihnen ausgeliefert hat (11 von 11 Läufen). Ohne Konto verlangt YouTube nach mehreren Abfragen eine
  Bot-Prüfung.
- `VISIONOS` ist unzuverlässig: in einem Vorlauf 3 von 3, zwei Stunden später 2 von 10.
- Zwei ganze Dateien statt DASH funktionieren nicht: Offene Anfragen bleiben über 40 s ohne Daten stehen, danach reißt die Verbindung ab.

## Mit Konto

Gleicher Ablauf am selben Tag, über `TV_DOWNGRADED`: **12 von 12 bestanden**, auch Altersgrenze, Kindervideo und die vier Videos, die ohne Konto an
der Bot-Prüfung scheiterten. Start nach 1,4 bis 2,2 s.
