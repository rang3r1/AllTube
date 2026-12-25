# 0004: Neue Videos der Lieblinge nicht über getRssFeed

Stand 25.12.2026.

**Entscheidung:** Mit Konto kommen neue Videos aus dem Abo-Feed, eine Anfrage für alle Kanäle. Ohne Konto fragt die App den Videos-Reiter jedes Lieblings ab und nimmt
aus dem RSS-Feed nur Uhrzeit und Kanalnamen.

**Grund:** `getRssFeed` in MediaServiceCore verwirft alles, was nicht auf der Startseite des Kanals steht; bei Testkanälen blieben 0 bis 1 von 15 Videos.
