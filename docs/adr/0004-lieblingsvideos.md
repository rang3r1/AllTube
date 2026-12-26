# 0004: Neue Videos der Lieblinge nicht über den RSS-Feed

Stand 26.12.2026.

**Entscheidung:** Mit Konto kommen neue Videos aus dem Abo-Feed, eine Anfrage für alle Kanäle. Ohne Konto fragt die App den Videos-Reiter jedes Lieblings ab und mischt
nach der Altersangabe am Video („vor 4 Tagen“).

**Grund:** `getRssFeed` in MediaServiceCore verwirft alles, was nicht auf der Startseite des Kanals steht; bei Testkanälen blieben 0 bis 1 von 15 Videos. Der Feed selbst antwortete am
26.12.2026 bei 14 von 15 Abfragen mit 503; ohne Zeiten standen die Kanäle blockweise untereinander.

**Grenze:** Bei gleichem Alter, etwa zweimal „vor 2 Monaten“, ist die Reihenfolge zwischen Kanälen nicht genau. Gelesen werden deutsche und englische Angaben.
