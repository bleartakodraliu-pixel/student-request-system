@echo off
chcp 65001 >nul
rem Skenari konkurrues ndaj nje serveri qe eshte duke punuar.
cd /d "%~dp0.."
if not exist out call skriptet\nderto.bat || exit /b 1
java -Dfile.encoding=UTF-8 -cp "out;lib/*" fshmn.kerkesat.client.SimulimiKonkurrues %*
