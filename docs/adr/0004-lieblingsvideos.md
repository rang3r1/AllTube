# 0004: Neue Videos der Lieblinge nicht über den RSS-Feed

Stand 26.12.2026.

**Entscheidung:** Die Liste der Lieblinge fragt den Videos-Reiter jedes Kanals ab und mischt nach der Altersangabe am Video („vor 4 Tagen“). Mit Konto stehen bis dahin die Treffer
aus dem schon geladenen Abo-Feed da. Der Ring in der Lieblingsleiste und die Benachrichtigungen nutzen mit Konto nur den Abo-Feed, eine Anfrage für alle Kanäle.

**Grund:** `getRssFeed` in MediaServiceCore verwirft alles, was nicht auf der Startseite des Kanals steht; bei Testkanälen blieben 0 bis 1 von 15 Videos. Der Feed selbst antwortete am
26.12.2026 bei 14 von 15 Abfragen mit 503; ohne Zeiten standen die Kanäle blockweise untereinander.

**Kosten:** je Kanal zwei Abfragen nacheinander, zusammen rund 0,5 bis 2,5 s; höchstens 15 Videos je Kanal.

**Grenze:** Bei gleichem Alter, etwa zweimal „vor 2 Monaten“, ist die Reihenfolge zwischen Kanälen nicht genau. Gelesen werden deutsche und englische Angaben.
