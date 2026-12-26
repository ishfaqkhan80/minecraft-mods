#!/usr/bin/env bash
# Kjører Gradle for prosjektet, én bygging om gangen. Andre som kaller venter i kø.
# Bruk: gradle.sh <oppgaver...>    Hele loggen havner i build/logger/<navn>.log
set -u
rot="$(cd "$(dirname "$0")/../../../.." && pwd)"; cd "$rot"
export JAVA_HOME="${MODS_JAVA_HOME:-$(ls -d "$rot"/.tools/jdk/jdk-25* 2>/dev/null | head -1)}"
[ -n "$JAVA_HOME" ] && command -v cygpath >/dev/null && JAVA_HOME="$(cygpath -w "$JAVA_HOME")"
mkdir -p build/logger; las=build/gradle.las; navn="$(echo "${1:-tom}" | tr -c 'A-Za-z0-9_\n' '_')"; logg="build/logger/$navn.log"
until mkdir "$las" 2>/dev/null; do
	eier=$(cat "$las/pid" 2>/dev/null || true)
	if [ -n "$eier" ] && ! kill -0 "$eier" 2>/dev/null; then rm -rf "$las"; continue; fi
	sleep 1
done
echo $$ > "$las/pid"; trap 'rm -rf "$las"' EXIT
start=$SECONDS
./gradlew --console=plain "$@" > "$logg" 2>&1 < /dev/null; kode=$?
grep -E "error:|FAILED|went wrong|^> .*(rror|ould not)|required tests|\(modkjerne\)|\(ytelse\)|failed!|BUILD (SUCC|FAIL)" -A2 "$logg" | grep -vE "^--$|^$|SLF4J" | cut -c1-260 | awk '!sett[$0]++' | head -60
echo "== kode $kode, $((SECONDS-start)) s, logg: $logg"; exit $kode
