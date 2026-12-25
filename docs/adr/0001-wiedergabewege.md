# 0001: Media3 mit zwei Wegen, direkt vor SABR

Stand 25.12.2026, Messwerte in `docs/messungen/`.

**Entscheidung:** AllTube spielt mit Media3. Reihenfolge mit Konto: `TV_DOWNGRADED` direkt über DASH, dann SABR über `TV`, dann SABR über `WEB`.
Ohne Konto dieselbe Reihenfolge ohne `TV`. Scheitert ein Weg beim Laden oder Spielen, kommt der nächste an derselben Stelle.

**Grund:** Das Kriterium aus dem Entwurf (11 von 12 über einen, 9 von 12 über einen zweiten, andersartigen Weg) ist mit 12 von 12 direkt und 12 von
12 über SABR im Emulator erfüllt. Auf einem Pixel 7 laufen beide Wege in 4K mit 60 Bildern ohne ausgelassenes Bild.

**Verworfen**
- SmartTubes ExoPlayer-Module: nicht nötig, alter Stand, an Views gebunden.
- `VISIONOS` direkt: bricht nach mehreren Videos mit HTTP 403 ab.
- Nur direkte URLs: YouTube stellt Clients schrittweise auf SABR um.
