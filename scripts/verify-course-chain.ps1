# 知行课堂 SmartLearning — 课程教学链路真实验收脚本（教师建课→上传视频→发布→学生订阅观看→进度落库）
# 用法：pwsh -File .\scripts\verify-course-chain.ps1 [-BaseUrl http://127.0.0.1:8080]

param(
    [string]$BaseUrl = 'http://127.0.0.1:8080',
    [string]$VideoPath = 'D:\AndroidProjects\SmartLearning\server-java\tomcat-base\videos\5\d385b196-99c4-4ff2-b143-ca739c7736c6.mp4'
)

$ErrorActionPreference = 'Stop'
$utf8 = [System.Text.Encoding]::UTF8

function Post-Json($Path, $Body, $Token) {
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    $json = $Body | ConvertTo-Json -Depth 6 -Compress
    Invoke-RestMethod -Uri "$BaseUrl$Path" -Method Post -Headers $headers `
        -ContentType 'application/json; charset=utf-8' -Body $utf8.GetBytes($json)
}

function Get-Json($Path, $Token) {
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    Invoke-RestMethod -Uri "$BaseUrl$Path" -Headers $headers -Method Get
}

function Login($identifier, $password) {
    (Post-Json '/api/v1/auth/login/password' @{ identifier = $identifier; password = $password }).access_token
}

Write-Host '== 1. 双账号登录 ==' -ForegroundColor Cyan
$teacher = Login 'demo_teacher' 'Teacher123456'
$student = Login 'demo_student' 'Student123456'
Write-Host "teacher token 长度=$($teacher.Length)  student token 长度=$($student.Length)"

Write-Host '== 2. 教师建课（带封面外链）==' -ForegroundColor Cyan
$runTag = Get-Date -Format 'HHmmss'
$courseBody = @{
    title       = ("Android移动应用开发验收课程 - " + $runTag)
    summary     = '用于端到端验收：建课、章节、课时、视频上传、发布、订阅、播放、进度回写。'
    category_id = 3
    difficulty  = 'intermediate'
    cover_url   = 'https://picsum.photos/seed/smartlearning-accept/400/225'
}
$courseId = (Post-Json '/api/v1/teacher/courses' $courseBody $teacher).id
Write-Host "course_id = $courseId"

Write-Host '== 3. 建章节与课时 ==' -ForegroundColor Cyan
$chapterId = (Post-Json "/api/v1/teacher/courses/$courseId/chapters" @{ title = '第一章 环境与工程结构' } $teacher).id
$lesson1 = (Post-Json "/api/v1/teacher/chapters/$chapterId/lessons" @{ title = '1.1 开发环境搭建'; duration_seconds = 180; description = 'JDK、Gradle、模拟器' } $teacher).id
$lesson2 = (Post-Json "/api/v1/teacher/chapters/$chapterId/lessons" @{ title = '1.2 第一个 Compose 页面'; duration_seconds = 240; description = '声明式 UI 初体验' } $teacher).id
Write-Host "chapter=$chapterId lesson1=$lesson1 lesson2=$lesson2"

Write-Host '== 4. 上传课时视频（真实 multipart）==' -ForegroundColor Cyan
if (-not (Test-Path $VideoPath)) { throw "测试视频不存在：$VideoPath" }
$videoSize = (Get-Item $VideoPath).Length
Write-Host ("视频大小 = {0:N0} 字节" -f $videoSize)
$form = @{
    file             = Get-Item $VideoPath
    duration_seconds = '180'
}
$upload = Invoke-RestMethod -Uri "$BaseUrl/api/v1/teacher/lessons/$lesson1/videos/upload" -Method Post `
    -Headers @{ Authorization = "Bearer $teacher" } -Form $form
$upload | ConvertTo-Json -Depth 5
Write-Host "video.stream_url = $($upload.play_url)"

Write-Host '== 5. 发布课程并核对教师端详情 ==' -ForegroundColor Cyan
Post-Json "/api/v1/teacher/courses/$courseId/publish" @{} $teacher | Out-Null
$detail = Get-Json "/api/v1/teacher/courses/$courseId" $teacher
$lessonNode = $detail.chapters[0].lessons | Where-Object { $_.id -eq $lesson1 }
Write-Host "课程状态 = $($detail.status)；课时1 video_url = $($lessonNode.video_url)"

Write-Host '== 6. 学生搜索并订阅 ==' -ForegroundColor Cyan
$search = Get-Json '/api/v1/courses?keyword=%E9%AA%8C%E6%94%B6%E8%AF%BE%E7%A8%8B' $student
Write-Host "搜索结果条数 = $($search.items.Count)"
Post-Json "/api/v1/courses/$courseId/subscribe" @{} $student | Out-Null
$myCourses = Get-Json '/api/v1/my/courses' $student
Write-Host "我的课程包含目标课程 = $([bool]($myCourses.items | Where-Object { $_.id -eq $courseId }))"

Write-Host '== 7. 学生拉取视频流（带鉴权，取前 64KB）==' -ForegroundColor Cyan
$streamUrl = "$BaseUrl$($upload.play_url)"
$tmp = Join-Path $env:TEMP 'smartlearning-stream-check.bin'
$resp = Invoke-WebRequest -Uri $streamUrl -Headers @{ Authorization = "Bearer $student"; Range = 'bytes=0-65535' } -OutFile $tmp -PassThru
$got = (Get-Item $tmp).Length
Write-Host "HTTP $($resp.StatusCode)；已下载 $got 字节；content-type = $($resp.Headers['Content-Type'])"

Write-Host '== 8. 上报学习进度并回读 ==' -ForegroundColor Cyan
$progressBody = @{
    position_seconds = 95
    watched_seconds  = 95
    duration_seconds = 180
    segments         = @(@{ start_second = 0; end_second = 95 })
}
$saved = Post-Json "/api/v1/lessons/$lesson1/progress" $progressBody $student
$read = Get-Json "/api/v1/lessons/$lesson1/progress" $student
Write-Host "写入后 position=$($saved.position_seconds)；回读 position=$($read.position_seconds) completed=$($read.completed)"

Write-Host '== 9. 教师端查看订阅与进度 ==' -ForegroundColor Cyan
$students = Get-Json "/api/v1/teacher/students?course_id=$courseId" $teacher
Write-Host ("选课学生数 = {0}" -f @($students.items).Count)
$students.items | Select-Object -First 3 | Format-Table -AutoSize | Out-String | Write-Host

Write-Host '== 验收结果 ==' -ForegroundColor Green
[pscustomobject]@{
    course_id       = $courseId
    chapter_id      = $chapterId
    lesson_id       = $lesson1
    video_id        = $upload.id
    stream_http     = $resp.StatusCode
    stream_bytes    = $got
    subscribed      = [bool]($myCourses.items | Where-Object { $_.id -eq $courseId })
    progress_position = $read.position_seconds
    enrolled_count  = @($students.items).Count
} | Format-List



