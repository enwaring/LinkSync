param(
    [Parameter(Mandatory=$false)]
    [string]$FilePath
)

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ConfigFile = Join-Path $ScriptDir "drive_folder.txt"

Write-Host "=== LinkSync 视频 ID 绑定并移动工具 ===" -ForegroundColor Cyan

# 读取或首次设置 Google Drive 同步文件夹路径
$DriveSyncFolder = ""
if (Test-Path $ConfigFile) {
    $DriveSyncFolder = (Get-Content $ConfigFile -Raw -Encoding UTF8).Trim()
}

if (-not $DriveSyncFolder -or -not (Test-Path $DriveSyncFolder)) {
    Write-Host ""
    Write-Host "首次使用：请设置你的 Google 云端硬盘本地同步文件夹路径" -ForegroundColor Yellow
    Write-Host "例如：G:\我的云端硬盘\LinkSync_Videos  或  G:\My Drive\视频数据库" -ForegroundColor DarkGray
    $inputFolder = (Read-Host "请输入或拖入文件夹路径（直接回车跳过移动，仅重命名）").Trim('"').Trim("'")
    if ($inputFolder -and (Test-Path $inputFolder)) {
        $DriveSyncFolder = $inputFolder
        Set-Content -Path $ConfigFile -Value $DriveSyncFolder -Encoding UTF8
        Write-Host "已记住文件夹路径：$DriveSyncFolder" -ForegroundColor Green
    } else {
        $DriveSyncFolder = ""
    }
}

if (-not $FilePath -or -not (Test-Path $FilePath)) {
    $FilePath = (Read-Host "请拖入视频文件或输入完整路径").Trim('"').Trim("'")
}

if (-not (Test-Path $FilePath)) {
    Write-Host "错误：找不到文件 $FilePath" -ForegroundColor Red
    Pause
    exit 1
}

# 尝试从剪贴板读取 ID
$clipId = (Get-Clipboard -ErrorAction SilentlyContinue)
if ($clipId) { $clipId = $clipId.Trim() }

$promptMsg = if ($clipId -match "^[a-fA-F0-9-]{8,}$") {
    "检测到剪贴板 ID [$clipId]，直接回车使用，或粘贴其他 ID"
} else {
    "请粘贴从网页看板复制的视频 ID"
}

$inputId = Read-Host $promptMsg
if ([string]::IsNullOrWhiteSpace($inputId)) {
    $inputId = $clipId
}
if ([string]::IsNullOrWhiteSpace($inputId)) {
    Write-Host "错误：ID 不能为空" -ForegroundColor Red
    Pause
    exit 1
}

$shortId = $inputId.Trim()
if ($shortId.Length -gt 8) { $shortId = $shortId.Substring(0, 8) }

$item = Get-Item $FilePath
if ($item.Name -like "*$shortId*") {
    Write-Host "文件名已包含 ID ($shortId)，无需重复重命名。" -ForegroundColor Yellow
    $newName = $item.Name
    $newPath = $item.FullName
} else {
    $newName = "${shortId}_$($item.Name)"
    $newPath = Join-Path $item.DirectoryName $newName
    Rename-Item -Path $item.FullName -NewName $newName
    Write-Host "已重命名为: $newName" -ForegroundColor Green
}

if ($DriveSyncFolder -and (Test-Path $DriveSyncFolder)) {
    $dest = Join-Path $DriveSyncFolder $newName
    Move-Item -Path $newPath -Destination $dest -Force
    Write-Host "已移动到 Google 云端硬盘文件夹: $dest" -ForegroundColor Green
    Write-Host "等待同步完成后，在网页看板点击「扫描匹配视频」即可自动关联！" -ForegroundColor Cyan
} else {
    Write-Host ""
    Write-Host "已重命名完成。如需自动移动，请下次运行时输入 Google 云端硬盘同步文件夹路径。" -ForegroundColor Yellow
    Start-Process explorer.exe "/select,`"$newPath`""
}

Write-Host ""
Start-Sleep -Seconds 2
