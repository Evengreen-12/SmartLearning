# 知行课堂 SmartLearning — 全量编译、测试、打包并部署到项目专用 Tomcat
# 用法（已在 PowerShell 中）：.\scripts\deploy.ps1 [-SkipTests]
# 也可双击运行根目录的 run-backend.bat（内部自动定位 powershell 并调用 run.ps1）。

param(
    [switch]$SkipTests
)

. "$PSScriptRoot\common.ps1"

$javaHome = Find-JavaHome
if (-not $javaHome) { throw '未找到 JDK。请安装 JDK 17 或 21，并在 config/local.env 或系统环境变量中设置 JAVA_HOME。' }
$maven = Find-MavenCommand
if (-not $maven) { throw '未找到 Maven 或 Maven Wrapper（mvnw.cmd）。' }
$tomcatHome = Find-TomcatHome
if (-not $tomcatHome) {
    $message = '未找到兼容的 Apache Tomcat 9.x。'
    if ($script:TomcatIncompatiblePaths.Count -gt 0) {
        $message += "检测到不兼容实例：" + ($script:TomcatIncompatiblePaths -join '；') +
            '。本项目使用 javax.servlet，只能运行在 Tomcat 9.x（Tomcat 10+ 使用 jakarta.servlet）。'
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

# ---------- Maven 构建 ----------
Write-Host '===== Maven 构建 =====' -ForegroundColor Cyan
$env:JAVA_HOME = $javaHome
Push-Location $ProjectRoot
try {
    $arguments = @('clean', 'package')
    if ($SkipTests) { $arguments += '-DskipTests' }
    & $maven @arguments
    if ($LASTEXITCODE -ne 0) {
        throw 'Maven 构建失败，请查看上方编译或测试错误。'
    }
} finally {
    Pop-Location
}
if (-not (Test-Path $TargetWar)) { throw '构建结束但未找到 target\smartlearning.war。' }
Confirmed 'WAR 打包完成：target\smartlearning.war'

# ---------- 项目专用 CATALINA_BASE ----------
Initialize-TomcatBase $tomcatHome

# ---------- 安全停止正在运行的本项目实例 ----------
if (Test-PortOpen '127.0.0.1' $port) {
    if (-not (Stop-ProjectTomcat)) {
        $owner = Get-PortOwner $port
        $ownerText = '未知进程'
        if ($owner) { $ownerText = "$($owner.Name)（PID $($owner.ProcessId)）" }
        throw "端口 $port 仍被占用，占用程序：$ownerText。脚本不会强制结束其他程序；" +
            "请关闭该程序，或在 config/local.env 中修改 SERVER_PORT。"
    }
}

# ---------- 部署 WAR（ROOT 上下文） ----------
Publish-WarToTomcatBase $TargetWar

Write-Host ''
Confirmed "部署完成：$tomcatHome"
Write-Host "  CATALINA_BASE = $TomcatBase"
Write-Host "  HTTP 端口 $port / 关闭端口 $(Get-ShutdownPort)"
Write-Host ''
Write-Host '下一步（任选其一）：' -ForegroundColor Green
Write-Host '  .\scripts\run.ps1        # 一键检查 + 构建 + 部署 + 启动 + 健康检查'
Write-Host '  .\scripts\start.ps1      # 仅启动已部署的 WAR'
