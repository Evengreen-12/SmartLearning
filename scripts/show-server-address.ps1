# 显示当前局域网服务器地址，并自检两个服务是否可用
# 用法：双击同目录下的「查看服务器地址.bat」，或在 PowerShell 里执行本脚本

$ErrorActionPreference = 'SilentlyContinue'

Write-Host "==== 知行课堂 服务器地址检查 ====" -ForegroundColor Cyan

# 取默认路由所在网卡的 IPv4（跳过 WSL / VMware / Hyper-V 等虚拟网卡）
$route = Get-NetRoute -DestinationPrefix "0.0.0.0/0" | Sort-Object RouteMetric | Select-Object -First 1
$ip = $null
if ($route) {
    $ip = Get-NetIPAddress -AddressFamily IPv4 -InterfaceIndex $route.ifIndex |
        Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" } |
        Select-Object -First 1 -ExpandProperty IPAddress
}

if (-not $ip) {
    Write-Host "未找到可用的局域网 IP，请先连接 Wi-Fi 或热点。" -ForegroundColor Red
    Read-Host "按回车退出"
    exit 1
}

$wifi = (netsh wlan show interfaces | Select-String "^\s*SSID\s*:" | Select-Object -First 1) -replace ".*:\s*", ""

Write-Host "当前 Wi-Fi : $wifi"
Write-Host "本机 IP    : $ip"
Write-Host ""
Write-Host "业务服务器地址（填到 App 的『业务服务器』）：" -ForegroundColor Green
Write-Host "  http://${ip}:8080/"
Write-Host "直播服务器地址（填到 App 的『直播服务器』）：" -ForegroundColor Green
Write-Host "  http://${ip}:8081/"
Write-Host ""
Write-Host "手机浏览器可先访问下面这个地址做连通性测试：" -ForegroundColor Yellow
Write-Host "  http://${ip}:8080/api/v1/health"
Write-Host ""

foreach ($p in 8080, 8081) {
    try {
        $client = New-Object System.Net.Sockets.TcpClient
        $ok = $client.ConnectAsync("127.0.0.1", $p).Wait(2000)
        if ($ok -and $client.Connected) {
            Write-Host ("服务 {0} 状态：端口已监听（正常）" -f $p) -ForegroundColor Green
        } else {
            Write-Host ("服务 {0} 状态：端口未监听，请先运行 scripts\start-all.ps1" -f $p) -ForegroundColor Red
        }
        $client.Close()
    } catch {
        Write-Host ("服务 {0} 状态：端口未监听，请先运行 scripts\start-all.ps1" -f $p) -ForegroundColor Red
    }
}

Write-Host ""
Write-Host "提示：电脑换 Wi-Fi / 重连热点后 IP 会变，重新运行本脚本即可拿到新地址。" -ForegroundColor DarkGray
Read-Host "按回车关闭"
