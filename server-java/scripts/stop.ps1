# 知行课堂 SmartLearning — 停止项目专用 Tomcat（不影响其他 Tomcat / Java 程序）
# 用法（已在 PowerShell 中）：.\scripts\stop.ps1

. "$PSScriptRoot\common.ps1"

$port = Get-ServerPort
$shutdownPort = Get-ShutdownPort

if (-not (Test-Path (Join-Path $TomcatBase 'conf'))) {
    Warn '项目专用 Tomcat 尚未初始化（tomcat-base 不存在），无需停止。'
    exit 0
}

if (-not (Test-PortOpen '127.0.0.1' $port) -and -not (Test-PortOpen '127.0.0.1' $shutdownPort)) {
    Warn "端口 $port 未监听，项目服务已经停止。"
    exit 0
}

$tomcatHome = Find-TomcatHome
if (-not $tomcatHome) {
    throw '未找到 Tomcat，无法执行关闭脚本。请在 config/local.env 中设置 CATALINA_HOME。'
}

if (Stop-ProjectTomcat) {
    Confirmed '项目专用 Tomcat 已停止（未影响其他 Tomcat / Java 程序）。'
    exit 0
}

$owner = Get-PortOwner $port
$ownerText = '未知进程'
if ($owner) { $ownerText = "$($owner.Name)（PID $($owner.ProcessId)）" }
Fail "端口 $port 仍在监听，占用程序：$ownerText。脚本不会强制结束任何进程。"
exit 1
