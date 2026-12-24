@echo off
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0rename_and_upload_video.ps1" -FilePath "%~1"
