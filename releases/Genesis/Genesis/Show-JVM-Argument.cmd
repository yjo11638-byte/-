@echo off
setlocal
if not exist "%~dp0Genesis-26.2.jar" (
 echo Missing Genesis-26.2.jar
 pause
 exit /b 1
)
echo.
echo Minecraft Java Edition 26.2   /   OpenGL   /   Java 25
echo Append the line below to the JVM arguments of a new installation.
echo.
echo "-javaagent:%~dp0Genesis-26.2.jar"
echo.
pause

