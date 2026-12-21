# 知行课堂 SmartLearning — 直播链路真实验收（server-live 8081 + ZEGO Token04）
# 用法：pwsh -File .\scripts\verify-live-chain.ps1 -CourseId 12

param(
    [string]$Api = 'http://127.0.0.1:8080',
    [string]$Live = 'http://127.0.0.1:8081',
    [string]$CourseId = '12'
)

$ErrorActionPreference = 'Stop'
$utf8 = [System.Text.Encoding]::UTF8

function Post-Json($base, $Path, $Body, $Token) {
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    $json = $Body | ConvertTo-Json -Depth 6 -Compress
    Invoke-RestMethod -Uri "$base$Path" -Method Post -Headers $headers `
        -ContentType 'application/json; charset=utf-8' -Body $utf8.GetBytes($json)
}
function Get-Json($base, $Path, $Token) {
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    Invoke-RestMethod -Uri "$base$Path" -Headers $headers -Method Get
}
function Login($identifier, $password) {
    (Post-Json $Api '/api/v1/auth/login/password' @{ identifier = $identifier; password = $password }).access_token
}

Write-Host '== 1. 直播服务健康检查 ==' -ForegroundColor Cyan
Get-Json $Live '/api/v1/live/health' | ConvertTo-Json -Compress

Write-Host '== 2. 双账号登录 ==' -ForegroundColor Cyan
$teacher = Login 'demo_teacher' 'Teacher123456'
$student = Login 'demo_student' 'Student123456'
Write-Host '教师/学生 token 获取成功'

Write-Host '== 3. 教师创建直播间 ==' -ForegroundColor Cyan
$room = Post-Json $Live '/api/v1/live/rooms' @{ courseId = $CourseId; title = "验收直播课 - $(Get-Date -Format HHmmss)" } $teacher
$room | ConvertTo-Json -Depth 5
$roomId = $room.roomId

Write-Host '== 4. 教师开播（0 -> 1）==' -ForegroundColor Cyan
$started = Post-Json $Live "/api/v1/live/rooms/$roomId/start" @{} $teacher
Write-Host "status=$($started.status) statusText=$($started.statusText) startTime=$($started.startTime)"

Write-Host '== 5. 教师推流 Token04 ==' -ForegroundColor Cyan
$pubTok = Post-Json $Live "/api/v1/live/rooms/$roomId/token?streamId=$roomId" @{} $teacher
Write-Host ("appId={0} userId={1} canPublish={2} tokenLen={3} expireAt={4}" -f $pubTok.appId, $pubTok.userId, $pubTok.canPublish, $pubTok.token.Length, $pubTok.expireAtEpochSeconds)

Write-Host '== 6. 学生拉流 Token04 ==' -ForegroundColor Cyan
$subTok = Post-Json $Live "/api/v1/live/rooms/$roomId/token" @{} $student
Write-Host ("appId={0} userId={1} canPublish={2} tokenLen={3}" -f $subTok.appId, $subTok.userId, $subTok.canPublish, $subTok.token.Length)

Write-Host '== 7. 学生查看直播间列表（应包含本房间）==' -ForegroundColor Cyan
$studentRoom = Get-Json $Live "/api/v1/live/rooms?courseId=$CourseId" $student
Write-Host ("可见房间数={0}，包含本次房间={1}" -f @($studentRoom).Count, [bool](@($studentRoom) | Where-Object { $_.roomId -eq $roomId }))

Write-Host '== 8. 弹幕：学生发消息 -> 教师读取 ==' -ForegroundColor Cyan
$msg = Post-Json $Live "/api/v1/live/rooms/$roomId/messages" @{ content = '老师你好，能听到吗？' } $student
Write-Host "messageId=$($msg.id) content=$($msg.content)"
$hist = Get-Json $Live "/api/v1/live/rooms/$roomId/messages?limit=20" $teacher
Write-Host ("历史消息条数={0}，最后一条='{1}'" -f @($hist).Count, (@($hist)[-1]).content)

Write-Host '== 9. 权限负向校验 ==' -ForegroundColor Cyan
try {
    Invoke-RestMethod -Uri "$Live/api/v1/live/rooms/$roomId/token" -Method Post | Out-Null
    Write-Host '异常：未登录也拿到了 Token' -ForegroundColor Red
} catch {
    Write-Host "未登录取 Token 已拒绝（预期）：$($_.ErrorDetails.Message)"
}
try {
    Post-Json $Live '/api/v1/live/rooms' @{ courseId = $CourseId; title = '学生越权建播' } $student | Out-Null
    Write-Host '异常：学生竟然创建了直播间' -ForegroundColor Red
} catch {
    Write-Host "学生建直播间已拒绝（预期）：$($_.ErrorDetails.Message)"
}

Write-Host '== 10. 教师结束直播（1 -> 2）==' -ForegroundColor Cyan
$ended = Post-Json $Live "/api/v1/live/rooms/$roomId/end" @{} $teacher
Write-Host "status=$($ended.status) statusText=$($ended.statusText) endTime=$($ended.endTime)"

Write-Host '== 结果 ==' -ForegroundColor Green
[pscustomobject]@{
    room_id        = $roomId
    zego_app_id    = $pubTok.appId
    publish_token  = "len=$($pubTok.token.Length)"
    play_token     = "len=$($subTok.token.Length)"
    chat_messages  = @($hist).Count
    final_status   = $ended.statusText
} | Format-List
