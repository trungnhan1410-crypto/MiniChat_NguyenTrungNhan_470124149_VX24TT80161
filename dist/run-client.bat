@echo off
cd /d "%~dp0"
start "" javaw -jar MiniChatClient.jar localhost 5050
