@echo off
chcp 65001 >nul
rem Nis serverin. Argumentet opsionale: porti dhe dosja e te dhenave.
cd /d "%~dp0.."
if not exist out call skriptet\nderto.bat || exit /b 1
java -Dfile.encoding=UTF-8 -cp "out;lib/*" fshmn.kerkesat.server.rrjeti.ServerMain %*
