# AllTube 2: Neubau als eigenständige App

Stand: 25.12.2026 (zweite Fassung nach Rückmeldung) · Status: freigegeben am 25.12.2026 · Noch kein Code

## 1. Ziel

AllTube wird eine neue, eigene Android-App für YouTube. Sie ersetzt das bisherige AllTube vollständig und übernimmt nichts daraus:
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
- Jede Funktion hat Tests und einen Eintrag in der Hilfe.

**Scheitern hieße, auch wenn es technisch läuft:** Videos starten unzuverlässiger als im heutigen AllTube, oder die Pflege der
Videowiedergabe kostet mehr Zeit als heute das Mergen.

**Nicht-Ziele:** Android TV (dort läuft SmartTube), Upload, Kommentare schreiben, Shorts-Player, eigene Signatur-, nsig- oder
BotGuard-Umsetzung, Statistik an Dritte.

## 2. Befund

### 2.1 Der Fork heute

| Messwert | Wert |
|---|---|
| Handy-Oberfläche (`stmobile`) | 19.250 Zeilen Java, größte Datei 2.744 Zeilen (`MobilePlaybackFragment`) |
| SmartTube-Kern darunter (`common`) | 46.460 Zeilen, für Fernbedienung und TV entworfen |
| Player | ExoPlayer 2.10 (Amazon-Fork) samt eigenem SABR-Modul |
| Eingriffe in fremden Code (`common`) | 17 Dateien, rund 970 neue und 550 entfernte Zeilen |
| Offene Sync-Issues | #6, #7, #8: seit dem 15.12. kommt kein SmartTube-Update mehr automatisch an |

Der Fork wird nicht mehr gepflegt. Bis die neue App ihn ablöst, bleibt er auf dem Stand vom 12.12.2026 (SmartTube 32.93).

### 2.2 Was wiederverwendbar ist

| Quelle | Übernehmen |
|---|---|
| Musik-App | Einbindung der Submodule (Root-`build.gradle`), Java-Brücke zu MediaServiceCore, `Wegwahl` mit Sperren und Fehlerklassen, Gerätecode-Anmeldung, PoToken-Weg, **anpassbare Leiste mit „Mehr“ und Anheften**, Funktionskatalog für die Hilfe, `emulator-test.sh`, `release.sh` |
| Medien-App (nur Technik und Vorgehen) | Oberflächentests auf der JVM (Robolectric + Roborazzi), `tore.sh`, Update in der App, Diagnose, Ablage als JSON-Zeilen mit Migrationstests |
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

Deshalb beginnt der Bau mit einem Nachweis und einem Abbruchkriterium (M0), nicht mit der Oberfläche.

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
  start  suche  abos  kanal  playlist  video  mediathek  offline  fernseher  einstellungen  hilfe  update
      │ ViewModels kennen nur die Schnittstellen
      ├── Videoquelle ── YouTubeVideoquelle ── YtBruecke.java ── MediaServiceCore (Submodul)
      ├── Spieler ────── Media3-Dienst ── Wegwahl ── direkt (DASH) | :sabr
      ├── Fernseher ──── Lounge/DIAL (aus dem Fork)
      └── Ablage ─────── JSON-Zeilen in filesDir
:sabr  SABR-Quelle für Media3 (aus NewTube, MIT)
```

- Zwei eigene Module. Weitere entstehen erst, wenn eine Grenze sie erzwingt.
- **Typen aus MediaServiceCore verlassen `quelle/youtube` nie.** Das ist die Bedingung für konfliktfreie Updates; ein Test prüft die Importe.
- Submodule werden nie geändert, Anpassungen kommen aus dem Root-`build.gradle`.
- Versionen wie die Musik-App: AGP 8.13.2 (AGP 9 lehnt die Submodule ab), Kotlin 2.4.21, Media3 1.11.1, compileSdk/targetSdk 36, minSdk 26.

### 4.2 Wiedergabe

Reihenfolge der Wege, jeweils mit Sperrzeit und Fehlerklassen nach dem Muster der `Wegwahl` aus der Musik-App:

1. direkte URLs über `TV_DOWNGRADED` (DASH)
2. SABR über `TV`, nur mit Konto
3. SABR über `WEB`
4. HLS (Livestreams)

Gemessen in M0, Begründung in `docs/adr/0001-wiedergabewege.md`. Codes: 403 mit abgelaufener URL löst auf demselben Weg neu auf; 403 mit frischer URL sperrt den
Weg; „Titel nicht verfügbar“ sperrt keinen Weg. Jeder Versuch steht in der Diagnose (Weg, Grund, Code, ohne URLs und Token).

`:sabr` ist eine Kopie mit Herkunftsvermerk (NewTube-Commit, MIT und Apache 2.0). Fixes aus SmartTubes SABR-Modul übernehmen wir
von Hand, wenn ein Live-Test rot wird oder ein Fehler auftritt. LibreTubes Umsetzung steht unter GPL-3.0 und dient höchstens zum Vergleich.

### 4.3 Was „kompatibel zu SmartTube“ heißt

- Die Submodul-Stände sind immer genau die, mit denen eine SmartTube-**Stable** ausgeliefert wurde (Tag `NN.NNs`).
- `scripts/smarttube-update.sh` hebt beide Submodule auf die neueste Stable und führt JVM-Tests und Vertragstest aus. Es läuft am eigenen Anschluss,
  weil YouTube Rechenzentren als Bots behandelt. Es gibt kein Release ohne grüne Live-Tests.
- Der Player-Teil von SmartTube ist ausdrücklich **nicht** Teil der Kompatibilität (Ansatz A).

### 4.4 Paket, Repo, Umstieg

| Punkt | Entscheidung |
|---|---|
| Paket | `de.ranger.alltube` wie die Schwester-Apps, eigener neuer Schlüssel. Die App liegt neben dem alten AllTube und verändert es nicht |
| Version | beginnt bei 2.0.0 (Verwechslung mit alten 1.x-Releases vermeiden), versionCode x·10000 + y·100 + z; Testfassungen 2.0.0-beta.N |
| Repo | dasselbe GitHub-Repo, neuer Zweig mit eigener Geschichte; mit dem ersten Release Standardzweig, der Fork bleibt als `fork-archiv`. Der alte Sync-Workflow endet damit |
| Releases | Tag `v2.0.0` ohne `+st…`; die alte App erkennt ihn nicht und bietet nichts Falsches an |
| Umstieg | neue App installieren, anmelden, alte deinstallieren. Abos, Verlauf und Playlists kommen vom Konto |

## 5. Oberfläche

YouTube gibt Aufbau, Dichte und Gesten vor; Name und Akzentfarbe (Petrol) sind eigen, das Symbol ist das vom bisherigen AllTube (weißes A auf rotem Feld). Compose mit Material 3 Expressive
(Bewegung, Formen, Ladeanzeigen); Farben nach Hintergrundbild kommen später als Einstellung. Deutsch und Englisch,
hell, dunkel oder nach System, Tablet zweispaltig. Runde Chips und Knöpfe sind hier erlaubt, weil YouTube sie so zeigt; Tippflächen
bleiben ≥ 48 dp, Symbole beschriftet.

### 5.1 Start und Listen

```
 AllTube            [TV] [Glocke] [Suche]
 (Für dich)(Gaming)(Live)(News)(Sport) >
 ┌──────────────────────────────────────┐
 │              Vorschaubild       12:34│
 └━━━━━━━━━━──────────────────────────────  rot = gesehen
 (o) Titel, höchstens zwei Zeilen       ⋮
     Kanal · 1,2 Mio. Aufrufe · vor 3 Tagen
 ...
 [Start] [Abos] [Suche] [Verlauf] [Mediathek] [Mehr]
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
 Als Nächstes  (Alle)(Von diesem Kanal)
```

**Nichts steht doppelt.** Zahlen zu Mag ich und Nicht stehen nur an den Daumen; Fernseher und Sprache nur im Bild, unter dem Video auf Wunsch über
„Knöpfe anpassen“. In die Zeile passen fünf Felder plus „Mehr“ (die Daumen brauchen zwei), Überzähliges und Abgewähltes liegt unter „Mehr“.
Beenden des Abos steckt im Menü des Abo-Knopfs.

**Beschreibung, Kapitel und Kommentare** öffnen sich unter dem Video, das weiterläuft und zu sehen bleibt; „Zurück“ schließt zuerst sie.

**Kapitel:** Die Reihe wandert mit, das laufende hat Rand und Fortschritt. „Alle anzeigen“ oder der Kapitelname im Bild öffnet die Liste mit Bild, Start und
Länge, im Vollbild rechts neben dem Video. Beim Spulen erscheint der Kapitelname, an der Grenze vibriert es; zurück zur Ausgangsstelle gezogen bricht ab.
Die Kurve der meistgesehenen Stellen lassen wir bewusst weg.

Tipp auf Titel oder Infozeile öffnet die Beschreibung:

| Block | Inhalt | Herkunft in MediaServiceCore |
|---|---|---|
| Kopf | Aufrufe, Datum | `MediaItemMetadata`, `DislikeData`, `MediaItemFormatInfo.getUploadDate` |
| Beschreibung | Links, #Themen, @Kanäle und Zeitmarken antippbar | `getDescription` |
| Kanal | Bild, Abos, Glocke, weitere Videos | `getSubscriberCount`, `getNotificationStates` |
| SponsorBlock | Abschnitte mit Art und Länge | `getSponsorSegments` |
| Technik | Auflösung, Codec, Bildrate, HDR, Tonspuren, Untertitel, Hinweis auf bezahlte Werbung | `MediaItemFormatInfo` |

Fehlt eine Angabe, fehlt ihre Zeile; es steht nie „0“ oder „unbekannt“. In Listen zeigt langes Tippen dieselben Angaben als Vorschau, ohne
das Video zu starten.

**Offline steckt dort, wo man das Video gerade hat**, nicht nur auf einer eigenen Seite:

- **Unter dem Video** steht „Offline“ direkt nach den Bewertungen, damit der Knopf ohne Schieben sichtbar ist. Ein Tipp lädt sofort in der gemerkten Qualität.
  Der Knopf ist zugleich die Anzeige: Offline → Ring mit Prozent → „Offline“ mit Haken. Ein Tipp beim Laden oder danach öffnet das Blatt.
- **Blatt „Offline speichern“** (auch per langem Tippen): 1080p, 720p, 480p oder nur Ton, jeweils mit Größe in MB; die Wahl wird gemerkt. Ist das Video schon da: Größe,
  andere Qualität, löschen.
- **⋮ an jeder Karte** hat denselben Eintrag, ein Haken am Vorschaubild zeigt Gespeichertes in Start, Suche und Vorschlägen.
- **Abspielen nimmt immer zuerst die gespeicherte Datei**, auch mit Netz.
- **Ohne Netz** zeigt Start statt eines Fehlers die gespeicherten Videos.
- **Seite „Offline“** ist ein wählbarer Menüpunkt, in der ersten Version ab Werk in der Leiste: Laufendes oben, Belegung, Löschen.

### 5.3 Suche und Filter

```
 [<] [ Suchbegriff              x] [Mikro]
 (Filter 2)(Videos)(Kanäle)(Playlists)(Diese Woche x)(Über 20 Min. x) >
 Treffer im selben Aufbau wie Start; Kanäle und Playlists eigene Zeilen
```

- **Leeres Feld:** letzte Suchen (einzeln entfernbar) und gemerkte Suchen. **Beim Tippen:** Vorschläge, Pfeil übernimmt den Text.
- **Filterblatt:** Sortierung (Relevanz, Aufrufe) · Art (Video, Kanal, Playlist) · Datum (heute, Woche, Monat, Jahr) · Dauer (unter 4, 4 bis 20,
  über 20 Min.) · Merkmale (Live, HD, 4K, HDR, Untertitel; mehrere zugleich).
- **Eigene Filter in der App:** gesehene Videos ausblenden, Shorts ausblenden, Kanal ausblenden. Bleiben dadurch zu wenige Treffer, lädt die Liste nach
  (höchstens drei Seiten) und nennt die Zahl der ausgeblendeten.
- Gesetzte Filter stehen als Chips über den Treffern und bleiben beim Ändern des Suchworts. Eine Suche samt Filtern lässt sich merken und in die Leiste heften.
- Dieselben Chips gelten, wo die Daten es hergeben: Abos (Heute, Ungesehen, Live), Verlauf (Suche), Kanalseite (Neueste, Beliebt, Älteste, Suche im Kanal).

**Befund:** MediaServiceCore übersetzt Filter über eine feste Tabelle mit 33 Einträgen. Jede andere Kombination, etwa „Video + dieses Jahr“,
ergibt `null` und damit **eine ungefilterte Suche ohne Hinweis**. Drei Einträge sind zudem falsch: „diese Woche“
zusammen mit Dauer und Sortierung (nach Datum, Aufrufen oder Bewertung) enthält in Wahrheit immer „über 20 Min.“ und gar keine Datumsgrenze.

**Entscheidung:** AllTube baut den Filterwert selbst (eine kleine Protobuf-Nachricht: Sortierung, Datum, Art, Dauer, Merkmale) und stellt die Suche über die
Brücke mit den vorhandenen Bausteinen von MediaServiceCore. Die Submodule bleiben unverändert. Prüfung: JVM-Tests gegen die korrekten
Tabelleneinträge und ein Live-Test, der je Filter das Ergebnis kontrolliert (Dauer, Alter, Art der Treffer). Was YouTube nicht mehr beachtet,
bietet die App nicht an (`docs/adr/0002-suchfilter.md`).

### 5.4 Anpassbares Menü

Übernommen aus der Musik-App, dort mit vier Punkten:

- Unten **fünf frei wählbare Punkte plus festes „Mehr“**. „Mehr“ zeigt Angeheftetes, Konto, Einstellungen, Hilfe und was sonst nicht in der Leiste steht; Live, Gaming, News und Sport nur als Thema oder Leistenplatz, Diagnose in der Hilfe. Sechs Tippflächen sind bei 360 dp Breite
  je 60 dp breit; Beschriftungen bleiben einzeilig, ein Bildtest prüft 360 dp mit großer Schrift.
- Standard: Start, Abos, Verlauf, Offline, Mediathek. Die Suche liegt als Lupe oben rechts auf Start, Abos und Mediathek. Wählbar außerdem: Suche, Live, Gaming, News, Sport, Konto, Einstellungen, Hilfe.
- **Zurück:** Nur ein Tipp auf die Leiste beginnt neu. Alles andere legt sich auf die aktuelle Seite, und Zurück führt Schritt für Schritt dorthin, mit Filter und Scrollstelle; von der Wurzel eines Leistenpunkts zum ersten Punkt, dann aus der App.
- **Anheften:** Kanäle, Playlists und gemerkte Suchen, für die Leiste und als App-Kurzbefehl.
- Anpassen direkt an Ort und Stelle: langes Tippen auf die Leiste öffnet „Leiste anpassen“, dazu der Weg über die Einstellungen. Ordnen per Ziehen und per Knopf (TalkBack).
- „Zurücksetzen“ stellt den Standard her. Start und Einstellungen bleiben immer erreichbar, notfalls unter „Mehr“.

Zusätzlich im selben Muster, weil YouTube dort ebenfalls Reihen zeigt:
- **Themen auf Start:** Für dich, Lieblinge, eigene Themen (Suche samt Filtern oder eine Auswahl von Kanälen, siehe [0005](../../adr/0005-kanalgruppen.md)) und die persönlichen Reihen, die YouTube dem Konto liefert. Reihenfolge frei,
  YouTubes Themen einzeln oder ganz ausblendbar. Gaming, News, Sport und Live sind ab Werk aus. Vorschläge kommen von YouTube, aus Suchen und oft gesehenen Kanälen; ausgewertet wird auf dem Gerät.
  Darüber die Lieblingskanäle (Ring = neues Video), darunter das zuletzt angefangene Video. Listen wahlweise kompakt (Standard), als Raster oder mit großen Bildern.
  Die Themenknöpfe der YouTube-App selbst sind nicht erreichbar: Web- und Handyzugang lehnen die TV-Anmeldung ab.
- **Knöpfe unter dem Video:** Reihenfolge und Sichtbarkeit; Ausgeblendetes liegt unter „Mehr“.

Alle drei nutzen einen Baustein „Reihe anpassen“ und eine gemeinsame Speicherform.

### 5.5 Player

Der Player liegt über allem, ist keine eigene Activity und wird wie bei YouTube nach unten zum Mini-Player gezogen; Wisch nach oben geht ins Vollbild,
Doppeltippen spult, langes Drücken spielt doppelt so schnell. Shorts sind ausgeblendet (abschaltbar) und spielen sonst im normalen Player.

Der Entwurf wird in M1 als gerenderte Bilder von Start, Suche und Videoseite in hell und dunkel vorgelegt.

## 6. Funktionsumfang 2.0

**Drin:** Start mit Themen · Suche mit Vorschlägen, Sprache, Verlauf, gemerkten Suchen und Filtern (5.3) · Videoseite mit allen Angaben (5.2) · Leiste, Themen und Videoknöpfe anpassbar (5.4) · Kanalseite mit Tabs, Sortierung, Suche · Abos,
Verlauf, Playlists, Später ansehen · Anmeldung per Code, mehrere Konten · Like, Dislike, Abo, Glocke, In Playlist speichern ·
Qualität bis 4K, Tonspur, Untertitel, Tempo · Kapitel, Vorschaubilder beim Spulen, Beschreibung mit Zeitmarken, Kommentare lesen ·
SponsorBlock, Return YouTube Dislike, DeArrow · Hintergrund, Bild-in-Bild, Mini-Player, Gesten · Weiterspielen nach Netzausfall ·
Offline bis 1080p oder nur Ton · Auf dem Fernseher abspielen samt Fernbedienung · Teilen mit Zeitmarke, YouTube-Links öffnen ·
Meldung bei neuen Uploads · Livestreams · Einstellungen mit Suche · Update in der App.

**Dazu:** Hilfe zum Ausprobieren, Diagnose, Sicherung der Einstellungen als Datei.

**Auf Wunsch dazu:** Lieblingskanäle, Livechat, Sprachregel (`docs/adr/0003-sprache.md`).

**Entfällt:** Musik (eigene App), Classic-Playerstil mit TV-Knopfreihen, TV-Einstellungen, Android unter 8.

**Nach 2.0:** Speichergrenze und automatisches Aufräumen, Offline über SABR.

## 7. Hilfe in der App

Die Hilfe zeigt zuerst, wie sich die App anpassen lässt (`ui/Hilfe.kt`):

- **Suche** über Erklärungen und Einstellungen zugleich. Schalter lassen sich im Treffer umlegen, andere Einstellungen öffnen sich an der richtigen Stelle.
- **Modell der Startseite** mit den eigenen Lieblingen, Themen, der Ansicht und der Leiste; jeder Bereich führt zum Anpassen.
- **Wünsche** in Alltagssprache als Schalter. Sie schreiben dieselben Einstellungen wie die Einstellungsseite.
- **Gesten üben** (`ui/Gestenuebung.kt`) mit denselben Schwellen wie im Player, ohne Video.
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

1. **Grilling** je Meilenstein: offene Entscheidungen als nummerierte Fragen mit Empfehlung. Was Code, Doku oder Messung
   beantworten, wird nicht gefragt. Das Ergebnis steht im Meilenstein-Issue, Architekturfragen als ADR.
2. **Tickets** als GitHub-Issues, jedes ein senkrechter Schnitt: von der Quelle bis zum Bildschirm, für sich vorführbar, in einer
   Sitzung schaffbar, mit echten GitHub-Abhängigkeiten.
3. **Umsetzung** Rot → Grün, ein Verhalten nach dem anderen. Kein Ticket „alle Modelle“ oder „alle Bildschirme“.
4. **Abschluss:** Tor grün, Hilfe-Eintrag, Commit mit `Closes #N`, Kommentar mit Testzahlen und Entscheidungen.

Ticketvorlage: Was der Nutzer danach kann · Abnahmekriterien · Tests je Naht · Hilfe-Eintrag · Blockiert durch · Nicht enthalten.

### 8.2 Testnähte

| Naht | Fängt | Fängt nicht |
|---|---|---|
| `Videoquelle` mit `FakeVideoquelle` | Abläufe, Fehler- und Leerzustände | Änderungen bei YouTube |
| `YtBruecke` gegen aufgezeichnete Antworten | Umwandlung, fehlende Felder | neue Antwortformate |
| `Spieler` mit `FakeSpieler` | Bedienung, Warteschlange, SponsorBlock-Sprünge | Decoder, Dienst |
| `Fernseher` gegen lokalen Testserver | Protokoll, Abbruch | Eigenheiten echter Geräte |
| reine Funktionen (Wegwahl, Formatwahl, Netzregeln) | Entscheidungslogik | – |

Getestet wird Verhalten an diesen Nähten, nicht der innere Aufbau.

### 8.3 Tore

Oberflächen laufen auf der JVM (Robolectric + Compose-Test + Roborazzi-Bilder); in der Medien-App dauert das warm 7 bis 20 s statt
Minuten im Emulator. Der Emulator bleibt für das, was echtes Android braucht.

| Cluster | Inhalt | Ticket | Meilenstein | Release |
|---|---|---|---|---|
| `logik` | reine JVM-Tests | ja | ja | ja |
| `oberflaeche` | ein Bild je Zustand (Laden, Inhalt, leer, Fehler, ohne Netz), Bedienabläufe; hell, große Schrift und Tablet nur für die Hauptseiten | ja | ja | ja |
| `geraet` | Media3 echt, Dienst, Bild-in-Bild, Offline, R8-Build | wenn berührt | ja | ja |
| `live` | echtes YouTube, gedrosselt, ohne Seiteneffekte im Konto | wenn Netzweg berührt | ja | ja |
| `tv` | Fernseher koppeln und steuern | – | wenn berührt | ja |

- Ein Skript `scripts/tore.sh <stufe>` druckt nur die Zusammenfassung. Ein Pflicht-Cluster ohne Tests ist rot.
- Der Live-Test einer Wiedergabe liest über das erste Mebibyte hinaus und springt, denn genau dort sperrt YouTube.
- Bilder werden nur bei Abweichung angesehen. Animationen beurteilt der Mensch am Gerät, nicht der Emulator.
- Gradle und Emulator laufen nie gleichzeitig; der Emulator wird mit den Schwesterprojekten geteilt.

## 9. Meilensteine und Tickets

„←“ heißt: blockiert durch.

### M0 Nachweis (Wegwerfcode, danach Entscheidung)
- **N1** Leere App mit beiden Submodulen baut und holt eine Startseite.
- **N2** ← N1 Direkte URLs in Media3: Video und Ton, 1080p, je Client.
- **N3** ← N1 `:sabr` mit PoToken aus MediaServiceCore, Clients `TV`, `TV_SAMSUNG`, `WEB`, `VISIONOS`.
- **N4** ← N1 Eigener Filterwert: Welche Filter und Kombinationen beachtet YouTube wirklich?
- **N5** ← N2, N3, N4 ADR 0001 Reihenfolge der Wege, ADR 0002 Suchfilter.

Messung für N2/N3: 12 Videos (kurz, lang, 4K, 60 fps, mehrere Tonspuren, Musik, Kinderinhalt, Altersgrenze, beendeter Livestream),
je Start, 3 Minuten Spielen, Sprung ans Ende und zurück, angemeldet und ohne Konto, im Emulator und auf einem echten Handy.

**Weiter mit Media3**, wenn angemeldet mindestens 11 von 12 über einen Weg und mindestens 9 von 12 über einen zweiten,
andersartigen Weg laufen. **Sonst** SmartTubes ExoPlayer-Module hinter `Spieler` und neue Messung. Scheitert auch das, halten wir an und entscheiden neu.

### M1 Durchstich: suchen und schauen
- **1.1** Gerüst: Module, `tore.sh`, Workflow, CLAUDE.md, ein Bildtest.
- **1.2** ← 1.1 Suche eingeben, Treffer sehen.
- **1.3** ← 1.2 Treffer antippen, Video spielt, mit Wegwahl und verständlicher Fehlermeldung.
- **1.4** ← 1.3 Design nach YouTube: Bilder von Start, Suche, Videoseite zur Abnahme, dann Tokens und Bausteine.
- **1.5** ← 1.4 Hilfe-Katalog samt Hilfeseite und Konsistenztest.
- **1.6** ← 1.3 Diagnose: letzte Wiedergabeversuche, kopierbar.
- **1.7** ← 1.3 Submodul-Workflow mit PR und Live-Tests.
- **1.8** ← 1.4 Leiste mit fünf wählbaren Punkten und „Mehr“, Baustein „Reihe anpassen“.
- **1.9** ← 1.3 Offline: Video oder nur Ton speichern, fortsetzen, ohne Netz abspielen.
- **1.10** ← 1.9 Offline in Knopfreihe, Kartenmenü, Vorschaubild, Startseite ohne Netz und eigener Seite.

Vorgezogen auf Wunsch vom 25.12.2026. Seiten, die ein Konto brauchen, erscheinen im Menü erst mit M5; bis dahin steht ab Werk Start, Suche, Offline, Musik, Live.

### M2 Suche und Filter
- **2.1** Filterblatt und Chips mit eigenem Filterwert · **2.2** ← 2.1 Mehrere Merkmale, Sortierung, Live-Test je Filter · **2.3** Vorschläge,
  letzte Suchen, Sprache · **2.4** ← 2.1 Gesehenes, Shorts und Kanäle ausblenden, mit Nachladen · **2.5** ← 2.1 Suche samt Filtern merken und anheften ·
  **2.6** Kanal- und Playlist-Treffer als eigene Zeilen.

### M3 Videoseite
- **3.1** Titel, Zahlen, Kanalzeile, Knopfreihe · **3.2** ← 3.1 Beschreibungsblatt mit antippbaren Links, Themen, Zeitmarken · **3.3** ← 3.2 Kapitel in Blatt und
  Zeitleiste · **3.4** ← 3.1 Kommentare und Antworten lesen · **3.5** ← 3.1 Als Nächstes mit Chips · **3.6** ← 3.2 SponsorBlock-Abschnitte, Dislikes ·
  **3.7** ← 3.2 Technikblock · **3.8** Vorschau bei langem Tippen in Listen · **3.9** ← 1.8, 3.1 Knopfreihe anpassen.

### M4 Player
- **4.1** Bedienung, Vollbild, Drehen, Doppeltippen, langes Drücken · **4.2** ← 4.1 Hintergrund, Benachrichtigung, Kopfhörer · **4.3** ← 4.1 Mini-Player ziehen ·
  **4.4** ← 4.2 Bild-in-Bild · **4.5** ← 4.1 Qualität, Tempo · **4.6** ← 4.5 Tonspur, Untertitel · **4.7** ← 4.1 Vorschaubilder beim Spulen · **4.8** ← 4.1
  SponsorBlock überspringt · **4.9** ← 4.2 Warteschlange, Autoplay · **4.10** ← 4.1 Weiterspielen nach Netzausfall · **4.11** ← 4.1 Gesten für Lautstärke und
  Helligkeit · **4.12** ← 4.5 Livestreams.

### M5 Konto
- **5.1** Anmelden per Code · **5.2** ← 5.1 Start mit Empfehlungen und wählbaren Chips · **5.3** ← 5.1 Abos mit Filterchips · **5.4** ← 5.1 Verlauf, Fortschrittsbalken,
  Position melden · **5.5** ← 5.1 Mediathek, Später ansehen, Playlists · **5.6** ← 5.1 Mag ich, Nicht, Abo, Glocke · **5.7** ← 5.5 In Playlist speichern,
  anlegen, umbenennen · **5.8** ← 5.1 Konto wechseln, abmelden.

### M6 Kanäle und Entdecken
- **6.1** Kanalseite mit Tabs und Sortierung · **6.2** ← 6.1 Suche im Kanal · **6.3** ← 6.1 Kanäle und Playlists anheften · **6.4** Menü an Karten, „Kein Interesse“ ·
  **6.5** Teilen und YouTube-Links öffnen · **6.6** DeArrow · **6.7** ← 5.3 Meldung bei neuen Uploads.

### M7 Offline ausbauen
- **7.1** Beschreibung, Kapitel und Untertitel mitspeichern · **7.2** Nur WLAN, Speichergrenze, Gesehenes automatisch löschen · **7.3** Playlists und neue
  Folgen eines Kanals speichern · **7.4** Speichern über SABR, falls direkte URLs ausbleiben.

### M8 Fernseher
- **8.1** Geräte finden und koppeln · **8.2** ← 8.1 Senden und steuern · **8.3** ← 8.2 Zurück ans Handy an derselben Stelle · **8.4** ← 8.2 Benachrichtigung und
  Lautstärketasten · **8.5** ← 8.1 TV-Code, gespeicherte Geräte entfernen.

### M9 Rund machen und 2.0
- **9.1** Einstellungen mit Suche · **9.2** Einführung und „Neu in“ · **9.3** Vorführungen für Gesten · **9.4** Update in der App · **9.5** Sicherung als Datei ·
  **9.6** Tablet zweispaltig · **9.7** Bedienungshilfen: TalkBack, große Schrift, Kontrast · **9.8** Tempo: Kaltstart, Scrollen, Zeit bis zum ersten Bild ·
  **9.9** ← alle: Abgleich mit Abschnitt 6 am Gerät, zwei Wochen Alltag, dann `v2.0.0` und Standardzweig umstellen.

Die Schwerpunkte Menü, Suche und Videoseite kommen damit zuerst. Ab M3 gibt es Vorabversionen zum Ausprobieren. M5 bis M8 lassen sich in der
Reihenfolge tauschen.

## 10. Risiken

| Risiko | Gegenmittel |
|---|---|
| Direkte URLs fallen ganz weg | SABR von Anfang an als zweiter Weg |
| SABR ändert sich, und wir ziehen es selbst nach | Live-Tests vor jedem Release; SmartTubes Commits als Vorlage; Rückfall auf dessen Player-Module |
| MediaServiceCore hängt an einer Person | Alles hinter `Videoquelle` |
| Konto: inoffizielle Clients verstoßen gegen YouTubes Bedingungen | Besteht heute schon; Zweitkonto möglich |
| Google verlangt ab 2027 registrierte Entwickler auch außerhalb des Play Store | Betrifft alle eigenen Apps, vor 2.0 prüfen |
| YouTube ändert Filter oder Seitenaufbau | Live-Test je Filter; fehlende Angaben blenden ihre Zeile aus |
| Umfang zieht sich | Abschnitt 6 ist die Liste; was dort nicht steht, wartet auf 2.1 |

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

Offene Fragen: keine. Geschmacksfragen klärt die Bildabnahme in 1.4.

## Quellen

- Lokal gelesen: AllTube-Fork (`e37406a14`), zwei nicht öffentliche Schwester-Apps (Musik, Medien)
- NewTube, SABR in Media3: https://github.com/aleixrodriala/newtube (`sabr-media3/PROVENANCE.md`, `docs/mobile-port/SABR-MEDIA3-2026-09-08.md`)
- LibreTube, SABR-Fehler: https://github.com/libre-tube/LibreTube/issues/8959
- NewPipe: https://github.com/TeamNewPipe/NewPipe/issues/12248 und https://github.com/rc4dave-hub/NewPipe/pull/3
- Android, Bildtests: https://developer.android.com/training/testing/ui-tests/screenshot
- Now in Android, Teststrategie: https://github.com/android/nowinandroid/wiki/Testing-strategy-and-how-to-test
