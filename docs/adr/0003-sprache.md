# 0003: Übersetzt wird nur mit dem Angebot von YouTube

Stand 25.12.2026.

**Entscheidung:** Deutsch und Englisch bleiben im Original. Alles andere kommt auf Englisch, in dieser Reihenfolge: synchronisierte Tonspur, Untertitel des
Kanals, von YouTube übersetzte Untertitel. Bietet YouTube nichts an, bleibt das Original. Ausnahmen und Zielsprache sind einstellbar.

**Grenze:** Übersetzte Untertitel (`tlang`) lehnt YouTube oft mit HTTP 429 ab, und zwar wechselhaft: In einer Messreihe kamen über WebView 28 von 30
Abrufen durch, eine Viertelstunde später 1 von 36. Token, Zugang, User-Agent und frische WebView machten keinen verlässlichen Unterschied.
Die App versucht es deshalb fünfmal innerhalb von knapp zwei Minuten und sagt auf der Videoseite, woran es liegt.
Tonspuren und Untertitel des Kanals sind nicht betroffen.

**Verworfen:** Übersetzer auf dem Gerät (ML Kit), ausdrücklich nicht gewünscht.
