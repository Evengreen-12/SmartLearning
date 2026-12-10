# 知行课堂 SmartLearning — 环境 / 数据库 / 部署 / 接口 自检
# 用法（已在 PowerShell 中）：.\scripts\check.ps1

. "$PSScriptRoot\common.ps1"

Write-Host '===== 知行课堂 Java 后端自检 =====' -ForegroundColor Cyan
$problems = 0

# ---------- 基础环境 ----------
if ($script:PowerShellExe) {
    Confirmed "PowerShell: $script:PowerShellExe"
    if (-not $script:PowerShellWasInPath) {
        Warn 'powershell.exe 原本不在 PATH 中（脚本已自动补全；命令行调用请使用 run-backend.bat）'
    }
} else {
    Fail '未找到 powershell.exe'
    $problems++
}

$javaHome = Find-JavaHome
if ($javaHome) {
    $javaVersion = (& (Join-Path $javaHome 'bin\java.exe') -version 2>&1 | Select-Object -First 1)
    Confirmed "JDK: $javaHome（$javaVersion）"
} else {
    Fail '未找到 JDK'
    $problems++
}

$maven = Find-MavenCommand
if ($maven) { Confirmed "Maven: $maven" } else { Fail '未找到 Maven / mvnw'; $problems++ }

$tomcatHome = Find-TomcatHome
if ($tomcatHome) {
    $tomcatVersion = Get-TomcatVersion $tomcatHome
    if (-not $tomcatVersion) { $tomcatVersion = '版本未知' }
    Confirmed "Tomcat: $tomcatHome（$tomcatVersion）"
} else {
    if ($script:TomcatIncompatiblePaths.Count -gt 0) {
        Fail ("不兼容的 Tomcat：" + ($script:TomcatIncompatiblePaths -join '；') + '（需要 9.x）')
    } else {
        Fail '未找到 Tomcat 9.x'
    }
    $problems++
}

# ---------- 配置 ----------
if (Test-Path $ConfigPath) {
    $missing = @(Get-MissingConfigKeys)
    if ($missing.Count -eq 0) {
        Confirmed '配置文件必填项完整（未输出任何密钥）'
    } else {
        Fail ('配置缺少：' + ($missing -join ', '))
        $problems++
    }
} else {
    Fail '缺少 config/application.properties'
    $problems++
}

# ---------- 数据库 ----------
$dbHost = Get-ConfigValue 'DB_HOST'
$dbPortText = Get-ConfigValue 'DB_PORT'
$dbName = Get-ConfigValue 'DB_NAME'
$dbUser = Get-ConfigValue 'DB_USER'
if (-not $dbHost) { $dbHost = '127.0.0.1' }
if (-not $dbPortText) { $dbPortText = '3306' }
if (-not $dbName) { $dbName = 'smartlearning' }

Get-Service -Name 'MySQL*' -ErrorAction SilentlyContinue |
    ForEach-Object { Write-Host "       MySQL 服务：$($_.Name) = $($_.Status)" }

if (Test-PortOpen $dbHost ([int]$dbPortText)) {
    Confirmed "MySQL 端口可连接: $dbHost`:$dbPortText"
} else {
    Fail "MySQL 端口不可连接: $dbHost`:$dbPortText"
    $problems++
}

$mysql = Find-MysqlClient
$dbPassword = Get-ConfigValue 'DB_PASSWORD'
if ($mysql -and $dbUser -and $dbPassword) {
    $env:MYSQL_PWD = $dbPassword
    try {
        $tables = @(& $mysql -h $dbHost -P $dbPortText -u $dbUser $dbName -N -e "SHOW TABLES" 2>&1)
        if ($LASTEXITCODE -eq 0) {
            Confirmed "数据库连接成功，现有表：$($tables -join ', ')"
            $missingTables = @(Get-RequiredDatabaseTables | Where-Object { -not ($tables -contains $_) })
            if ($missingTables.Count -gt 0) {
                Fail ('缺少业务表：' + ($missingTables -join ', ') + '（全新数据库请执行 init-db.ps1）')
                $problems++
            }
            $userCount = & $mysql -h $dbHost -P $dbPortText -u $dbUser $dbName -N -e "SELECT COUNT(*) FROM users" 2>&1
            if ($LASTEXITCODE -eq 0) { Write-Host "       用户总数：$userCount（不输出任何用户隐私信息）" }
        } else {
            Fail "数据库连接失败：$($tables -join ' ')"
            $problems++
        }
    } finally {
        $env:MYSQL_PWD = $null
    }
} else {
    Warn '跳过数据库登录校验（缺少 mysql 客户端或配置未填写）'
}

# ---------- 构建与部署 ----------
if (Test-Path $TargetWar) {
    $warTime = (Get-Item $TargetWar).LastWriteTime
    Confirmed "WAR 已生成：$TargetWar（$warTime）"
    if (Test-NeedsBuild) {
        Warn '源码比 WAR 新，建议执行 run.ps1 重新构建'
    }
} else {
    Warn '尚未打包 WAR（执行 .\scripts\run.ps1）'
}

$deployedWar = Join-Path (Join-Path $TomcatBase 'webapps') 'ROOT.war'
if (Test-Path $deployedWar) {
    $time = (Get-Item $deployedWar).LastWriteTime
    Confirmed "已部署 WAR：$deployedWar（$time）"
    if (Test-NeedsDeploy) {
        Warn '已部署 WAR 与 target 中的 WAR 不一致，建议执行 run.ps1 重新部署'
    }
} else {
    Warn '尚未部署到项目专用 Tomcat'
}

# ---------- 运行状态 ----------
$port = Get-ServerPort
if (Test-PortOpen '127.0.0.1' $port) {
    $owner = Get-PortOwner $port
    if ($owner) { Write-Host "       端口 $port 占用进程：$($owner.Name)（PID $($owner.ProcessId)）" }

    $health = Get-HttpResult "http://127.0.0.1:$port/api/v1/health"
    if ($health.StatusCode -eq 200 -and $health.Body -like '*SmartLearning*') {
        Confirmed "健康检查通过：http://127.0.0.1:$port/api/v1/health"

        $dbHealth = Get-HttpResult "http://127.0.0.1:$port/api/v1/health/db"
        if ($dbHealth.StatusCode -eq 200) {
            Confirmed '数据库健康检查通过'
        } else {
            Fail '数据库健康检查失败（服务可能未连接到 MySQL）'
            $problems++
        }
    } else {
        Fail "端口 $port 已监听，但健康检查失败，请查看 tomcat-base\logs"
        $problems++
    }
} else {
    Warn "端口 $port 未监听，服务尚未启动（执行 .\scripts\run.ps1）"
}

Write-Host ''
Show-AccessAddresses

if ($problems -gt 0) {
    Write-Host "存在 $problems 项问题。" -ForegroundColor Yellow
    exit 1
}
Write-Host '自检全部通过。' -ForegroundColor Green
exit 0
