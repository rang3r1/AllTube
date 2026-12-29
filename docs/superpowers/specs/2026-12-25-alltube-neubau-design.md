# AllTube: Neubau als eigenständige App

Stand: 29.12.2026, Version 2.7.3 · Beschreibt die App, wie sie gebaut ist; was fehlt, steht in Abschnitt 9

## 1. Ziel

AllTube ist eine eigene Android-App für YouTube. Sie ersetzt den früheren SmartTube-Fork gleichen Namens vollständig und übernimmt nichts daraus:
keine Daten, keine Anmeldung, kein Update-Weg. Vom SmartTube-Projekt bleibt nur der Teil, der mit YouTube spricht:
`MediaServiceCore` und `SharedModules`, unverändert als Submodule. Ändert YouTube etwas und SmartTube zieht nach, heben wir zwei
Submodule an, statt einen Fork zu mergen.

**Vorgaben**
- Oberfläche klar an YouTube orientiert. Von der Medien-App kommen nur Arbeitsweise und Richtlinien, nicht das Aussehen.
- Schwerpunkte: **Informationen zum Video**, **Suche und Filter**, **anpassbares Menü wie in der Musik-App**.
- Nur YouTube, kein Katalog aus der Medien-App.

**Erfolg heißt**
- Wer YouTube kennt, findet sich ohne Erklärung zurecht.
- Jede angebotene Filterkombination wirkt wirklich.
- Eine neue SmartTube-Stable ist ohne Merge-Konflikt übernehmbar.
- Jede Funktion hat einen Eintrag in der Hilfe, jede Entscheidungslogik einen Test.

**Scheitern hieße, auch wenn es technisch läuft:** Videos starten unzuverlässiger als im früheren Fork, oder die Pflege der
Videowiedergabe kostet mehr Zeit als heute das Mergen.

**Nicht-Ziele:** Android TV (dort läuft SmartTube), Upload, Kommentare schreiben, Shorts-Player, eigene Signatur-, nsig- oder
BotGuard-Umsetzung, Statistik an Dritte.

## 2. Befund

### 2.1 Der Fork vor dem Neubau

| Messwert | Wert |
|---|---|
| Handy-Oberfläche (`stmobile`) | 19.250 Zeilen Java, größte Datei 2.744 Zeilen (`MobilePlaybackFragment`) |
| SmartTube-Kern darunter (`common`) | 46.460 Zeilen, für Fernbedienung und TV entworfen |
| Player | ExoPlayer 2.10 (Amazon-Fork) samt eigenem SABR-Modul |
| Eingriffe in fremden Code (`common`) | 17 Dateien, rund 970 neue und 550 entfernte Zeilen |
| Abgleich mit SmartTube | seit dem 15.12.2026 mit Konflikten stehen geblieben (#6, #7, #8) |

Der Fork wird nicht mehr gepflegt und bleibt auf dem Stand vom 12.12.2026 (SmartTube 32.93).

### 2.2 Was wiederverwendbar ist

| Quelle | Übernehmen |
|---|---|
| Musik-App | Einbindung der Submodule (Root-`build.gradle`), Java-Brücke zu MediaServiceCore, `Wegwahl` mit Sperren und Fehlerklassen, Gerätecode-Anmeldung, PoToken-Weg, **anpassbare Leiste mit „Mehr“ und Anheften**, Funktionskatalog für die Hilfe |
| Medien-App (nur Technik und Vorgehen) | Update in der App, Diagnose, Ablage als JSON-Zeilen |
| AllTube (Fork) | nur als Vorlage: `LoungeCast`, `TvDiscovery`, `TvMediaSession` (auf den Fernseher), Regeln für Netz-Wiederaufnahme |
| NewTube (MIT) | Modul `sabr-media3`: SABR für Media3 (Abschnitt 4.2) |

### 2.3 Das eigentliche Risiko: Video

Metadaten, Konto, Suche und Abos sind durch die Musik-App erprobt. Offen ist die Videowiedergabe:

- YouTube stellt Client für Client auf **SABR** um (Server liefert Medienstücke in einer Sitzung statt einer Datei-URL).
- MediaServiceCore fragt zuerst den Client `TV`. Der liefert SABR, und SmartTubes SABR-Player existiert nur für dessen
  ExoPlayer-2.10-Fork (seit Dezember dort Standard). Media3 kann SABR nicht von Haus aus.
- Direkte URLs gibt es noch über `TV_DOWNGRADED`, `TV_SAMSUNG` und `VISIONOS`. Die Musik-App spielt so Audio. Für `VISIONOS` ohne
  Anmeldung meldet ein NewPipe-Ableger im Dezember 403.
- NewTube hat SABR in Media3 zum Laufen gebracht, gemessen im September: über `VISIONOS` durchgehend, über `IOS`/`ANDROID_VR`
  Abbruch nach 60 s und über `TV` 403, beides **weil dort der PoToken fehlt**. MediaServiceCore erzeugt solche Token inzwischen
  (Commits vom 05. und 08.12.2026). Ob beides zusammen trägt, hat noch niemand belegt.

Der Nachweis ist erbracht: Beide Wege tragen (`docs/adr/0001-wiedergabewege.md`, `docs/messungen/`).

## 3. Ansätze

| | Ansatz | Dafür | Dagegen |
|---|---|---|---|
| **A** | **Neue App, nur `MediaServiceCore` und `SharedModules` als Submodule, Media3 + Compose** (gewählt) | Eigenständig; Updates ohne Merge; gleiche Bausteine und Tests wie die Musik-App; Hintergrundwiedergabe, Downloads und Bild-in-Bild kommen aus Media3 | SABR-Teil müssen wir selbst mitpflegen |
| B | Neue Oberfläche, darunter weiter SmartTubes `common` und dessen ExoPlayer-Fork | Bewährteste Wiedergabe, SABR-Fixes kommen mit | 46.000 Zeilen TV-Logik bleiben das Fundament; das wäre kein Neubau |
| C | NewTube forken (Handy-App auf SmartTube, MIT, Media3) | Viel ist schon da | Wieder ein Fork, nur von jemand anderem |

A ist gewählt, weil B und C das eigentliche Ziel „eigenständig“ verfehlen. Rückfall innerhalb von A, falls SABR mit Media3 nicht
trägt: SmartTubes ExoPlayer-Module hinter derselben Schnittstelle `Spieler`; die übrige App merkt davon nichts.

Damit ist die Entscheidung vom 12.12.2026 („Views behalten, keine Compose-Migration“) überholt: Ihr Grund war, mit dem Fork
mergebar zu bleiben.

## 4. Architektur

### 4.1 Aufbau

```
:app   Kotlin, Compose, Media3
  ui           Seiten, Blätter, Player-Bedienung; Steuerung hält Stapel, Listen und Aktionen
  daten        Einstellungen, Ziele, Themen, Mediathek, Verlauf, Statistik, Tipps
  quelle       Schnittstelle Videoquelle ── youtube/YtZugang ── YtBruecke.java ── MediaServiceCore (Submodul)
  wiedergabe   Spieler, Media3-Dienst, Wegwahl ── direkt (DASH, HLS) | :sabr
  offline  sprache  meldung  fernseher (Lounge, DIAL)  update
:sabr  SABR-Quelle für Media3 (aus NewTube, MIT)
```

Einstellungen liegen in SharedPreferences, Verlauf, Sehzeit und Offline-Angaben als JSON in `filesDir`.

- Zwei eigene Module. Weitere entstehen erst, wenn eine Grenze sie erzwingt.
- **Typen aus MediaServiceCore verlassen `quelle/youtube` nie.** Das ist die Bedingung für konfliktfreie Updates; ein Test prüft die Importe.
- Submodule werden nie geändert, Anpassungen kommen aus dem Root-`build.gradle`.
- Versionen wie die Musik-App: AGP 8.13.2 (AGP 9 lehnt die Submodule ab), Kotlin 2.4.21, Media3 1.11.1, compileSdk/targetSdk 36, minSdk 26.

### 4.2 Wiedergabe

Reihenfolge der Wege (`wiedergabe/Wegwahl.kt`):

1. direkte URLs über `TV_DOWNGRADED` (DASH)
2. SABR über `TV`, nur mit Konto
3. SABR über `WEB`

Livestreams laufen getrennt davon über HLS (`VISIONOS`, dann `ANDROID_VR`).

Begründung in `docs/adr/0001-wiedergabewege.md`. Scheitert ein Weg, kommt der nächste an derselben Stelle. Eine Bot-Prüfung stellt den Weg 10 Minuten
hinten an, ein Abspielfehler 2 Minuten; ganz gesperrt wird keiner. Jeder Versuch steht in der Diagnose (Weg, Ergebnis, ohne URLs und Token).

`:sabr` ist eine Kopie mit Herkunftsvermerk (NewTube-Commit, MIT und Apache 2.0). Fixes aus SmartTubes SABR-Modul übernehmen wir
von Hand, wenn ein Live-Test rot wird oder ein Fehler auftritt. LibreTubes Umsetzung steht unter GPL-3.0 und dient höchstens zum Vergleich.

### 4.3 Was „kompatibel zu SmartTube“ heißt

- Die Submodul-Stände sind immer genau die, mit denen eine SmartTube-**Stable** ausgeliefert wurde (Tag `NN.NNs`).
- **Automatisch:** `.github/workflows/smarttube-abgleich.yml` sucht alle sechs Stunden nach einer neuen Stable, hebt beide Submodule an, lässt die JVM-Tests laufen,
  baut, signiert und veröffentlicht mit erhöhter letzter Versionsstelle. Scheitert etwas, entsteht ein Issue und kein Release.
- **Ohne Live-Test:** YouTube behandelt Rechenzentren als Bots. Ein Update kann also bauen und trotzdem bei YouTube haken; dann folgt eine korrigierte Version.
  Verworfen: Live-Test am eigenen PC als Bedingung, weil dann ohne laufenden PC kein Update käme.
- **Schlüssel:** Er liegt als Secret `APP_KEYSTORE_*`/`APP_KEY_*` bei GitHub. Der Job, der fremden Code baut, sieht ihn nicht und hat kein Schreibrecht.
- **Von Hand:** Der Workflow lässt sich mit einer bestimmten Version starten, auch einer Vorabversion, ab Werk als Probe. `scripts/smarttube-update.sh` prüft am eigenen
  Anschluss zusätzlich live. Releases von Hand gibt es nur mit grünen Live-Tests.
- GitHub schaltet Zeitpläne ab, wenn im Repo 60 Tage nichts passiert; dann unter Actions wieder einschalten.
- Der Player-Teil von SmartTube ist ausdrücklich **nicht** Teil der Kompatibilität (Ansatz A).

### 4.4 Paket, Repo, Umstieg

| Punkt | Entscheidung |
|---|---|
| Paket | `de.ranger.alltube` wie die Schwester-Apps, eigener neuer Schlüssel. Die App liegt neben dem alten AllTube und verändert es nicht |
| Version | beginnt bei 2.0.0 (Verwechslung mit alten 1.x-Releases vermeiden), versionCode x·10000 + y·100 + z |
| Repo | dasselbe GitHub-Repo, Standardzweig `neubau` mit eigener Geschichte. Der Fork (früher `master`) liegt als `fork-archiv` daneben, ohne automatischen Abgleich mit SmartTube |
| Releases | auf GitHub, Tag `vX.Y.Z` ohne `+st…`; die alte App erkennt ihn nicht und bietet nichts Falsches an |
| Umstieg | neue App installieren, anmelden, alte deinstallieren. Abos, Verlauf und Playlists kommen vom Konto |

## 5. Oberfläche

YouTube gibt Aufbau, Dichte und Gesten vor; Name und Akzentfarbe (Petrol) sind eigen, das Symbol ist das vom bisherigen AllTube (weißes A auf rotem Feld). Compose mit Material 3 Expressive
(Bewegung, Formen, Ladeanzeigen); Farben nach Hintergrundbild sind eine Einstellung. Deutsch und Englisch,
hell, dunkel oder nach System, Tablet zweispaltig. Runde Chips und Knöpfe sind hier erlaubt, weil YouTube sie so zeigt; Tippflächen
bleiben ≥ 48 dp, Symbole beschriftet.

### 5.1 Start und Listen

```
 (o)(o)(o) Lieblingskanäle, Ring = neues Video >
 (Für dich)(Lieblinge)(eigenes Thema)(+) >  [Lupe]
 Weitersehen: angefangenes Video
 ┌────────────┐ Titel                      ⋮
 │ Bild  12:34│ Kanal, Aufrufe, Alter
 └━━━━────────┘                               rot = gesehen
 ...
 [Start] [Abos] [Verlauf] [Offline] [Mediathek] [Mehr]
```

### 5.2 Videoseite: alle Informationen zum Video

```
 ┌──────────────────────────────────────┐
 │                Video                 │
 └━━━━━━━━━━━━━━━●────────────────────────  Kapitel, SponsorBlock farbig
 Titel des Videos
 1,2 Mio. Aufrufe, 22.12.2026 ...mehr
 (o) Kanal  1,2 Mio. Abos  (Stern) [Glocke Abonniert v]
  Mag ich   Nicht   Offline   Merken   Teilen   Mehr      Symbol über Text, ohne Wischen
  45 Tsd.    312
 Kapitel  4 von 7                       Alle anzeigen
 [Bild 3:35] [Bild 5:31, läuft] [Bild 8:38] >
 ┌ Kommentare ──────────────────────────┐
 │ (o) Oberster Kommentar               │
 └──────────────────────────────────────┘
 Als Nächstes                 Automatisch [an]
```

**Nichts steht doppelt.** Zahlen zu Mag ich und Nicht stehen nur an den Daumen; Fernseher und Sprache nur im Bild, unter dem Video auf Wunsch über
„Knöpfe anpassen“. In die Zeile passen fünf Felder plus „Mehr“ (die Daumen brauchen zwei), Überzähliges und Abgewähltes liegt unter „Mehr“.
Beenden des Abos steckt im Menü des Abo-Knopfs.

**Beschreibung, Kapitel und Kommentare** öffnen sich unter dem Video, das weiterläuft und zu sehen bleibt; „Zurück“ schließt zuerst sie.

**Kanalseite:** Der Kopf zeigt Handle, Abos, Videozahl, zwei Zeilen Beschreibung und den ersten Link; ein Tipp öffnet alles samt Aufrufen, Beitrittsdatum und Land.
MediaServiceCore liefert das nicht. `Kanalabruf.kt` fragt YouTube dafür wie ein Browser, ohne Konto und mit zwei Anfragen; scheitert das, fehlen nur diese Zeilen.

**@-Links** löst `kanalVon` über YouTubes `navigation/resolve_url` auf; ein unbekannter Name wird als solcher gemeldet, nicht als Störung.

**Kapitel:** Die Reihe wandert mit, das laufende hat Rand und Fortschritt. „Alle anzeigen“ oder der Kapitelname im Bild öffnet die Liste mit Bild, Start und
Länge, im Vollbild rechts neben dem Video. Beim Spulen erscheint der Kapitelname, an der Grenze vibriert es; zurück zur Ausgangsstelle gezogen bricht ab.
Die Kurve der meistgesehenen Stellen lassen wir bewusst weg.

Tipp auf Titel oder Infozeile öffnet die Beschreibung:

| Block | Inhalt | Herkunft in MediaServiceCore |
|---|---|---|
| Kopf | Aufrufe, Datum | `MediaItemMetadata`, `DislikeData`, `MediaItemFormatInfo.getUploadDate` |
| Beschreibung | Links und Zeitmarken antippbar | `getDescription` |
| Kanal | Bild, Abos, Glocke, weitere Videos | `getSubscriberCount`, `getNotificationStates` |
| SponsorBlock | Abschnitte mit Art und Länge | `getSponsorSegments` |
| Technik | Auflösung, Codec, Bildrate, HDR, Tonspuren, Untertitel, Hinweis auf bezahlte Werbung | `MediaItemFormatInfo` |

Fehlt eine Angabe, fehlt ihre Zeile; es steht nie „0“ oder „unbekannt“. In Listen öffnet langes Tippen dasselbe Menü wie ⋮.

**Offline steckt dort, wo man das Video gerade hat**, nicht nur auf einer eigenen Seite:

- **Unter dem Video** steht „Offline“ direkt nach den Bewertungen, damit der Knopf ohne Schieben sichtbar ist. Ein Tipp lädt sofort in der gemerkten Qualität.
  Der Knopf ist zugleich die Anzeige: Offline → Ring mit Prozent → „Offline“ mit Haken. Ein Tipp beim Laden oder danach öffnet das Blatt.
- **Blatt „Offline speichern“** (auch per langem Tippen): 1080p, 720p, 480p oder nur Ton, jeweils mit Größe in MB; die Wahl wird gemerkt. Ist das Video schon da: Größe,
  andere Qualität, löschen.
- **⋮ an jeder Karte** hat denselben Eintrag, ein Haken am Vorschaubild zeigt Gespeichertes in Start, Suche und Vorschlägen.
- **Abspielen nimmt immer zuerst die gespeicherte Datei**, auch mit Netz.
- **Qualität wechseln:** Die alte Fassung bleibt spielbar, bis die neue fertig ist; Abbrechen führt zu ihr zurück. Solange liegen beide auf dem Gerät.
- **„Nur im WLAN laden“** gilt auch mitten im Download: Fällt das WLAN länger aus, wartet das Video und lädt beim nächsten Öffnen der App weiter.
- **Ganze Playlists:** „Alle offline speichern“, „Alle abspielen“ und „Mischen“ laden die Liste bis zum Ende nach, höchstens 5000 Videos, weil manche Mixe endlos sind.
- **Ohne Netz** zeigt Start statt eines Fehlers die gespeicherten Videos.
- **Seite „Offline“** ist ein wählbarer Menüpunkt, ab Werk in der Leiste: Laufendes oben, Belegung, Löschen.

### 5.3 Suche und Filter

```
 [<] [ Suchbegriff              x] [Filter]
 (Diese Woche x)(Über 20 Min. x)(Suche merken)(Als Thema)
 Treffer im selben Aufbau wie Start; Kanäle und Playlists eigene Zeilen
```

- **Leeres Feld:** gemerkte und letzte Suchen (zusammen löschbar). **Beim Tippen:** Vorschläge. Ein YouTube-Link im Feld öffnet sich direkt.
- **Filterblatt:** Sortierung (Relevanz, Aufrufe) · Art (Video, Kanal, Playlist) · Datum (heute, Woche, Monat, Jahr) · Dauer (unter 4, 4 bis 20,
  über 20 Min.) · Merkmale (Live, HD, 4K, HDR, Untertitel; mehrere zugleich).
- **Eigene Filter in der App**, gültig für alle Listen: gesehene Videos, Shorts und einzelne Kanäle ausblenden. Bleiben dadurch zu wenige Treffer, lädt die Liste nach,
  nach 100 Einträgen erst wieder auf Knopfdruck.
- Gesetzte Filter stehen als Chips über den Treffern und bleiben beim Ändern des Suchworts. Eine Suche samt Filtern lässt sich merken, in die Leiste heften und als Thema auf Start legen.
- Abos filtern nach Lieblingen, heute, ungesehen und live, der Verlauf nach Titel und Kanal, die Kanalseite nach neueste, beliebt, älteste und Suchwort.

**Befund:** MediaServiceCore übersetzt Filter über eine feste Tabelle mit 33 Einträgen. Jede andere Kombination, etwa „Video + dieses Jahr“,
ergibt `null` und damit **eine ungefilterte Suche ohne Hinweis**. Drei Einträge sind zudem falsch: „diese Woche“
zusammen mit Dauer und Sortierung (nach Datum, Aufrufen oder Bewertung) enthält in Wahrheit immer „über 20 Min.“ und gar keine Datumsgrenze.

**Entscheidung:** AllTube baut den Filterwert selbst (eine kleine Protobuf-Nachricht: Sortierung, Datum, Art, Dauer, Merkmale) und stellt die Suche über die
Brücke mit den vorhandenen Bausteinen von MediaServiceCore. Die Submodule bleiben unverändert. JVM-Tests prüfen den Wert gegen die korrekten
Tabelleneinträge; die Wirkung je Filter ist einmal gemessen (`docs/messungen/m0-filter.md`). Was YouTube nicht mehr beachtet,
bietet die App nicht an (`docs/adr/0002-suchfilter.md`).

### 5.4 Anpassbares Menü

Übernommen aus der Musik-App, dort mit vier Punkten:

- Unten **fünf frei wählbare Punkte plus festes „Mehr“**. „Mehr“ zeigt Angeheftetes, Konto, Einstellungen, Hilfe und was sonst nicht in der Leiste steht; Live, Gaming, News und Sport nur als Thema oder Leistenplatz, Diagnose in der Hilfe. Sechs Tippflächen sind bei 360 dp Breite
  je 60 dp breit; Beschriftungen bleiben einzeilig.
- Standard: Start, Abos, Verlauf, Offline, Mediathek. Die Suche liegt als Lupe oben rechts auf Start, Abos und Mediathek. Wählbar außerdem: Suche, Statistik, Live, Gaming, News, Sport und alles Angeheftete. Konto, Einstellungen und Hilfe stehen immer unter „Mehr“.
- **Zurück:** Nur ein Tipp auf die Leiste beginnt neu. Alles andere legt sich auf die aktuelle Seite, und Zurück führt Schritt für Schritt dorthin, mit Filter und Scrollstelle; von der Wurzel eines Leistenpunkts zum ersten Punkt, dann aus der App.
- **Anheften:** Kanäle, Playlists und gemerkte Suchen, für die Leiste und unter „Mehr“.
- Anpassen direkt an Ort und Stelle: langes Tippen auf die Leiste öffnet „Leiste anpassen“, dazu der Weg über die Einstellungen. Erst den Platz antippen, dann das Ziel; steht es schon in der Leiste, tauschen beide.
- „Zurücksetzen“ stellt den Standard her. Was nicht in der Leiste steht, bleibt unter „Mehr“ erreichbar.

Zusätzlich im selben Muster, weil YouTube dort ebenfalls Reihen zeigt:
- **Themen auf Start:** Für dich, Lieblinge, eigene Themen (Suche samt Filtern oder eine Auswahl von Kanälen, siehe [0005](../../adr/0005-kanalgruppen.md)) und die persönlichen Reihen, die YouTube dem Konto liefert. Reihenfolge frei,
  YouTubes Themen einzeln oder ganz ausblendbar. Gaming, News, Sport und Live sind ab Werk aus. Vorschläge kommen von YouTube, aus Suchen und oft gesehenen Kanälen; ausgewertet wird auf dem Gerät.
  Darüber die Lieblingskanäle (Ring = neues Video), darunter das zuletzt angefangene Video. Listen wahlweise kompakt (Standard), als Raster oder mit großen Bildern.
  Scheitert ein Bild, etwa bei kurz gestörtem Netz, lädt die App es bis zu sechsmal in rund einer Minute neu (`Bildlader.kt`); das gilt für alle Bilder.
  Die Themenknöpfe der YouTube-App selbst sind nicht erreichbar: Web- und Handyzugang lehnen die TV-Anmeldung ab.
- **Knöpfe unter dem Video:** Reihenfolge und Sichtbarkeit; Ausgeblendetes liegt unter „Mehr“.

### 5.5 Player

Der Player liegt über allem, ist keine eigene Activity und wird wie bei YouTube nach unten zum Mini-Player und wieder hoch gezogen; Wisch nach oben geht ins Vollbild,
Doppeltippen spult und jeder weitere Tipp addiert, zwei Finger zoomen bis fünffach (`ui/Gesten.kt`), langes Drücken spielt doppelt so schnell. Vergrößert verschiebt ein Finger das Bild; Helligkeit, Lautstärke und Verkleinern per Wisch gehen erst nach dem Zurückzoomen wieder.
Shorts spielen im normalen Player und lassen sich ausblenden.
Beim Verlassen der App läuft ein spielendes Video wahlweise als schwebendes Fenster, nur mit Ton oder gar nicht weiter; ein pausiertes bleibt zurück.

## 6. Funktionsumfang

**Drin:** Start mit Themen · Suche mit Vorschlägen, letzten und gemerkten Suchen und Filtern (5.3) · Videoseite mit allen Angaben (5.2) · Leiste, Themen und Videoknöpfe anpassbar (5.4) · Kanalseite mit Tabs, Sortierung, Suche · Abos,
Verlauf, Playlists, Später ansehen · Anmeldung per Code, mehrere Konten · Like, Dislike, Abo, Glocke, In Playlist speichern ·
Qualität bis 4K, Tonspur, Untertitel, Tempo · Kapitel, Vorschaubilder beim Spulen, Beschreibung mit Zeitmarken, Kommentare lesen ·
SponsorBlock, Return YouTube Dislike, DeArrow · Hintergrund, Bild-in-Bild, Mini-Player, Gesten · Weiterspielen nach Netzausfall ·
Offline bis 1080p oder nur Ton · Auf dem Fernseher abspielen samt Fernbedienung · Teilen mit Zeitmarke, YouTube-Links öffnen ·
Meldung bei neuen Uploads · Livestreams · Mediathek mit festen Plätzen (7a) · Statistik (7b) · Suche über Hilfe und Einstellungen (7) · Update in der App.

**Dazu:** Hilfe zum Ausprobieren, Diagnose, Sicherung der Einstellungen als Datei.

**Auf Wunsch dazu:** Lieblingskanäle, Livechat, Sprachregel (`docs/adr/0003-sprache.md`).

**Entfällt:** Musik (eigene App), Classic-Playerstil mit TV-Knopfreihen, TV-Einstellungen, Android unter 8.

**Nicht gebaut:** Spracheingabe in der Suche, App-Kurzbefehle, „Neu in“, Speichergrenze und automatisches Aufräumen, Playlists oder neue Folgen automatisch speichern, Kapitel offline, Offline über SABR.

## 7. Hilfe in der App

Die Hilfe zeigt zuerst, wie sich die App anpassen lässt (`ui/Hilfe.kt`):

- **Suche** über Erklärungen und Einstellungen zugleich. Schalter lassen sich im Treffer umlegen, andere Einstellungen öffnen sich an der richtigen Stelle.
- **Modell der Startseite** mit den eigenen Lieblingen, Themen, der Ansicht und der Leiste; jeder Bereich führt zum Anpassen.
- **Wünsche** in Alltagssprache als Schalter. Sie schreiben dieselben Einstellungen wie die Einstellungsseite.
- **Gesten üben** (`ui/Gestenuebung.kt`) ohne Video: Doppeltippen, Halten, Hoch- und Runterwischen, Spulen. Zoom, addierte Sprünge und das Hochziehen des Mini-Players stehen nur im Hilfetext.
- **Alles erklärt:** ein Eintrag je Funktion und Seite, aufklappbar, mit Weg dorthin.
- **Tipps auf Start** (`daten/Tipps.kt`): höchstens drei, jeder nur bis zur Antwort, höchstens einer am Tag. Keine Einführungstour.

## 7a. Mediathek

Oben bis zu vier feste Plätze (Playlist, Kanal, gemerkte Suche, Offline, Verlauf, Abos), darunter die Abschnitte in eigener Reihenfolge; Filter zeigen einen
Bereich allein, mit Sortierung und Liste oder Raster. Titelbilder aus vier Videos lädt die App nur für die festen Plätze, weil jede Playlist eine Abfrage kostet.
„Zuletzt geändert“ fehlt, weil YouTube es nicht für jede Playlist liefert; stattdessen „Zuletzt geöffnet“. Eine Lupe durchsucht Playlists, Offline, Kanäle und
Verlauf zugleich, Playlists nur nach Namen.

## 7b. Statistik

Sehzeit, Zahl der Videos, Lieblingskanal und Rangliste, Wochentage, am längsten gesehene Videos und die durch Überspringen gesparte Zeit, für 7 Tage, 30 Tage, Jahr
und Gesamt (`daten/Statistik.kt`). Gezählt wird echte Zeit, in der etwas lief, unabhängig vom Tempo, nur auf dem Gerät und nur bei eingeschaltetem Verlauf.
Wiedergabe am Fernseher zählt nicht. YouTubes Verlauf nennt keine Sehzeit, deshalb gibt es nichts aus der Zeit davor. Tageszeiten und Themenanteile fehlen bewusst.

## 8. Vorgehen

### 8.1 Vom Wunsch zum Ticket

1. **Grilling** je größerem Vorhaben: offene Entscheidungen als nummerierte Fragen mit Empfehlung. Was Code, Doku oder Messung
   beantworten, wird nicht gefragt. Das Ergebnis steht im Ticket, Architekturfragen als ADR.
2. **Tickets** als GitHub-Issues, jedes ein senkrechter Schnitt: von der Quelle bis zum Bildschirm, für sich vorführbar, in einer
   Sitzung schaffbar, mit echten GitHub-Abhängigkeiten.
3. **Umsetzung** Rot → Grün, ein Verhalten nach dem anderen. Kein Ticket „alle Modelle“ oder „alle Bildschirme“.
4. **Abschluss:** Tests grün, im Emulator durchgespielt, Hilfe-Eintrag, Commit mit `Closes #N`, Kommentar mit Testzahlen und Entscheidungen.

Ticketvorlage: Was der Nutzer danach kann · Abnahmekriterien · Tests je Naht · Hilfe-Eintrag · Blockiert durch · Nicht enthalten.

### 8.2 Tests

| Naht | Prüft | Fängt nicht |
|---|---|---|
| reine Funktionen und Zustände (Wegwahl, Filter, Themen, Leiste, Statistik, Sprache) auf der JVM | Entscheidungslogik | Oberfläche |
| `Videoquelle` mit `FakeQuelle` (`Fake.kt`) | Abläufe, Fehlerfälle | Änderungen bei YouTube |
| `Fernseher` gegen lokalen Testserver | Protokoll, Abbruch | Eigenheiten echter Geräte |
| `GrenzeTest` | keine MediaServiceCore-Typen außerhalb von `quelle/youtube` | |
| `scripts/live.sh Vertrag VERTRAG` am Gerät | Antworten von YouTube, nur lesend | Oberfläche |
| `scripts/live.sh Stoerung STOERUNG` am Gerät | Bei HTTP 500 scheitert jeder Abruf, statt leer zu wirken (`HttpWaechter`; MediaServiceCore meldet nur `null`) | halb geladene Listen |
| `scripts/live.sh Spielprobe PROBE` am Gerät | Pause beim Laden und Neustart nach dem Ende am echten Player | Oberfläche |

**Oberflächentests gibt es nicht.** Seiten werden im Emulator von Hand durchgespielt, hell, dunkel und mit großer Schrift.
Gradle und Emulator laufen nicht gleichzeitig; der Emulator wird mit den Schwesterprojekten geteilt.

## 9. Offen

| Punkt | Nächster Schritt |
|---|---|
| Wiedergabe am Fernseher ist nur gegen einen Testserver geprüft | Probe an einem echten Fernseher (#17) |
| Zoom, addierte Sprünge, Hochziehen des Mini-Players und das Nachladen von Bildern sind nur im Emulator geprüft | auf dem Handy ausprobieren |
| Tablet und TalkBack sind nicht geprüft | einmal durchspielen (#18) |
| Übersetzte Untertitel lehnt YouTube oft ab | im Alltag beobachten (`docs/adr/0003-sprache.md`) |

## 10. Risiken

| Risiko | Gegenmittel |
|---|---|
| Direkte URLs fallen ganz weg | SABR als zweiter Weg |
| SABR ändert sich, und wir ziehen es selbst nach | Live-Tests vor jedem Release von Hand; SmartTubes Commits als Vorlage; Rückfall auf dessen Player-Module |
| MediaServiceCore hängt an einer Person | Alles hinter `Videoquelle` |
| Konto: inoffizielle Clients verstoßen gegen YouTubes Bedingungen | Besteht heute schon; Zweitkonto möglich |
| Google verlangt ab 2027 registrierte Entwickler auch außerhalb des Play Store | Betrifft alle eigenen Apps, noch zu prüfen |
| YouTube ändert Filter oder Seitenaufbau | Vertragstest vor jedem Release von Hand; fehlende Angaben blenden ihre Zeile aus |
| Umfang zieht sich | Abschnitt 6 ist die Liste |

## 11. Getroffene Annahmen

| Annahme | Grund |
|---|---|
| Nur Handy und Tablet | wie heute, am Fernseher läuft SmartTube |
| Repo bleibt öffentlich, MIT | Updates laufen ohne Token; Adressen, Geräte und Namen bleiben aus der Doku |
| Git, Issues und Releases wie in den Schwesterprojekten ohne Einzelfreigabe | dort Daueranweisung |
| Architekturprüfung auf Opus | globale Regel; die Fable-Ausnahme gilt nur, wo sie ausdrücklich steht |
| Fork wird ab sofort nicht mehr gepflegt | er wird vollständig ersetzt |

## 12. Entschieden am 25.12.2026

- Neue App ohne Übernahme von Daten, Paket oder Update-Weg des alten AllTube.
- Nur YouTube. Von der Medien-App nur Richtlinien, nicht das Design.
- Musik entfällt. Lieblingskanäle mit Benachrichtigung kommen dazu. Übersetzt wird nur, was YouTube anbietet, nie auf dem Gerät.
- Design nach YouTube; Schwerpunkte Videoinformationen, Suche und Filter, anpassbares Menü wie in der Musik-App.

## Quellen

- Lokal gelesen: AllTube-Fork (`e37406a14`), zwei nicht öffentliche Schwester-Apps (Musik, Medien)
- NewTube, SABR in Media3: https://github.com/aleixrodriala/newtube (`sabr-media3/PROVENANCE.md`, `docs/mobile-port/SABR-MEDIA3-2026-09-08.md`)
- LibreTube, SABR-Fehler: https://github.com/libre-tube/LibreTube/issues/8959
- NewPipe: https://github.com/TeamNewPipe/NewPipe/issues/12248 und https://github.com/rc4dave-hub/NewPipe/pull/3
- Android, Bildtests: https://developer.android.com/training/testing/ui-tests/screenshot
- Now in Android, Teststrategie: https://github.com/android/nowinandroid/wiki/Testing-strategy-and-how-to-test
