#!/usr/bin/env bash
# Kompilerer én mod med tester. Bruk: sjekk.sh <id>
id="${1:?Bruk: sjekk.sh <id>}"; exec bash "$(dirname "$0")/gradle.sh" ":mods:$id:compileGametestJava" "-Pbare=$id"
