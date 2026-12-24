param(
    [Parameter(Mandatory=$false)]
    [string]$FilePath
)

# 可选：如果你安装了 Google Drive 桌面版，把下面路径改成你的云端硬盘同步文件夹
# 例如: "G:\我的云端硬盘\LinkSync_Videos" 或 "G:\My Drive\视频数据库"
$DriveSyncFolder = ""

Write-Host "=== LinkSync 视频 ID 绑定工具 ===" -ForegroundColor Cyan

if (-not $FilePath -or -not (Test-Path $FilePath)) {
    $FilePath = Read-Host "请拖入视频文件或输入完整路径"
    $FilePath = $FilePath.Trim('"').Trim("'")
}

if (-not (Test-Path $FilePath)) {
    Write-Host "错误：找不到文件 $FilePath" -ForegroundColor Red
    Pause
    exit 1
}

# 尝试从剪贴板读取 ID，否则手动粘贴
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
    $newPath = $item.FullName
} else {
    $newName = "${shortId}_$($item.Name)"
    $newPath = Join-Path $item.DirectoryName $newName
    Rename-Item -Path $item.FullName -NewName $newName
    Write-Host "已重命名为: $newName" -ForegroundColor Green
}

if ($DriveSyncFolder -and (Test-Path $DriveSyncFolder)) {
    $dest = Join-Path $DriveSyncFolder (Split-Path $newPath -Leaf)
    Copy-Item -Path $newPath -Destination $dest -Force
    Write-Host "已复制到 Google Drive 同步文件夹: $dest" -ForegroundColor Green
    Write-Host "等待同步完成后，在网页看板点击「扫描匹配视频」即可自动关联！" -ForegroundColor Cyan
} else {
    Write-Host ""
    Write-Host "提示：请把该文件上传到 Google Drive 的 LinkSync_Videos 文件夹，然后点击看板「扫描匹配视频」。" -ForegroundColor Yellow
    Write-Host "（如需全自动同步，请编辑本脚本第 8 行的 `$DriveSyncFolder 路径）" -ForegroundColor DarkGray
    Start-Process explorer.exe "/select,`"$newPath`""
}

Write-Host ""
Pause
