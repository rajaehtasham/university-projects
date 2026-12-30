@echo off
setlocal enabledelayedexpansion
if not exist out mkdir out
(for /r src %%f in (*.java) do echo "%%~ff") > sources.txt
javac -d out @sources.txt
if errorlevel 1 (
    echo Compilation failed!
    del sources.txt
    pause
    exit /b 1
)
del sources.txt
echo Launching Iron Titan Gym Simulator...
java -cp out com.irontitan.Main
