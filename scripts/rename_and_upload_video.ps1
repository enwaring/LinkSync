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

if (-not $FilePath -or -not (Test-Path -LiteralPath $FilePath)) {
    $FilePath = (Read-Host "请拖入视频文件或输入完整路径").Trim('"').Trim("'")
}

if (-not (Test-Path -LiteralPath $FilePath)) {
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

$item = Get-Item -LiteralPath $FilePath
if ($item.Name -like "*$shortId*") {
    Write-Host "文件名已包含 ID ($shortId)，无需重复重命名。" -ForegroundColor Yellow
    $newName = $item.Name
    $newPath = $item.FullName
} else {
    $newName = "${shortId}_$($item.Name)"
    $newPath = Join-Path $item.DirectoryName $newName
    Rename-Item -LiteralPath $item.FullName -NewName $newName
    Write-Host "已重命名为: $newName" -ForegroundColor Green
}

if ($DriveSyncFolder -and (Test-Path -LiteralPath $DriveSyncFolder)) {
    $dest = Join-Path $DriveSyncFolder $newName
    if ($newPath.TrimEnd('\') -ieq $dest.TrimEnd('\')) {
        Write-Host "文件已在 Google 云端硬盘文件夹中，无需移动。" -ForegroundColor Yellow
    } else {
        Move-Item -LiteralPath $newPath -Destination $dest -Force
        Write-Host "已移动到 Google 云端硬盘文件夹: $dest" -ForegroundColor Green
    }

    # 联动更新云端状态为「已下载」
    $ApiConfigFile = Join-Path $ScriptDir "api_config.json"
    if (-not (Test-Path $ApiConfigFile)) {
        Write-Host ""
        Write-Host "首次联动云端：请输入 Apps Script Web App URL 和 Token（直接回车跳过）" -ForegroundColor Yellow
        $apiUrl = (Read-Host "Web App URL").Trim()
        if ($apiUrl) {
            $token = (Read-Host "Token").Trim()
            @{ webAppUrl = $apiUrl; token = $token } | ConvertTo-Json | Set-Content -Path $ApiConfigFile -Encoding UTF8
        }
    }
    if (Test-Path $ApiConfigFile) {
        try {
            $cfg = Get-Content $ApiConfigFile -Raw -Encoding UTF8 | ConvertFrom-Json
            $body = @{
                action = "update"
                token  = $cfg.token
                id     = $inputId.Trim()
                status = "已归档"
            } | ConvertTo-Json -Compress
            $resp = Invoke-RestMethod -Method Post -Uri $cfg.webAppUrl -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($body)) -TimeoutSec 15
            if ($resp.ok) {
                Write-Host "已自动同步云端状态为：已归档！" -ForegroundColor Cyan
            } else {
                Write-Host "云端状态更新返回错误：$($resp.error)" -ForegroundColor Yellow
            }
        } catch {
            Write-Host "云端状态更新失败（可稍后在看板点「扫描匹配视频」）：$($_.Exception.Message)" -ForegroundColor Yellow
        }
    }
} else {
    Write-Host ""
    Write-Host "已重命名完成。如需自动移动，请下次运行时输入 Google 云端硬盘同步文件夹路径。" -ForegroundColor Yellow
    Start-Process explorer.exe "/select,`"$newPath`""
}

Write-Host ""
Start-Sleep -Seconds 2
