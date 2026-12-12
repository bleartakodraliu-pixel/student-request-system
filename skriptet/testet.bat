@echo off
chcp 65001 >nul
rem Kompilon dhe ekzekuton te gjitha testet.
cd /d "%~dp0.."
call skriptet\nderto.bat || exit /b 1
java -Dfile.encoding=UTF-8 -cp "out;lib/*" org.junit.platform.console.ConsoleLauncher execute --scan-classpath out --disable-banner
