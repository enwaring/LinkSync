@echo off
chcp 65001 >nul
reg delete "HKCU\Software\Classes\*\shell\LinkSyncBindVideo" /f >nul 2>&1
echo 已卸载右键菜单：「绑定 LinkSync ID 并移入云端」
pause
