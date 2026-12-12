#!/bin/bash
# Kompilon dhe ekzekuton të gjitha testet. Nuk e prek databazën e serverit: çdo test ka dosjen e vet të përkohshme.
cd "$(dirname "$0")/.." || exit 1
skriptet/nderto.sh || exit 1
exec java -Dfile.encoding=UTF-8 -cp "out:lib/*" org.junit.platform.console.ConsoleLauncher execute \
    --scan-classpath out --disable-banner
