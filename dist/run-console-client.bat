@echo off
chcp 65001 >nul
title MiniChat Console Client
cd /d "%~dp0"
java -Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp MiniChatClient.jar minichat.client.ConsoleClient localhost 5050
pause
