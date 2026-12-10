# 知行课堂 SmartLearning — 启动项目专用 Tomcat 并等待健康检查通过
# 用法（已在 PowerShell 中）：.\scripts\start.ps1 [-ForceRestart]

param(
    [switch]$ForceRestart
)

. "$PSScriptRoot\common.ps1"

$javaHome = Find-JavaHome
if (-not $javaHome) { throw '未找到 JDK，请在 config/local.env 或系统环境变量中设置 JAVA_HOME。' }
$tomcatHome = Find-TomcatHome
if (-not $tomcatHome) {
    $message = '未找到兼容的 Apache Tomcat 9.x。'
    if ($script:TomcatIncompatiblePaths.Count -gt 0) {
        $message += "检测到不兼容实例：" + ($script:TomcatIncompatiblePaths -join '；') +
            '。本项目需要 Tomcat 9.x（javax.servlet）。'
    } else {
        $message += '请安装 Tomcat 9.x，或在 config/local.env 中设置 CATALINA_HOME。'
    }
    throw $message
}

Save-LocalSetting 'JAVA_HOME' $javaHome
Save-LocalSetting 'CATALINA_HOME' $tomcatHome
$mysql = Find-MysqlClient
if ($mysql) { Save-LocalSetting 'MYSQL_CLIENT' $mysql }

Assert-ConfigReady

$port = Get-ServerPort
$shutdownPort = Get-ShutdownPort
$war = Join-Path (Join-Path $TomcatBase 'webapps') 'ROOT.war'
if (-not (Test-Path $war)) {
    throw '未找到已部署的 ROOT.war，请先执行 .\scripts\run.ps1 或 .\scripts\deploy.ps1。'
}

# ---------- 已在运行时的处理 ----------
if (Test-PortOpen '127.0.0.1' $port) {
    $isOurs = Test-BackendIdentity $port
    if ($isOurs -and -not $ForceRestart) {
        Confirmed "后端已在运行（端口 $port），无需重复启动。"
        Show-AccessAddresses
        exit 0
    }

    if ($isOurs) {
        if (-not (Stop-ProjectTomcat)) {
            throw "无法停止正在运行的项目专用 Tomcat（端口 $port 仍被占用）。"
        }
    } elseif (Test-PortOpen '127.0.0.1' $shutdownPort) {
        # 端口被占用但健康检查失败：多为上次启动配置错误，关闭端口属于本项目实例
        Warn "端口 $port 被本项目 Tomcat 占用但健康检查未通过，正在重启..."
        if (-not (Stop-ProjectTomcat)) {
            throw "无法停止项目专用 Tomcat（关闭端口 $shutdownPort）。请查看 tomcat-base\logs。"
        }
    } else {
        $owner = Get-PortOwner $port
        $ownerText = '未知进程'
        if ($owner) { $ownerText = "$($owner.Name)（PID $($owner.ProcessId)）" }
        throw "端口 $port 被其他程序占用：$ownerText。脚本不会强制结束其他程序；" +
            "请关闭该程序，或在 config/local.env 中修改 SERVER_PORT。"
    }
}

$started = Start-ProjectTomcat -TomcatHome $tomcatHome -JavaHome $javaHome
if ($started -ne $true) { exit 1 }

Confirmed "服务已启动：http://127.0.0.1:$port/"
Show-AccessAddresses
