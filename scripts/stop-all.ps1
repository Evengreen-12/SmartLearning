<#
.SYNOPSIS
    一键停止 知行课堂 本地全栈环境：直播服务(8081) → 主后端 Tomcat(8080)。

.DESCRIPTION
    只停止本项目自己的进程，不动 MySQL，不动模拟器。
    - 8081：按监听端口定位 java 进程后结束。
    - 8080：调用 server-java\scripts\stop.ps1（Tomcat 优雅关闭）。

.EXAMPLE
    .\scripts\stop-all.ps1
#>
[CmdletBinding()]
param(
    [string]$Root = "D:\AndroidProjects\SmartLearning_Integration"
)

$ErrorActionPreference = "Continue"

Write-Host "== 1/2 停止直播服务 8081 ==" -ForegroundColor Cyan
$conn = Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue
if ($conn) {
    $pid8081 = ($conn | Select-Object -First 1).OwningProcess
    $proc = Get-Process -Id $pid8081 -ErrorAction SilentlyContinue
    if ($proc -and $proc.ProcessName -eq "java") {
        Stop-Process -Id $pid8081 -Force
        Write-Host "   已停止 java 进程 $pid8081" -ForegroundColor Green
    } else {
        Write-Warning "   8081 被非 java 进程占用（$($proc.ProcessName)），未处理"
    }
} else {
    Write-Host "   8081 未在监听，跳过" -ForegroundColor Yellow
}

Write-Host "== 2/2 停止主后端 8080 ==" -ForegroundColor Cyan
$stopScript = Join-Path $Root "server-java\scripts\stop.ps1"
if (Test-Path $stopScript) {
    & $stopScript
    Start-Sleep -Seconds 3
    if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) {
        Write-Warning "   8080 仍在监听，请检查 tomcat-base\logs"
    } else {
        Write-Host "   主后端已停止" -ForegroundColor Green
    }
} else {
    Write-Warning "   未找到 $stopScript"
}
