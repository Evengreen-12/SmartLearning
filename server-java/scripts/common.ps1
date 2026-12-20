# 知行课堂 SmartLearning — PowerShell 脚本公共函数
# 由 setup.ps1 / init-db.ps1 / deploy.ps1 / start.ps1 / stop.ps1 / check.ps1 / run.ps1 共同引用。

# 使用 Continue：Maven / Java 等原生命令会把正常提示写到 stderr，
# 若设为 Stop 会被 PowerShell 误判为终止错误。关键步骤均显式检查退出码。
$ErrorActionPreference = 'Continue'

$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$ConfigPath = Join-Path $ProjectRoot 'config\application.properties'
$ExampleConfigPath = Join-Path $ProjectRoot 'config\application.example.properties'
$LocalEnvPath = Join-Path $ProjectRoot 'config\local.env'
$LocalEnvExamplePath = Join-Path $ProjectRoot 'config\local.env.example'
$TomcatBase = Join-Path $ProjectRoot 'tomcat-base'
$TargetWar = Join-Path $ProjectRoot 'target\smartlearning.war'

# ----------------------------------------------------------------------
# PowerShell 自身定位：部分精简环境 PATH 中没有 powershell.exe，
# Maven Wrapper（mvnw.cmd）与子进程调用都会因此失败。
# ----------------------------------------------------------------------
function Get-PowerShellExe {
    $candidates = @(
        (Join-Path $PSHOME 'powershell.exe'),
        (Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'),
        (Join-Path $env:SystemRoot 'SysWOW64\WindowsPowerShell\v1.0\powershell.exe')
    )
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path $candidate)) { return $candidate }
    }
    $command = Get-Command powershell.exe -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }
    return $null
}

$script:PowerShellExe = Get-PowerShellExe
$script:PowerShellWasInPath = [bool](Get-Command powershell.exe -ErrorAction SilentlyContinue)
if ($script:PowerShellExe) {
    $powerShellDirectory = Split-Path $script:PowerShellExe -Parent
    if ($env:PATH -notlike "*$powerShellDirectory*") {
        $env:PATH = "$powerShellDirectory;$env:PATH"
    }
    # mvnw.cmd 通过 powershell 子进程解析自身路径，必须保证可被 PATH 找到
    $system32 = Join-Path $env:SystemRoot 'System32'
    if ((Test-Path $system32) -and ($env:PATH -notlike "*$system32*")) {
        $env:PATH = "$system32;$env:PATH"
    }
}

# ----------------------------------------------------------------------
# 配置文件读取
# ----------------------------------------------------------------------
function Read-KeyValueFile {
    param([string]$Path)
    $map = @{}
    if (Test-Path $Path) {
        Get-Content $Path -Encoding UTF8 | ForEach-Object {
            if ($_ -match '^\s*([A-Za-z0-9_\.]+)\s*=\s*(.*)$') {
                $map[$matches[1]] = $matches[2].Trim()
            }
        }
    }
    return $map
}

# 查找顺序：项目本地配置 > 系统环境变量 > 脚本自动发现（见 Find-* 函数）
function Get-LocalSetting {
    param([string]$Key)
    $local = Read-KeyValueFile $LocalEnvPath
    if ($local.ContainsKey($Key) -and $local[$Key]) { return $local[$Key] }
    $fromEnv = [Environment]::GetEnvironmentVariable($Key)
    if ($fromEnv) { return $fromEnv }
    return $null
}

# 将首次确认有效的路径写回 config/local.env（该文件已被 Git 忽略）。
# 已存在同名配置时覆盖，不产生重复行；注释模板行会被替换。
function Save-LocalSetting {
    param([string]$Key, [string]$Value)
    if ([string]::IsNullOrWhiteSpace($Value)) { return }

    if (-not (Test-Path $LocalEnvPath)) {
        if (Test-Path $LocalEnvExamplePath) {
            Copy-Item $LocalEnvExamplePath $LocalEnvPath -Force
        } else {
            New-Item -ItemType File -Path $LocalEnvPath -Force | Out-Null
        }
    }

    $pattern = '^\s*#?\s*' + [regex]::Escape($Key) + '\s*='
    $lines = @(Get-Content $LocalEnvPath -Encoding UTF8)
    $output = New-Object System.Collections.Generic.List[string]
    $written = $false
    foreach ($line in $lines) {
        if ($line -match $pattern) {
            if (-not $written) {
                $output.Add("$Key=$Value")
                $written = $true
            }
        } else {
            $output.Add($line)
        }
    }
    if (-not $written) { $output.Add("$Key=$Value") }

    [IO.File]::WriteAllLines($LocalEnvPath, $output, (New-Object System.Text.UTF8Encoding($false)))
}

function Get-ConfigMap {
    return Read-KeyValueFile $ConfigPath
}

function Get-ConfigValue {
    param([string]$Key)
    $map = Get-ConfigMap
    if ($map.ContainsKey($Key) -and $map[$Key]) { return $map[$Key] }
    $fromEnv = [Environment]::GetEnvironmentVariable($Key)
    if ($fromEnv) { return $fromEnv }
    return $null
}

function Get-ServerPort {
    $value = Get-LocalSetting 'SERVER_PORT'
    if (-not $value) { $value = '8080' }
    return [int]$value
}

function Get-ShutdownPort {
    $value = Get-LocalSetting 'SERVER_SHUTDOWN_PORT'
    if (-not $value) { $value = '8055' }
    return [int]$value
}

# ----------------------------------------------------------------------
# 常见开发软件安装位置（有界扫描，不做全盘递归）
# ----------------------------------------------------------------------
function Get-DevRoots {
    if ($script:DevRootsCache) { return $script:DevRootsCache }

    $roots = New-Object System.Collections.Generic.List[string]
    foreach ($path in @($env:ProgramFiles, ${env:ProgramFiles(x86)}, $env:USERPROFILE)) {
        if ($path -and (Test-Path $path)) { $roots.Add($path) }
    }

    $drives = Get-PSDrive -PSProvider FileSystem -ErrorAction SilentlyContinue |
        Where-Object { $_.Root -match '^[A-Za-z]:\\$' }
    foreach ($drive in $drives) {
        $root = $drive.Root
        if (-not (Test-Path $root)) { continue }
        $roots.Add($root)
        $devDirectories = Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -match '^(software|tools|dev|develop|development|apps|applications|environment|programs|java|jdks?)$' }
        foreach ($directory in $devDirectories) { $roots.Add($directory.FullName) }
    }

    $script:DevRootsCache = @($roots | Select-Object -Unique)
    return $script:DevRootsCache
}

function Find-JavaHome {
    $candidate = Get-LocalSetting 'JAVA_HOME'
    if ($candidate -and (Test-Path (Join-Path $candidate 'bin\java.exe'))) { return $candidate }

    $command = Get-Command java -ErrorAction SilentlyContinue
    if ($command) {
        $bin = Split-Path $command.Source -Parent
        $javaHomePath = Split-Path $bin -Parent
        if (Test-Path (Join-Path $javaHomePath 'bin\java.exe')) { return $javaHomePath }
    }

    # 常见 JDK 安装目录（只在已识别的开发目录下一层查找）
    foreach ($root in (Get-DevRoots)) {
        $directories = Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -match '^(jdk|jdk-|openjdk|graalvm|zulu|corretto|temurin)' }
        foreach ($directory in $directories) {
            if (Test-Path (Join-Path $directory.FullName 'bin\java.exe')) { return $directory.FullName }
        }
    }
    return $null
}

function Find-MavenCommand {
    $wrapper = Join-Path $ProjectRoot 'mvnw.cmd'
    if (Test-Path $wrapper) { return $wrapper }

    $mavenHome = Get-LocalSetting 'MAVEN_HOME'
    if ($mavenHome -and (Test-Path (Join-Path $mavenHome 'bin\mvn.cmd'))) {
        return (Join-Path $mavenHome 'bin\mvn.cmd')
    }
    $command = Get-Command mvn -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }
    return $null
}

# ----------------------------------------------------------------------
# Tomcat 发现与版本校验（本项目只能运行在 Tomcat 9.x / javax.servlet）
# ----------------------------------------------------------------------
function Test-TomcatDirectory {
    param([string]$Path)
    return (Test-Path (Join-Path $Path 'bin\catalina.bat'))
}

function Get-TomcatVersion {
    param([string]$TomcatHomePath)
    $notes = Join-Path $TomcatHomePath 'RELEASE-NOTES'
    if (Test-Path $notes) {
        $match = Select-String -Path $notes -Pattern 'Apache Tomcat Version\s+([0-9][0-9A-Za-z\.\-]*)' -ErrorAction SilentlyContinue |
            Select-Object -First 1
        if ($match -and $match.Matches.Count -gt 0) {
            return $match.Matches[0].Groups[1].Value
        }
    }
    $jar = Join-Path $TomcatHomePath 'lib\catalina.jar'
    if (Test-Path $jar) {
        try {
            Add-Type -AssemblyName System.IO.Compression.FileSystem -ErrorAction SilentlyContinue
            $archive = [System.IO.Compression.ZipFile]::OpenRead($jar)
            $entry = $archive.Entries | Where-Object { $_.FullName -eq 'META-INF/MANIFEST.MF' } | Select-Object -First 1
            if ($entry) {
                $reader = New-Object System.IO.StreamReader($entry.Open())
                $text = $reader.ReadToEnd()
                $reader.Close()
                if ($text -match 'Implementation-Version:\s*([0-9][0-9\.]*)') {
                    $archive.Dispose()
                    return $matches[1]
                }
            }
            $archive.Dispose()
        } catch {
            # 版本读取失败时视为未知版本，由调用方决定是否可用
        }
    }
    return $null
}

function Get-TomcatCandidates {
    $found = New-Object System.Collections.Generic.List[string]
    $seen = @{}

    $searchRoots = @()
    $searchRoots += (Join-Path $ProjectRoot '.runtime')
    $searchRoots += (Join-Path $ProjectRoot 'tools')
    $searchRoots += (Get-DevRoots)
    $searchRoots += (Join-Path $env:USERPROFILE 'apache-tomcat')

    foreach ($root in ($searchRoots | Where-Object { $_ -and (Test-Path $_) } | Select-Object -Unique)) {
        $directories = Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -like 'apache-tomcat*' }
        foreach ($directory in $directories) {
            $candidates = @($directory.FullName)
            # 兼容压缩包解压后多一层同名目录的结构
            $nested = Get-ChildItem $directory.FullName -Directory -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -like 'apache-tomcat*' }
            foreach ($child in $nested) { $candidates += $child.FullName }

            foreach ($candidate in $candidates) {
                if ((Test-TomcatDirectory $candidate) -and -not $seen.ContainsKey($candidate.ToLower())) {
                    $seen[$candidate.ToLower()] = $true
                    $found.Add($candidate)
                }
            }
        }
    }
    return $found
}

$script:TomcatIncompatiblePaths = @()

function Find-TomcatHome {
    $configured = Get-LocalSetting 'CATALINA_HOME'
    if ($configured -and (Test-TomcatDirectory $configured)) {
        $version = Get-TomcatVersion $configured
        if (-not $version -or $version -match '^9\.') { return $configured }
    }

    $candidates = New-Object System.Collections.Generic.List[string]
    $seen = @{}
    foreach ($path in @($configured) + @(Get-TomcatCandidates)) {
        if (-not $path) { continue }
        if (-not (Test-TomcatDirectory $path)) { continue }
        $key = $path.ToLower()
        if ($seen.ContainsKey($key)) { continue }
        $seen[$key] = $true
        $candidates.Add($path)
    }

    $compatible = New-Object System.Collections.Generic.List[object]
    $incompatible = New-Object System.Collections.Generic.List[string]
    foreach ($path in $candidates) {
        $version = Get-TomcatVersion $path
        if (-not $version -or $version -match '^9\.') {
            $compatible.Add([pscustomobject]@{ Path = $path; Version = $version })
        } else {
            $incompatible.Add("$path (v$version)")
        }
    }
    $script:TomcatIncompatiblePaths = $incompatible.ToArray()

    if ($compatible.Count -eq 0) { return $null }
    if ($compatible.Count -eq 1) { return $compatible[0].Path }

    # 多个 Tomcat 9：选择版本号最高者，并提示可写入 local.env 固定
    $sorted = $compatible | Sort-Object -Descending {
        try { [version]$_.Version } catch { [version]'0.0' }
    }
    Warn "检测到多个 Tomcat 9 实例，本次使用版本最高者：$($sorted[0].Path)"
    return $sorted[0].Path
}

function Find-MysqlClient {
    $candidate = Get-LocalSetting 'MYSQL_CLIENT'
    if ($candidate -and (Test-Path $candidate)) { return $candidate }
    $command = Get-Command mysql -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }

    foreach ($root in (Get-DevRoots)) {
        $directories = Get-ChildItem $root -Directory -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -like 'mysql*' }
        foreach ($directory in $directories) {
            $candidates = @(
                (Join-Path $directory.FullName 'bin\mysql.exe'),
                (Join-Path $directory.FullName 'mysql.exe')
            )
            $nested = Get-ChildItem $directory.FullName -Directory -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -like 'mysql*' }
            foreach ($child in $nested) { $candidates += (Join-Path $child.FullName 'bin\mysql.exe') }
            foreach ($path in $candidates) {
                if (Test-Path $path) { return $path }
            }
        }
    }
    return $null
}

# ----------------------------------------------------------------------
# 端口 / HTTP / 进程
# ----------------------------------------------------------------------
function Test-PortOpen {
    param([string]$HostName, [int]$Port)
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect($HostName, $Port, $null, $null)
        if ($async.AsyncWaitHandle.WaitOne(1000)) {
            $client.EndConnect($async)
            return $true
        }
        return $false
    } catch {
        return $false
    } finally {
        $client.Close()
    }
}

function Get-PortOwner {
    param([int]$Port)
    $connection = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if (-not $connection) { return $null }
    $process = Get-Process -Id $connection.OwningProcess -ErrorAction SilentlyContinue
    if ($process) {
        return [pscustomobject]@{ ProcessId = $process.Id; Name = $process.ProcessName; Path = $process.Path }
    }
    return [pscustomobject]@{ ProcessId = $connection.OwningProcess; Name = 'unknown'; Path = $null }
}

# 使用 HttpWebRequest 并显式禁用代理：本机系统代理会把 127.0.0.1 请求转发出去
# 导致健康检查误报 502。所有脚本内部 HTTP 检查都必须走这里。
function Get-HttpResult {
    param([string]$Url, [int]$TimeoutSeconds = 5)
    try {
        $request = [System.Net.HttpWebRequest]::Create($Url)
        $request.Proxy = $null
        $request.Timeout = $TimeoutSeconds * 1000
        $request.ReadWriteTimeout = $TimeoutSeconds * 1000
        $request.AllowAutoRedirect = $true
        $request.UserAgent = 'SmartLearning-DeployScript'
        $response = $request.GetResponse()
        $reader = New-Object System.IO.StreamReader($response.GetResponseStream())
        $body = $reader.ReadToEnd()
        $reader.Close()
        $status = [int]$response.StatusCode
        $response.Close()
        return [pscustomobject]@{ StatusCode = $status; Body = $body; Error = $null }
    } catch [System.Net.WebException] {
        if ($_.Exception.Response) {
            try {
                $response = $_.Exception.Response
                $reader = New-Object System.IO.StreamReader($response.GetResponseStream())
                $body = $reader.ReadToEnd()
                $reader.Close()
                $status = [int]$response.StatusCode
                $response.Close()
                return [pscustomobject]@{ StatusCode = $status; Body = $body; Error = $_.Exception.Message }
            } catch {
                # 读取错误响应失败时按不可用处理
            }
        }
        return [pscustomobject]@{ StatusCode = 0; Body = ''; Error = $_.Exception.Message }
    } catch {
        return [pscustomobject]@{ StatusCode = 0; Body = ''; Error = $_.Exception.Message }
    }
}

function Test-HealthEndpoint {
    param([string]$Url)
    $result = Get-HttpResult $Url
    return ($result.StatusCode -eq 200)
}

function Test-BackendIdentity {
    param([int]$Port)
    $result = Get-HttpResult "http://127.0.0.1:$Port/api/v1/health"
    if ($result.StatusCode -ne 200) { return $false }
    return ($result.Body -like '*SmartLearning*')
}

# ----------------------------------------------------------------------
# 配置校验（只报告缺失项名称，绝不输出配置值）
# ----------------------------------------------------------------------
function Get-MissingConfigKeys {
    $map = Get-ConfigMap
    $required = @('DB_HOST', 'DB_PORT', 'DB_NAME', 'DB_USER', 'DB_PASSWORD',
        'JWT_SECRET_KEY', 'OTP_SECRET_KEY')
    $missing = @()
    foreach ($key in $required) {
        if (-not $map.ContainsKey($key) -or [string]::IsNullOrWhiteSpace($map[$key])) {
            $missing += $key
        }
    }
    return $missing
}

function Assert-ConfigReady {
    if (-not (Test-Path $ConfigPath)) {
        Copy-Item $ExampleConfigPath $ConfigPath
        throw ("未找到 config/application.properties，已从模板生成。" +
            "请填写 DB_PASSWORD、JWT_SECRET_KEY、OTP_SECRET_KEY 等必填项后重新执行。")
    }
    $missing = @(Get-MissingConfigKeys)
    if ($missing.Count -gt 0) {
        throw ("配置不完整，缺少：" + ($missing -join ', ') +
            "。请编辑 config/application.properties（该文件已被 Git 忽略）。")
    }
    $map = Get-ConfigMap
    if ($map['JWT_SECRET_KEY'].Length -lt 32) {
        throw 'JWT_SECRET_KEY 长度必须不少于 32 字符（HS256 安全要求）。'
    }
    if ($map['OTP_SECRET_KEY'].Length -lt 16) {
        throw 'OTP_SECRET_KEY 长度必须不少于 16 字符。'
    }
}

function Get-RequiredDatabaseTables {
    return @('users', 'email_verification_codes', 'auth_sessions')
}

# 返回数据库表检查结果：无法检查（未安装 mysql 客户端或配置不全）时返回 $null；
# 否则返回对象 { Checked = $true; Missing = @(缺失表名) }。
function Get-DatabaseTableStatus {
    $mysql = Find-MysqlClient
    $map = Get-ConfigMap
    if (-not $mysql -or -not $map['DB_USER'] -or -not $map['DB_PASSWORD']) { return $null }

    $dbHost = $map['DB_HOST']; if (-not $dbHost) { $dbHost = '127.0.0.1' }
    $dbPort = $map['DB_PORT']; if (-not $dbPort) { $dbPort = '3306' }
    $dbName = $map['DB_NAME']; if (-not $dbName) { $dbName = 'smartlearning' }

    $env:MYSQL_PWD = $map['DB_PASSWORD']
    try {
        $query = "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA='" + $dbName +
            "' AND TABLE_NAME IN ('users','email_verification_codes','auth_sessions')"
        $existing = @(& $mysql -h $dbHost -P $dbPort -u $map['DB_USER'] $dbName -N -e $query 2>&1)
        if ($LASTEXITCODE -ne 0) { return $null }
        $missing = @()
        foreach ($table in (Get-RequiredDatabaseTables)) {
            if (-not ($existing -contains $table)) { $missing += $table }
        }
        return [pscustomobject]@{ Checked = $true; Missing = @($missing) }
    } finally {
        $env:MYSQL_PWD = $null
    }
}

# ----------------------------------------------------------------------
# 项目专用 Tomcat 实例（CATALINA_BASE）与 WAR 部署
# ----------------------------------------------------------------------
function Initialize-TomcatBase {
    param([string]$TomcatHome)
    foreach ($directory in @('webapps', 'logs', 'temp', 'work')) {
        $path = Join-Path $TomcatBase $directory
        if (-not (Test-Path $path)) { New-Item -ItemType Directory -Path $path -Force | Out-Null }
    }

    $confTarget = Join-Path $TomcatBase 'conf'
    if (-not (Test-Path (Join-Path $confTarget 'server.xml'))) {
        if (Test-Path $confTarget) { Remove-Item $confTarget -Recurse -Force }
        Copy-Item (Join-Path $TomcatHome 'conf') $TomcatBase -Recurse -Force
        Confirmed '已创建项目专用 CATALINA_BASE 配置'
    }

    $serverXml = Join-Path $confTarget 'server.xml'
    if (Test-Path $serverXml) {
        $port = Get-ServerPort
        $shutdownPort = Get-ShutdownPort
        $content = [IO.File]::ReadAllText($serverXml)
        $content = $content -replace '<Server port="[^"]*"', ('<Server port="' + $shutdownPort + '"')
        $content = $content -replace '(<Connector port=")\d+(" protocol="HTTP/1.1")', ('${1}' + $port + '${2}')
        [IO.File]::WriteAllText($serverXml, $content, (New-Object System.Text.UTF8Encoding($false)))
    }
}

function Publish-WarToTomcatBase {
    param([string]$WarPath)
    $webapps = Join-Path $TomcatBase 'webapps'
    if (-not (Test-Path $webapps)) { New-Item -ItemType Directory -Path $webapps -Force | Out-Null }

    # 删除旧的解压目录与 JSP/类缓存，确保不会继续运行过期代码
    $rootDirectory = Join-Path $webapps 'ROOT'
    if (Test-Path $rootDirectory) { Remove-Item $rootDirectory -Recurse -Force }
    $workRoot = Join-Path $TomcatBase 'work\Catalina\localhost\ROOT'
    if (Test-Path $workRoot) { Remove-Item $workRoot -Recurse -Force }

    Copy-Item $WarPath (Join-Path $webapps 'ROOT.war') -Force
    Confirmed 'WAR 已部署到 tomcat-base\webapps\ROOT.war'
}

function Stop-ProjectTomcat {
    param([int]$WaitSeconds = 20)
    $port = Get-ServerPort
    $shutdownPort = Get-ShutdownPort
    if (-not (Test-PortOpen '127.0.0.1' $port) -and -not (Test-PortOpen '127.0.0.1' $shutdownPort)) {
        return $true
    }
    if (-not (Test-Path (Join-Path $TomcatBase 'conf'))) { return $false }

    $tomcatHome = Find-TomcatHome
    if (-not $tomcatHome) { return $false }

    $javaHome = Find-JavaHome
    if ($javaHome) { $env:JAVA_HOME = $javaHome }
    $env:CATALINA_HOME = $tomcatHome
    $env:CATALINA_BASE = $TomcatBase

    Write-Host "正在停止项目专用 Tomcat（关闭端口 $shutdownPort）..." -ForegroundColor Cyan
    Start-Process -FilePath (Join-Path $tomcatHome 'bin\shutdown.bat') -WindowStyle Hidden -Wait

    for ($i = 0; $i -lt $WaitSeconds; $i++) {
        Start-Sleep -Seconds 1
        if (-not (Test-PortOpen '127.0.0.1' $port)) { return $true }
    }
    return (-not (Test-PortOpen '127.0.0.1' $port))
}

# ----------------------------------------------------------------------
# 构建新鲜度判断
# ----------------------------------------------------------------------
function Get-NewestSourceTime {
    $items = New-Object System.Collections.Generic.List[System.IO.FileInfo]
    $pom = Get-Item (Join-Path $ProjectRoot 'pom.xml') -ErrorAction SilentlyContinue
    if ($pom) { $items.Add($pom) }
    foreach ($sourceDirectory in @('src')) {
        $path = Join-Path $ProjectRoot $sourceDirectory
        if (Test-Path $path) {
            Get-ChildItem $path -Recurse -File -ErrorAction SilentlyContinue | ForEach-Object { $items.Add($_) }
        }
    }
    if ($items.Count -eq 0) { return [DateTime]::MinValue }
    return ($items | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime
}

function Test-NeedsBuild {
    if (-not (Test-Path $TargetWar)) { return $true }
    $warTime = (Get-Item $TargetWar).LastWriteTime
    return ((Get-NewestSourceTime) -gt $warTime)
}

function Test-NeedsDeploy {
    $deployedWar = Join-Path (Join-Path $TomcatBase 'webapps') 'ROOT.war'
    if (-not (Test-Path $TargetWar)) { return $false }
    if (-not (Test-Path $deployedWar)) { return $true }
    $targetHash = (Get-FileHash $TargetWar -Algorithm SHA256).Hash
    $deployedHash = (Get-FileHash $deployedWar -Algorithm SHA256).Hash
    return ($targetHash -ne $deployedHash)
}

function Show-TomcatLogTail {
    param([int]$Lines = 30)
    $log = Get-ChildItem (Join-Path $TomcatBase 'logs') -Filter 'catalina*.log' -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($log) {
        Write-Host "---- $($log.Name) 最后 $Lines 行 ----"
        Get-Content $log.FullName -Tail $Lines | ForEach-Object { Write-Host $_ }
    }
}

function ConvertTo-PsSingleQuoted {
    param([string]$Value)
    return "'" + $Value.Replace("'", "''") + "'"
}

# 生成 tomcat-base\run-tomcat.ps1，并通过 WMI 以独立进程启动，
# 这样关闭当前终端 / 结束父进程不会连带停止后端。
# 若 WMI 不可用则返回 $false，由调用方回退到 Start-Process。
function Start-DetachedTomcatProcess {
    param([string]$TomcatHome, [string]$JavaHome)
    if (-not $script:PowerShellExe) { return $false }

    $launcher = Join-Path $TomcatBase 'run-tomcat.ps1'
    $options = '-Dsmartlearning.config="' + $ConfigPath + '" -Dfile.encoding=UTF-8'
    $launcherLines = @(
        ('$env:JAVA_HOME = ' + (ConvertTo-PsSingleQuoted $JavaHome)),
        ('$env:CATALINA_HOME = ' + (ConvertTo-PsSingleQuoted $TomcatHome)),
        ('$env:CATALINA_BASE = ' + (ConvertTo-PsSingleQuoted $TomcatBase)),
        ('$env:CATALINA_OPTS = ' + (ConvertTo-PsSingleQuoted $options)),
        '& (Join-Path $env:CATALINA_HOME "bin\catalina.bat") run'
    )
    [IO.File]::WriteAllText($launcher, ($launcherLines -join "`r`n"),
        (New-Object System.Text.UTF8Encoding($true)))

    $commandLine = '"' + $script:PowerShellExe + '" -NoProfile -ExecutionPolicy Bypass -File "' + $launcher + '"'
    try {
        $result = Invoke-CimMethod -ClassName Win32_Process -MethodName Create -Arguments @{
            CommandLine = $commandLine
            CurrentDirectory = $TomcatBase
        }
        if ($result -and $result.ReturnValue -eq 0 -and $result.ProcessId) { return $true }
    } catch {
        # WMI 被安全软件拦截时静默回退
    }
    return $false
}

# 启动项目专用 Tomcat，并等待应用与数据库健康检查通过。
# 成功返回 $true；失败打印日志末尾并返回 $false。
function Start-ProjectTomcat {
    param([string]$TomcatHome, [string]$JavaHome, [int]$WaitSeconds = 90)
    $port = Get-ServerPort
    Initialize-TomcatBase $TomcatHome

    $env:JAVA_HOME = $JavaHome
    $env:CATALINA_HOME = $TomcatHome
    $env:CATALINA_BASE = $TomcatBase
    $env:CATALINA_OPTS = "-Dsmartlearning.config=`"$ConfigPath`" -Dfile.encoding=UTF-8"

    Write-Host "启动项目专用 Tomcat（CATALINA_BASE=$TomcatBase，端口 $port）..." -ForegroundColor Cyan
    if (-not (Start-DetachedTomcatProcess -TomcatHome $TomcatHome -JavaHome $JavaHome)) {
        Start-Process -FilePath (Join-Path $TomcatHome 'bin\catalina.bat') `
            -ArgumentList 'run' -WorkingDirectory $TomcatHome -WindowStyle Hidden
    }

    $healthy = $false
    for ($i = 0; $i -lt $WaitSeconds; $i++) {
        Start-Sleep -Seconds 1
        if (Test-PortOpen '127.0.0.1' $port) {
            $result = Get-HttpResult "http://127.0.0.1:$port/api/v1/health"
            if ($result.StatusCode -eq 200 -and $result.Body -like '*SmartLearning*') {
                $healthy = $true
                break
            }
        }
    }
    if (-not $healthy) {
        Fail '服务启动失败或健康检查超时。'
        Show-TomcatLogTail 30
        return $false
    }

    Confirmed '应用已启动，正在检查数据库连接...'
    for ($i = 0; $i -lt 20; $i++) {
        $result = Get-HttpResult "http://127.0.0.1:$port/api/v1/health/db"
        if ($result.StatusCode -eq 200) { return $true }
        Start-Sleep -Seconds 1
    }
    Fail '数据库健康检查失败（服务已启动，但 JDBC 连接不可用）。'
    Show-TomcatLogTail 30
    return $false
}

# ----------------------------------------------------------------------
# 输出辅助
# ----------------------------------------------------------------------
function Confirmed([string]$Message) {
    Write-Host "[OK]   $Message" -ForegroundColor Green
}

function Warn([string]$Message) {
    Write-Host "[WARN] $Message" -ForegroundColor Yellow
}

function Fail([string]$Message) {
    Write-Host "[FAIL] $Message" -ForegroundColor Red
}

function Get-LanAddresses {
    $addresses = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object {
            $_.IPAddress -ne '127.0.0.1' -and
            $_.IPAddress -notlike '169.254.*' -and
            $_.PrefixOrigin -ne 'WellKnown'
        } |
        Select-Object -ExpandProperty IPAddress
    return $addresses
}

function Show-AccessAddresses {
    $port = Get-ServerPort
    Write-Host ''
    Write-Host "本机访问：        http://127.0.0.1:$port/"
    Write-Host "Android 模拟器：  http://10.0.2.2:$port/"
    foreach ($address in Get-LanAddresses) {
        Write-Host "局域网 / 真机：   http://$address`:$port/"
    }
    Write-Host "健康检查：        http://127.0.0.1:$port/api/v1/health"
    Write-Host "数据库检查：      http://127.0.0.1:$port/api/v1/health/db"
}
