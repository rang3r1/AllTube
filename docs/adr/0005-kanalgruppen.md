# 0005: Themen aus Kanälen fragen ihre Kanäle selbst ab

Stand 27.12.2026.

**Entscheidung:** Ein Thema aus Kanälen speichert nur Name und Kanäle. Es fragt jeden Kanal einzeln ab (`neuesVon`, siehe 0004). Mit Konto stehen bis dahin die Treffer aus dem
schon geladenen Abo-Feed da. Ein Thema aus einem einzigen Kanal lädt beim Scrollen weiter, mehrere Kanäle liefern je 15 Videos.

**Grund:** Der Abo-Feed allein ließ Kanäle, die selten etwas veröffentlichen, fast leer erscheinen: Bei einem Kanal fand sich in 2460 Abo-Videos ein einziges, obwohl er viele hat.

**Kosten:** 6 Kanäle dauerten 8,5 s; Themen aus sehr vielen Kanälen laden entsprechend lange.

**Verworfen:** Nur den Abo-Feed filtern (1 s für 202 Abos, aber mit der Lücke oben). Eigener Speicher für Kanalvideos: zweite Wahrheit neben YouTube.
