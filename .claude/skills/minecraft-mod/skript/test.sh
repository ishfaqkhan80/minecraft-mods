#!/usr/bin/env bash
# Kjører spilltestene for én mod, uten vindu. Bruk: test.sh <id>
id="${1:?Bruk: test.sh <id>}"; exec bash "$(dirname "$0")/gradle.sh" ":mods:$id:runGameTest" "-Pbare=$id"
