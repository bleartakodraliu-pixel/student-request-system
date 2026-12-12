#!/bin/bash
# Nis serverin. Argumentet opsionale: porti (5555) dhe dosja e të dhënave (data).
cd "$(dirname "$0")/.." || exit 1
[ -d out ] || skriptet/nderto.sh || exit 1
exec java -Dfile.encoding=UTF-8 -cp "out:lib/*" fshmn.kerkesat.server.rrjeti.ServerMain "$@"
