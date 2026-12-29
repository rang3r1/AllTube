#!/usr/bin/env bash
# Hebt MediaServiceCore und SharedModules auf den Stand der neuesten SmartTube-Stable (Tag „NN.NNs“) oder eines genannten Tags:
# scripts/smarttube-update.sh [32.99s]. Prüft danach mit den JVM-Tests und dem Vertragstest gegen YouTube, committet nichts.
# Mit --nur-heben als erstem Argument ohne Prüfung; so nutzt es .github/workflows/smarttube-abgleich.yml.
# Zurück: git submodule update --init
set -euo pipefail
cd "$(dirname "$0")/.."
nurheben=; [[ ${1:-} == --nur-heben ]] && { nurheben=1; shift; }
genannt=${1:-}
tag=${genannt:-$(git ls-remote --tags https://github.com/yuliskov/SmartTube.git | grep -oE '/[0-9]+\.[0-9]+s$' | tr -d / | sort -V | tail -1)}
[[ $tag =~ ^[0-9]+\.[0-9]+s?$ ]] || { echo "Kein SmartTube-Tag: $tag" >&2; exit 1; }
neu=0
for modul in MediaServiceCore SharedModules; do
    soll=$(gh api "repos/yuliskov/SmartTube/contents/$modul?ref=$tag" -q .sha)
    [[ -z $(git -C "$modul" status --porcelain) ]] || { echo "$modul hat eigene Änderungen, das darf nicht sein" >&2; exit 1; }
    ist=$(git -C "$modul" rev-parse HEAD)
    [[ $ist == "$soll" ]] && continue
    # Nach einer von Hand übernommenen Vorabversion nicht auf eine ältere Stable zurückfallen
    [[ -z $genannt && $(gh api "repos/yuliskov/$modul/compare/$ist...$soll" -q .status) == behind ]] && continue
    git -C "$modul" fetch -q origin "$soll"
    git -C "$modul" checkout -q "$soll"
    echo "$modul: ${ist:0:9} → ${soll:0:9}"; neu=1
done
[[ $neu == 1 ]] || { echo "Schon auf dem Stand von SmartTube $tag"; exit 0; }
[[ -z $nurheben ]] || exit 0
./gradlew :app:testDebugUnitTest -q --console=plain
ergebnis=$(scripts/live.sh Vertrag VERTRAG); echo "$ergebnis"
grep -q '^OK' <<<"$ergebnis" || { echo "Vertrag verletzt" >&2; exit 1; }
echo "Geprüft. Committen: git add MediaServiceCore SharedModules"
