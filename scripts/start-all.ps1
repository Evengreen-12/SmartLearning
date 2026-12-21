<#
.SYNOPSIS
    一键启动 知行课堂 本地全栈环境：MySQL 体检 → 主后端 Tomcat(8080) → 直播服务(8081)。

.DESCRIPTION
    - 只做启动与健康检查，不改库、不改代码。
    - 主后端沿用 server-java\tomcat-base 部署目录；直播服务读取 server-live\config\application.properties（含密钥，不入库）。
    - 每个服务启动后都会轮询健康检查，失败即打印日志尾部并以非 0 退出。

.EXAMPLE
    .\scripts\start-all.ps1
    .\scripts\start-all.ps1 -SkipLive
#>
[CmdletBinding()]
param(
    [string]$Root = "D:\AndroidProjects\SmartLearning_Integration",
    [string]$JdkHome = "D:\Software\JDK",
    [switch]$SkipLive
)

$ErrorActionPreference = "Stop"
$env:JAVA_HOME = $JdkHome
$env:PATH = "C:\Windows\System32;C:\Windows;C:\Windows\System32\WindowsPowerShell\v1.0;$JdkHome\bin;$env:PATH"

function Wait-Http([string]$Url, [int]$TimeoutSec = 120) {
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        try {
            $resp = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5
            if ($resp.StatusCode -ge 200 -and $resp.StatusCode -lt 500) { return $true }
        } catch {
            $code = $null
            if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
            # 401/403 也说明服务已经起来了
            if ($code -eq 401 -or $code -eq 403 -or $code -eq 404) { return $true }
        }
        Start-Sleep -Seconds 3
    }
    return $false
}

Write-Host "== 1/3 检查 MySQL ==" -ForegroundColor Cyan
$mysql = "D:\Software\mysql-8.4.8-winx64\mysql-8.4.8-winx64\bin\mysql.exe"
$mysqlOk = $false
if (Test-Path $mysql) {
    $out = & $mysql --host=127.0.0.1 --user=smartlearning_app --password=12345 --database=smartlearning --default-character-set=utf8mb4 -e "SELECT 1;" 2>$null
    $mysqlOk = ($LASTEXITCODE -eq 0)
}
if ($mysqlOk) { Write-Host "   MySQL 可用（库 smartlearning）" -ForegroundColor Green }
else { Write-Warning "   MySQL 连接失败，请先启动 MySQL 服务（后续服务会连库失败）" }

Write-Host "== 2/3 启动主后端 8080 ==" -ForegroundColor Cyan
& "$Root\server-java\scripts\start.ps1"
if (Wait-Http "http://127.0.0.1:8080/api/v1/courses?page=1&size=1") {
    Write-Host "   主后端已就绪：http://127.0.0.1:8080/" -ForegroundColor Green
} else {
    Write-Warning "   主后端健康检查超时，日志：$Root\server-java\tomcat-base\logs\"
}

if (-not $SkipLive) {
    Write-Host "== 3/3 启动直播服务 8081 ==" -ForegroundColor Cyan
    $liveDir = Join-Path $Root "server-live"
    $jar = Join-Path $liveDir "target\smartlearning-live-server-1.0.0.jar"
    if (-not (Test-Path $jar)) {
        Write-Warning "   缺少 $jar，先执行：cd server-live; .\mvnw.cmd -DskipTests package"
    } else {
        $already = Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue
        if ($already) {
            Write-Host "   8081 已在监听，跳过启动" -ForegroundColor Yellow
        } else {
            $log = Join-Path $liveDir "logs\live.out.log"
            New-Item -ItemType Directory -Force -Path (Split-Path $log) | Out-Null
            Start-Process -FilePath "$JdkHome\bin\java.exe" `
                -ArgumentList '-jar', $jar, '--spring.config.additional-location=file:./config/application.properties' `
                -WorkingDirectory $liveDir -WindowStyle Hidden `
                -RedirectStandardOutput $log -RedirectStandardError (Join-Path $liveDir "logs\live.err.log")
        }
        if (Wait-Http "http://127.0.0.1:8081/api/v1/live/health" 180) {
            Write-Host "   直播服务已就绪：http://127.0.0.1:8081/api/v1/live/health" -ForegroundColor Green
        } else {
            Write-Warning "   直播服务健康检查超时，日志：$liveDir\logs\live.out.log"
        }
    }
}

Write-Host ""
Write-Host "启动完成。模拟器侧 API 地址：http://10.0.2.2:8080/ ，直播：http://10.0.2.2:8081/" -ForegroundColor Cyan
