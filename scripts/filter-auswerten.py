"""Wertet FILTER-Zeilen aus FilterMessung aus: Anteil passender Treffer und Überschneidung mit der Vergleichssuche."""
import re, sys
STUNDEN = {"min": 1 / 60, "h": 1, "d": 24, "w": 168, "mo": 730, "y": 8760}
MAX = {"STUNDE": 1, "HEUTE": 24, "WOCHE": 168, "MONAT": 744, "JAHR": 8784}
def alter(z):
    m = re.search(r"(\d+) ?(min|mo|h|d|w|y)\w* ago", z)
    return int(m[1]) * STUNDEN[m[2]] if m else None
def aufrufe(z):
    m = re.search(r"• ([\d.]+)([KMB]?)(?: views)? •", z)
    return float(m[1]) * {"": 1, "K": 1e3, "M": 1e6, "B": 1e9}[m[2]] if m else None
faelle = {}
for l in open(sys.argv[1], encoding="utf-8"):
    if l.startswith("FILTER|"):
        _, name, rest = l.rstrip("\n").split("|", 2)
        faelle[name] = [t for t in (x.split("~") for x in rest.split(";")) if len(t) == 5 and t[4]]
def quote(ts, f):
    w = [f(t) for t in ts]; w = [x for x in w if x is not None]
    return f"{sum(w)}/{len(w)}" if w else "-"
def sortiert(ts, f, ab):
    w = [x for x in map(f, ts) if x is not None]
    p = list(zip(w, w[1:])); return f"{sum((a >= b) if ab else (a <= b) for a, b in p)}/{len(p)}"
vergleich = [t[4] for t in faelle["art-VIDEO"]]
print("| Filter | Treffer | Dauer passt | Alter passt | Reihenfolge | Live | gleich wie ohne |\n|---|---|---|---|---|---|---|")
for name, ts in faelle.items():
    d = a = r = "-"
    k = name.upper().replace("UNTER4", "UNTER_4").replace("UEBER20", "UEBER_20").replace("4BIS20", "4_BIS_20")
    videos = [t for t in ts if t[3] != "true" and int(t[1]) > 0]
    for s, von, bis in (("UNTER_4", 0, 240), ("4_BIS_20", 240, 1201), ("UEBER_20", 1200, 1e9)):
        if s in k: d = quote(videos, lambda t: von <= int(t[1]) <= bis)
    for s, h in MAX.items():
        if s in k: a = quote(ts, lambda t: None if alter(t[2]) is None else alter(t[2]) <= h)
    if "AUFRUFE" in k: r = sortiert(videos, lambda t: aufrufe(t[2]), True)
    if "DATUM" in k: r = sortiert(videos, lambda t: alter(t[2]), False)
    ids = [t[4] for t in ts if t[4] != "null"]
    print(f"| {name} | {len(ts)} | {d} | {a} | {r} | {sum(t[3] == 'true' for t in ts)} | {len(set(ids) & set(vergleich))}/{len(ids)} |")
