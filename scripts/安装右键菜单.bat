@echo off
chcp 65001 >nul
set "SCRIPT_PATH=%~dp0rename_and_upload_video.ps1"
reg add "HKCU\Software\Classes\*\shell\LinkSyncBindVideo" /ve /d "绑定 LinkSync ID 并移入云端" /f >nul
reg add "HKCU\Software\Classes\*\shell\LinkSyncBindVideo\command" /ve /d "powershell.exe -NoProfile -ExecutionPolicy Bypass -File \"%SCRIPT_PATH%\" -FilePath \"%%1\"" /f >nul
echo 已成功安装右键菜单：「绑定 LinkSync ID 并移入云端」
echo 现在你可以在任意视频文件上点右键直接运行了（无需管理员权限）。
pause
