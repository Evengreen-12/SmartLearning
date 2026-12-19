# 知行课堂 SmartLearning — 初始化 / 升级数据库（使用迁移账号，可重复执行）
# 用法（已在 PowerShell 中）：.\scripts\init-db.ps1
#
# 安全说明：
#   * 只执行 CREATE TABLE IF NOT EXISTS 与 INSERT ... WHERE NOT EXISTS；
#   * 不执行 DROP DATABASE / TRUNCATE / DELETE，不会清空已有数据；
#   * 可重复执行，适合队友首次部署或后续升级表结构。

. "$PSScriptRoot\common.ps1"

$mysql = Find-MysqlClient
if (-not $mysql) {
    throw '未找到 mysql 命令行客户端，请安装 MySQL 客户端或在 config/local.env 中设置 MYSQL_CLIENT。'
}

$dbHost = Get-ConfigValue 'DB_HOST'
$dbPort = Get-ConfigValue 'DB_PORT'
$dbName = Get-ConfigValue 'DB_NAME'
$migrationUser = Get-ConfigValue 'DB_MIGRATION_USER'
$migrationPassword = Get-ConfigValue 'DB_MIGRATION_PASSWORD'
if (-not $dbHost) { $dbHost = '127.0.0.1' }
if (-not $dbPort) { $dbPort = '3306' }
if (-not $dbName) { $dbName = 'smartlearning' }
if (-not $migrationUser -or -not $migrationPassword) {
    throw '请在 config/application.properties 中配置 DB_MIGRATION_USER / DB_MIGRATION_PASSWORD。'
}
if ($dbName -in @('mysql', 'information_schema', 'performance_schema', 'sys')) {
    throw "拒绝在系统数据库 $dbName 上执行初始化，请检查 DB_NAME。"
}

$env:MYSQL_PWD = $migrationPassword
$previousEncoding = $OutputEncoding
$OutputEncoding = New-Object System.Text.UTF8Encoding($false)
try {
    Write-Host "目标数据库：$dbHost`:$dbPort / $dbName" -ForegroundColor Cyan
    $existingTables = @(& $mysql --default-character-set=utf8mb4 -h $dbHost -P $dbPort -u $migrationUser $dbName -N -e "SHOW TABLES" 2>&1)
    if ($LASTEXITCODE -ne 0) {
        throw ("无法连接数据库 $dbName。请确认数据库已创建，且迁移账号有权限：" +
            ($existingTables -join ' '))
    }
    if ($existingTables.Count -gt 0) {
        Write-Host "现有表：$($existingTables -join ', ')" -ForegroundColor Cyan
        Write-Host '将只补齐缺失的表与演示数据，不会删除或修改已有数据。' -ForegroundColor Yellow
    }

    # 用 cmd 输入重定向把 SQL 文件原样交给 mysql：
    # PowerShell 管道会按本地代码页重新编码，导致中文被替换为 '?'，因此不能直接管道。
    function Invoke-SqlFile([string]$path) {
        $cmdLine = '"' + $mysql + '" --default-character-set=utf8mb4 -h ' + $dbHost +
            ' -P ' + $dbPort + ' -u ' + $migrationUser + ' ' + $dbName + ' < "' + $path + '"'
        & cmd /c $cmdLine
        if ($LASTEXITCODE -ne 0) {
            throw "执行 $([System.IO.Path]::GetFileName($path)) 失败。"
        }
    }

    Write-Host '===== 执行 schema.sql（CREATE TABLE IF NOT EXISTS，安全重复执行）=====' -ForegroundColor Cyan
    Invoke-SqlFile (Join-Path $ProjectRoot 'database\schema.sql')

    $migrationsDir = Join-Path $ProjectRoot 'database\migrations'
    if (Test-Path $migrationsDir) {
        $migrationFiles = Get-ChildItem -Path $migrationsDir -Filter 'V*.sql' | Sort-Object Name
        foreach ($file in $migrationFiles) {
            Write-Host "===== 执行迁移 $($file.Name)（CREATE TABLE IF NOT EXISTS）=====" -ForegroundColor Cyan
            Invoke-SqlFile $file.FullName
        }
    }

    Write-Host '===== 写入本地演示数据 seed.sql（INSERT ... WHERE NOT EXISTS）=====' -ForegroundColor Cyan
    Invoke-SqlFile (Join-Path $ProjectRoot 'database\seed.sql')

    Write-Host '===== 当前数据库版本 =====' -ForegroundColor Cyan
    & $mysql --default-character-set=utf8mb4 -h $dbHost -P $dbPort -u $migrationUser $dbName -e "SELECT version, description, applied_at FROM schema_migrations ORDER BY version"
} finally {
    $env:MYSQL_PWD = $null
    $OutputEncoding = $previousEncoding
}

Confirmed '数据库初始化 / 升级完成（未删除任何已有数据）。'
Write-Host '公开演示账号（仅限本地开发环境）：'
Write-Host '  学生 demo_student / Student123456'
Write-Host '  教师 demo_teacher / Teacher123456'
