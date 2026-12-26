# 0005: Kanalgruppen filtern den Abo-Feed

Stand 26.12.2026.

**Entscheidung:** Ein Thema aus Kanälen speichert nur Name und Kanäle. Mit Konto zeigt es den schon geladenen Abo-Feed, gefiltert nach diesen Kanälen, und lädt bei wenigen
Treffern selbst nach. Ohne Konto oder mit einem nicht abonnierten Kanal fragt die App die Kanäle einzeln ab (`neuesVon`, siehe 0004).

**Grund:** Bei 202 Abos kostete die erste Ladung des Feeds 1 s, jede weitere (15 Videos) rund 0,15 s; alle Videos trugen eine Kanal-ID. Einzeln dauerten 6 Kanäle 8,5 s.

**Grenze:** 240 Einträge reichten dort eine Woche zurück. Gruppen aus Kanälen, die selten etwas veröffentlichen, brauchen deshalb mehrere Ladungen.

**Verworfen:** Beide Wege mischen, denn der Feed nennt das Alter nur als Text („vor 3 Tagen“), eine richtige Reihenfolge entstünde nicht. Eigener Speicher für Kanalvideos:
zweite Wahrheit neben dem Feed, ohne messbaren Gewinn.
