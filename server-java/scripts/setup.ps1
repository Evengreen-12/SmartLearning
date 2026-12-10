# 知行课堂 SmartLearning — 环境检查与本地配置准备
# 用法（已在 PowerShell 中）：.\scripts\setup.ps1

. "$PSScriptRoot\common.ps1"

Write-Host '===== 知行课堂 Java 后端环境检查 =====' -ForegroundColor Cyan
$problems = 0

# ---------- PowerShell ----------
if ($script:PowerShellExe) {
    Confirmed "PowerShell: $script:PowerShellExe"
    if ($script:PowerShellWasInPath) {
        Confirmed 'powershell.exe 已在 PATH 中'
    } else {
        Warn 'powershell.exe 原本不在 PATH 中；脚本已自动补全，双击 run-backend.bat 也可正常启动。'
    }
} else {
    Fail '未找到 powershell.exe'
    $problems++
}

# ---------- JDK ----------
$javaHome = Find-JavaHome
if ($javaHome) {
    $version = (& (Join-Path $javaHome 'bin\java.exe') -version 2>&1 | Select-Object -First 1)
    Confirmed "JDK: $javaHome"
    Write-Host "       $version"
    Save-LocalSetting 'JAVA_HOME' $javaHome
} else {
    Fail '未找到 JDK。请安装 JDK 17 或 21，并设置 JAVA_HOME 环境变量。'
    $problems++
}

# ---------- Maven ----------
$maven = Find-MavenCommand
if ($maven) {
    $mavenVersion = (& $maven -v 2>&1 | Select-Object -First 1)
    Confirmed "Maven: $maven"
    Write-Host "       $mavenVersion"
} else {
    Fail '未找到 Maven，也没有 Maven Wrapper（mvnw.cmd）。'
    $problems++
}

# ---------- Tomcat ----------
$tomcatHome = Find-TomcatHome
if ($tomcatHome) {
    $tomcatVersion = Get-TomcatVersion $tomcatHome
    if (-not $tomcatVersion) { $tomcatVersion = '版本未知' }
    Confirmed "Tomcat: $tomcatHome（$tomcatVersion）"
    Save-LocalSetting 'CATALINA_HOME' $tomcatHome
} else {
    if ($script:TomcatIncompatiblePaths.Count -gt 0) {
        Fail ("找到不兼容的 Tomcat：" + ($script:TomcatIncompatiblePaths -join '；') +
            '。本项目需要 Tomcat 9.x（javax.servlet）。')
    } else {
        Fail '未找到 Apache Tomcat 9.x。请安装后填入 config/local.env 的 CATALINA_HOME。'
    }
    $problems++
}

# ---------- MySQL ----------
$mysqlClient = Find-MysqlClient
if ($mysqlClient) {
    Confirmed "MySQL 客户端: $mysqlClient"
    Save-LocalSetting 'MYSQL_CLIENT' $mysqlClient
} else {
    Warn '未找到 mysql 命令行客户端，数据库检查将只做端口连通性检查。'
}

$dbHost = Get-ConfigValue 'DB_HOST'
$dbPortText = Get-ConfigValue 'DB_PORT'
if (-not $dbHost) { $dbHost = '127.0.0.1' }
if (-not $dbPortText) { $dbPortText = '3306' }
$dbPort = [int]$dbPortText
if (Test-PortOpen $dbHost $dbPort) {
    Confirmed "MySQL 端口可连接: $dbHost`:$dbPort"
} else {
    Fail "无法连接 MySQL 端口 $dbHost`:$dbPort，请确认 MySQL 服务已启动。"
    $problems++
}
Get-Service -Name 'MySQL*' -ErrorAction SilentlyContinue |
    ForEach-Object { Write-Host "       MySQL 服务：$($_.Name) = $($_.Status)" }

# ---------- 配置文件 ----------
if (-not (Test-Path $LocalEnvPath) -and (Test-Path $LocalEnvExamplePath)) {
    Copy-Item $LocalEnvExamplePath $LocalEnvPath
    Warn '已生成 config/local.env（JDK/Tomcat 路径会自动写入）。'
}

if (-not (Test-Path $ConfigPath)) {
    Copy-Item $ExampleConfigPath $ConfigPath
    Warn '已生成 config/application.properties 模板。'
    Write-Host '       请填写以下必填项（不会提交到 Git）：'
    Write-Host '         DB_PASSWORD / DB_MIGRATION_PASSWORD'
    Write-Host '         JWT_SECRET_KEY（至少 32 字符）'
    Write-Host '         OTP_SECRET_KEY（至少 16 字符）'
    Write-Host '         SMTP_*（真实邮件发送需要）'
    $problems++
} else {
    $missing = @(Get-MissingConfigKeys)
    if ($missing.Count -gt 0) {
        Fail ('配置不完整，缺少：' + ($missing -join ', '))
        $problems++
    } else {
        Confirmed 'config/application.properties 必填项完整（未输出任何密钥）'
        $smtpHost = Get-ConfigValue 'SMTP_HOST'
        if (-not $smtpHost) {
            Warn 'SMTP_HOST 未配置：注册/登录功能可用，但真实邮箱验证码无法发送。'
        }
        $tableStatus = Get-DatabaseTableStatus
        if ($null -ne $tableStatus -and $tableStatus.Missing.Count -gt 0) {
            Warn ('数据库缺少表：' + ($tableStatus.Missing -join ', ') +
                '。全新数据库请先执行 .\scripts\init-db.ps1。')
        }
    }
}

# ---------- 端口 ----------
$port = Get-ServerPort
$shutdownPort = Get-ShutdownPort
foreach ($item in @(@{ Port = $port; Label = 'HTTP' }, @{ Port = $shutdownPort; Label = '关闭' })) {
    if (Test-PortOpen '127.0.0.1' $item.Port) {
        $owner = Get-PortOwner $item.Port
        $ownerText = '未知进程'
        if ($owner) { $ownerText = "$($owner.Name)（PID $($owner.ProcessId)）" }
        Warn "$($item.Label)端口 $($item.Port) 已监听：$ownerText"
    } else {
        Confirmed "$($item.Label)端口 $($item.Port) 空闲"
    }
}

Write-Host ''
if ($problems -eq 0) {
    Write-Host '环境检查通过。推荐直接一键启动：' -ForegroundColor Green
    Write-Host '  .\scripts\run.ps1         # 或双击 run-backend.bat'
    Write-Host ''
    Write-Host '其他命令：'
    Write-Host '  .\scripts\check.ps1       # 状态与接口自检'
    Write-Host '  .\scripts\stop.ps1        # 停止项目专用 Tomcat'
    Write-Host '  .\scripts\init-db.ps1     # 仅在全新数据库首次部署时执行'
} else {
    Write-Host "存在 $problems 项需要处理，请按上面的提示修复后重新执行。" -ForegroundColor Yellow
}
exit $problems
