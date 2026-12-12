#!/bin/bash
# Skenari konkurrues ndaj një serveri që është duke punuar. Argumentet opsionale: hosti dhe porti.
cd "$(dirname "$0")/.." || exit 1
[ -d out ] || skriptet/nderto.sh || exit 1
exec java -Dfile.encoding=UTF-8 -cp "out:lib/*" fshmn.kerkesat.client.SimulimiKonkurrues "$@"
