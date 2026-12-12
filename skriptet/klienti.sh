#!/bin/bash
# Nis një klient. Argumentet opsionale: hosti (localhost) dhe porti (5555). Ekzekutohet një herë për çdo klient.
cd "$(dirname "$0")/.." || exit 1
[ -d out ] || skriptet/nderto.sh || exit 1
exec java -Dfile.encoding=UTF-8 -cp "out:lib/*" fshmn.kerkesat.client.gui.ClientMain "$@"
