# 0002: Suchfilter mit eigenem Wert

Stand 25.12.2026, Messwerte in `docs/messungen/m0-filter.md`.

**Entscheidung:** AllTube baut den Filterwert selbst (`Suchfilter.alsParams()`) und übergibt ihn der Suche aus MediaServiceCore. Angeboten werden
Art (Video, Kanal, Playlist), Zeitraum (heute, Woche, Monat, Jahr), Dauer, Merkmale (HD, Untertitel, Live, 4K, HDR) und die Sortierung nach
Relevanz oder Aufrufen, frei kombinierbar.

**Nicht angeboten**, weil wirkungslos oder irreführend: letzte Stunde, Sortierung nach Datum und nach Bewertung, Art Film.

**Verworfen:** SmartTubes Tabelle mit 33 festen Kombinationen. Alles andere sucht dort ohne Hinweis ungefiltert.
