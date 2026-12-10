# 知行课堂 SmartLearning — 一键启动后端
# 用法（已在 PowerShell 中）：
#   .\scripts\run.ps1                 # 检查环境 → 按需构建 → 部署 → 启动 → 健康检查
#   .\scripts\run.ps1 -SkipTests      # 构建时跳过自动化测试
#   .\scripts\run.ps1 -Rebuild        # 强制重新构建
#   .\scripts\run.ps1 -ForceRestart   # 即使服务已在运行也重启
# Windows 用户也可以双击根目录的 run-backend.bat。

param(
    [switch]$SkipTests,
    [switch]$Rebuild,
    [switch]$ForceRestart
)

. "$PSScriptRoot\common.ps1"

try {
    Write-Host '===== 知行课堂后端一键启动 =====' -ForegroundColor Cyan

    # ---------- 1. JDK / Maven / Tomcat ----------
    $javaHome = Find-JavaHome
    if (-not $javaHome) {
        throw '未找到 JDK。请安装 JDK 17 或 21，并在 config/local.env 或系统环境变量中设置 JAVA_HOME。'
    }
    $maven = Find-MavenCommand
    if (-not $maven) { throw '未找到 Maven 或 Maven Wrapper（mvnw.cmd）。' }

    $tomcatHome = Find-TomcatHome
    if (-not $tomcatHome) {
        $message = '未找到兼容的 Apache Tomcat 9.x。'
        if ($script:TomcatIncompatiblePaths.Count -gt 0) {
            $message += "检测到不兼容实例：" + ($script:TomcatIncompatiblePaths -join '；') +
                '。本项目使用 javax.servlet，只能运行在 Tomcat 9.x。'
        } else {
            $message += '请安装 Tomcat 9.x，或在 config/local.env 中设置 CATALINA_HOME。'
        }
        throw $message
    }
    Save-LocalSetting 'JAVA_HOME' $javaHome
    Save-LocalSetting 'CATALINA_HOME' $tomcatHome
    $mysql = Find-MysqlClient
    if ($mysql) { Save-LocalSetting 'MYSQL_CLIENT' $mysql }

    $javaVersion = (& (Join-Path $javaHome 'bin\java.exe') -version 2>&1 | Select-Object -First 1)
    Confirmed "JDK: $javaHome（$javaVersion）"
    $tomcatVersion = Get-TomcatVersion $tomcatHome
    if (-not $tomcatVersion) { $tomcatVersion = '版本未知' }
    Confirmed "Tomcat: $tomcatHome（$tomcatVersion）"

    # ---------- 2. 配置 ----------
    Assert-ConfigReady
    Confirmed 'config/application.properties 必填项完整（未输出任何密钥）'

    # ---------- 3. MySQL ----------
    $dbHost = Get-ConfigValue 'DB_HOST'; if (-not $dbHost) { $dbHost = '127.0.0.1' }
    $dbPortText = Get-ConfigValue 'DB_PORT'; if (-not $dbPortText) { $dbPortText = '3306' }
    $dbName = Get-ConfigValue 'DB_NAME'; if (-not $dbName) { $dbName = 'smartlearning' }
    if (-not (Test-PortOpen $dbHost ([int]$dbPortText))) {
        Get-Service -Name 'MySQL*' -ErrorAction SilentlyContinue |
            ForEach-Object { Write-Host "  MySQL 服务：$($_.Name) = $($_.Status)" }
        throw "无法连接 MySQL $dbHost`:$dbPortText，请先启动 MySQL 服务。"
    }
    Confirmed "MySQL 端口可连接: $dbHost`:$dbPortText"

    $tableStatus = Get-DatabaseTableStatus
    if ($null -eq $tableStatus) {
        Warn '跳过数据表检查（未安装 mysql 客户端，或数据库账号无法查询 information_schema）'
    } elseif ($tableStatus.Missing.Count -gt 0) {
        throw ('数据库缺少表：' + ($tableStatus.Missing -join ', ') +
            '。全新数据库请先执行 .\scripts\init-db.ps1（只建表，不删数据）。')
    } else {
        Confirmed "数据库 $dbName 业务表齐全（users / email_verification_codes / auth_sessions）"
    }

    # ---------- 4. 按需构建 ----------
    $needBuild = $Rebuild -or (Test-NeedsBuild)
    if ($needBuild) {
        Write-Host '===== Maven 增量构建（不执行 clean）=====' -ForegroundColor Cyan
        $env:JAVA_HOME = $javaHome
        Push-Location $ProjectRoot
        try {
            $arguments = @('package')
            if ($SkipTests) { $arguments += '-DskipTests' }
            & $maven @arguments
            if ($LASTEXITCODE -ne 0) { throw 'Maven 构建失败，请查看上方编译或测试错误。' }
        } finally {
            Pop-Location
        }
        if (-not (Test-Path $TargetWar)) { throw '构建结束但未找到 target\smartlearning.war。' }
        Confirmed 'WAR 打包完成'
    } else {
        Confirmed '源码未变化，复用已构建的 WAR'
    }

    # ---------- 5. 按需部署 ----------
    $port = Get-ServerPort
    $shutdownPort = Get-ShutdownPort
    $running = Test-PortOpen '127.0.0.1' $port
    $needDeploy = Test-NeedsDeploy

    if ($running -and $needDeploy) {
        Warn '检测到新的 WAR，先停止当前运行实例...'
        if (-not (Stop-ProjectTomcat)) {
            $owner = Get-PortOwner $port
            $ownerText = '未知进程'
            if ($owner) { $ownerText = "$($owner.Name)（PID $($owner.ProcessId)）" }
            throw "无法停止项目专用 Tomcat，端口 $port 被 $ownerText 占用。脚本不会强制结束其他程序。"
        }
        $running = $false
    }

    if ($needDeploy) {
        Initialize-TomcatBase $tomcatHome
        Publish-WarToTomcatBase $TargetWar
    } else {
        Confirmed '已部署的 WAR 与本地构建一致，无需重复部署'
    }

    if ($running -and $ForceRestart) {
        Write-Host '按要求重启项目专用 Tomcat...' -ForegroundColor Cyan
        if (-not (Stop-ProjectTomcat)) { throw "无法停止项目专用 Tomcat（端口 $port）。" }
        $running = $false
    }

    # ---------- 6. 已在运行则复用，否则启动 ----------
    if ($running) {
        if (Test-BackendIdentity $port) {
            $dbHealth = Get-HttpResult "http://127.0.0.1:$port/api/v1/health/db"
            if ($dbHealth.StatusCode -eq 200) {
                Confirmed "后端已在运行且数据库连接正常（端口 $port），无需重复启动。"
                Show-AccessAddresses
                Write-Host ''
                Write-Host '如需应用新的运行配置，请执行：.\scripts\stop.ps1 后重新运行本脚本。'
                exit 0
            }
            Warn '服务在运行但数据库连接异常，尝试重启一次...'
            if (-not (Stop-ProjectTomcat)) { throw "无法停止项目专用 Tomcat（端口 $port）。" }
            $running = $false
        } elseif (Test-PortOpen '127.0.0.1' $shutdownPort) {
            Warn '端口被本项目 Tomcat 占用但健康检查未通过，正在重启...'
            if (-not (Stop-ProjectTomcat)) { throw "无法停止项目专用 Tomcat（端口 $port）。" }
            $running = $false
        } else {
            $owner = Get-PortOwner $port
            $ownerText = '未知进程'
            if ($owner) { $ownerText = "$($owner.Name)（PID $($owner.ProcessId)）" }
            throw "端口 $port 被其他程序占用：$ownerText。脚本不会强制结束其他程序；" +
                "请关闭该程序，或在 config/local.env 中修改 SERVER_PORT。"
        }
    }

    if (-not $running) {
        $started = Start-ProjectTomcat -TomcatHome $tomcatHome -JavaHome $javaHome
        if ($started -ne $true) { exit 1 }
    }

    Write-Host ''
    Confirmed "知行课堂后端已就绪：http://127.0.0.1:$port/"
    Show-AccessAddresses
    Write-Host ''
    Write-Host '常用命令：'
    Write-Host '  .\scripts\check.ps1    # 再次自检'
    Write-Host '  .\scripts\stop.ps1     # 停止后端'
    exit 0
} catch {
    Fail $_.Exception.Message
    Write-Host ''
    Write-Host '排查提示：'
    Write-Host '  .\scripts\setup.ps1     # 检查 JDK / Tomcat / MySQL / 配置'
    Write-Host '  tomcat-base\logs\       # Tomcat 运行日志'
    exit 1
}
