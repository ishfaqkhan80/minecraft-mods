#!/usr/bin/env bash
# Bygger ferdige filer til dist/. Lever alle samtidig når core/ er endret. Bruk: lever.sh <id>...
[ $# -gt 0 ] || { echo "Bruk: lever.sh <id>..."; exit 1; }
opp=(); for id in "$@"; do opp+=(":mods:$id:lever"); done
bash "$(dirname "$0")/gradle.sh" "${opp[@]}" "-Pbare=$(IFS=,; echo "$*")" && ls -l "$(dirname "$0")/../../../../dist"
