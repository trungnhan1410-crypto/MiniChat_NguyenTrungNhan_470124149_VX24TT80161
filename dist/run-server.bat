@echo off
chcp 65001 >nul
title MiniChat Server
cd /d "%~dp0"
java -Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dstdout.encoding=UTF-8 -jar MiniChatServer.jar 5050
pause
