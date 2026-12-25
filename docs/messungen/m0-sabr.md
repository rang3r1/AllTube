# SABR in Media3 (#21)

Gemessen am 25.12.2026 im Emulator, Bild bis 720p, Ablauf wie in `m0-direkt.md`. Zahl = Dauer bis zum laufenden Bild.

| Video | TV, mit Konto | WEB |
|---|---|---|
| kurz | ok, 1,9 s | ok, 2,1 s |
| musikvideo | ok, 1,8 s | ok, 6,9 s |
| normal | ok, 2,4 s | ok, 2,1 s |
| 4k60 | ok, 2,0 s | ok, 2,1 s |
| hdr | ok, 2,0 s | ok, 7,1 s |
| lang | ok, 2,0 s | ok, 6,3 s |
| tonspuren | ok, 1,4 s | ok, 6,7 s |
| arttrack | ok, 2,0 s | ok, 6,3 s |
| kinder | ok, 2,0 s | ok, 7,1 s |
| altersgrenze | ok, 2,0 s | Anmeldung nötig |
| exlive | ok, 2,0 s | ok, 1,5 s |
| beliebt | ok, 2,0 s | ok, 7,1 s |

- `TV` mit Konto: 12 von 12. Ohne Konto verlangt YouTube dort eine Bot-Prüfung.
- `WEB`: 11 von 12, die ersten fünf Videos vor, die übrigen nach der Anmeldung in der App. Der Start dauert oft 6 bis 7 s, die Ursache ist offen.
- **Das PoToken war nicht nötig:** 4k60 und exlive liefen über TV und WEB auch ohne, normal über WEB ebenso. Es bleibt eingebaut, weil YouTube
  die Pflicht serverseitig einschalten kann.

## 4K

Emulator, doppeltes Tempo, nach der Korrektur für Umleitungen und Antworten über 32 MB:

| Video | SABR TV | SABR WEB | TV_DOWNGRADED direkt |
|---|---|---|---|
| 4k60 | ok | ok | – |
| normal | ok | ok | – |
| hdr | zu langsam, bei normalem Tempo ok | zu langsam | zu langsam |

Beim HDR-Video kommt auch der direkte Weg im Emulator nicht mit, es liegt also nicht an SABR. Vor der Korrektur scheiterte SABR über WEB auf einem
Pixel 7 bei allen drei Videos (`response_limit`, `server_redirect`), direkt lief das HDR-Video dort in 4K mit doppeltem Tempo. Nach der Korrektur
auf dem Handy noch nicht gemessen.

Ungeprüft: langsame Verbindungen. Eine Antwort, die länger als 20 s lädt, beendet die Wiedergabe derzeit mit einem Fehler.
