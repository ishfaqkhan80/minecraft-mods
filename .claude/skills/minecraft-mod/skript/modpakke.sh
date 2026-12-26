#!/usr/bin/env bash
# Lager modpakken dist/Epic-Mods-<versjon>.mrpack av modsene i dist/. Kjør lever.sh og samspill.sh først.
python -X utf8 "$(dirname "$0")/modpakke.py"
