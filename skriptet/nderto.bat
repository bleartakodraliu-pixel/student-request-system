@echo off
chcp 65001 >nul
rem Kompilon projektin ne dosjen out (duhet vetem JDK 17 ose me i ri).
cd /d "%~dp0.."
if exist out rmdir /s /q out
mkdir out
javac -encoding UTF-8 -d out -cp "lib/*" -sourcepath "src/main/java;src/test/java" src/main/java/fshmn/kerkesat/server/rrjeti/ServerMain.java src/main/java/fshmn/kerkesat/client/gui/ClientMain.java src/main/java/fshmn/kerkesat/client/SimulimiKonkurrues.java src/test/java/fshmn/kerkesat/*.java || exit /b 1
xcopy /e /i /q /y src\main\resources out >nul
echo U ndertua me sukses.
