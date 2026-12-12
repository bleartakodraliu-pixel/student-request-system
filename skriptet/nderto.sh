#!/bin/bash
# Kompilon projektin në dosjen out/ (duhet vetëm JDK 17 ose më i ri).
cd "$(dirname "$0")/.." || exit 1
rm -rf out && mkdir out
find src -name '*.java' | sed 's/.*/"&"/' > out/burimet.txt
javac -encoding UTF-8 -d out -cp "lib/*" @out/burimet.txt || exit 1
cp -R src/main/resources/ out/
echo "U ndërtua me sukses."
