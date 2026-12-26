#!/usr/bin/env bash
# Starter spillet, tar skjermbilder og samler dem i build/<id>.png. Bruk: bilder.sh <id>
id="${1:?Bruk: bilder.sh <id>}"; her="$(cd "$(dirname "$0")" && pwd)"; cd "$her/../../../.."
bash "$her/gradle.sh" ":mods:$id:runClientGameTest" "-Pbare=$id"; kode=$?
python "$her/oversikt.py" "mods/$id/build/run/clientGameTest/screenshots" "build/$id.png" && echo "Se på build/$id.png"
exit $kode
