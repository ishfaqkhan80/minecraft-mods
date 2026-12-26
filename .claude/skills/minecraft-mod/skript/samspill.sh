#!/usr/bin/env bash
# Prøver de ferdige filene i dist/ sammen: først uten vindu, så i det ekte spillet. Kjør lever.sh først.
# Bruk: samspill.sh <id>...   Bildene samles i build/samspill.png
[ $# -gt 0 ] || { echo "Bruk: samspill.sh <id>..."; exit 1; }
her="$(cd "$(dirname "$0")" && pwd)"; cd "$her/../../../.."; ider="$(IFS=,; echo "$*")"
for id in "$@"; do [ "$(ls dist/"$id"-*.jar 2>/dev/null | wc -l)" = 1 ] || { echo "Trenger nøyaktig én dist/$id-*.jar"; exit 1; }; done
# Alle må ha samme kjerne. Ellers kan spillet laste en gammel, og krasje.
kjerner="$(for id in "$@"; do unzip -p dist/"$id"-*.jar 'META-INF/jars/modkjerne-*.jar' | md5sum; done | sort -u | wc -l)"
[ "$kjerner" = 1 ] || { echo "Filene i dist/ har ulike kjerner. Kjør lever.sh med alle id-ene samtidig."; exit 1; }
# MED=sodium,lithium tar med disse også, slik modpakken leveres.
rm -rf samspill/build/run/clientGameTest/screenshots build/samspill*.png # Ellers kan gamle bilder se ut som nye.
med=(); [ -n "$MED" ] && med=("-Pmed=$MED")
bash "$her/gradle.sh" :samspill:runGameTest -Pbare= "-Psamspill=$ider" "${med[@]}"; a=$?
bash "$her/gradle.sh" :samspill:runClientGameTest -Pbare= "-Psamspill=$ider" "${med[@]}"; b=$?
python "$her/oversikt.py" samspill/build/run/clientGameTest/screenshots build/samspill.png && echo "Se på build/samspill.png"
exit $((a + b))
