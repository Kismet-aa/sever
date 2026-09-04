@echo off
set JAVA_HOME=C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.1\jbr
set MAVEN_HOME=C:\Program Files\JetBrains\IntelliJ IDEA 2026.1.1\plugins\maven\lib\maven3
set PATH=%JAVA_HOME%\bin;%MAVEN_HOME%\bin;%PATH%
cd /d D:\beidou083\BeiDou-Server-master
call mvn -pl gms-server -am compile > server_build.txt 2>&1
echo EXIT=%ERRORLEVEL% >> server_build.txt
