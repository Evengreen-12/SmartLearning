# 知行课堂 SmartLearning — 考试全题型真实验收（5 种题型 + 自动判分 + 发布成绩）
# 用法：pwsh -File .\scripts\verify-exam-chain.ps1 -CourseId 12

param(
    [string]$Api = 'http://127.0.0.1:8080',
    [long]$CourseId = 12
)

$ErrorActionPreference = 'Stop'
$utf8 = [System.Text.Encoding]::UTF8
$tag = Get-Date -Format 'HHmmss'

function Post-Json($Path, $Body, $Token) {
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    $json = $Body | ConvertTo-Json -Depth 8 -Compress
    Invoke-RestMethod -Uri "$Api$Path" -Method Post -Headers $headers `
        -ContentType 'application/json; charset=utf-8' -Body $utf8.GetBytes($json)
}
function Put-Json($Path, $Body, $Token) {
    $headers = @{ Authorization = "Bearer $Token" }
    $json = $Body | ConvertTo-Json -Depth 8 -Compress
    Invoke-RestMethod -Uri "$Api$Path" -Method Put -Headers $headers `
        -ContentType 'application/json; charset=utf-8' -Body $utf8.GetBytes($json)
}
function Get-Json($Path, $Token) {
    Invoke-RestMethod -Uri "$Api$Path" -Headers @{ Authorization = "Bearer $Token" } -Method Get
}
function Login($id, $pwd) {
    (Post-Json '/api/v1/auth/login/password' @{ identifier = $id; password = $pwd }).access_token
}

$teacher = Login 'demo_teacher' 'Teacher123456'
$student = Login 'demo_student' 'Student123456'

Write-Host '== 1. 建 5 种题型的题目 ==' -ForegroundColor Cyan
$qSingle = (Post-Json '/api/v1/teacher/questions' @{
    course_id = $CourseId; question_type = 'single'; stem = "【$tag】Compose 中用于描述 UI 的函数注解是？"
    score = 5; knowledge_tag = 'Compose'
    options = @(
        @{ key = 'A'; content = '@Composable'; correct = $true },
        @{ key = 'B'; content = '@Preview'; correct = $false },
        @{ key = 'C'; content = '@HiltViewModel'; correct = $false },
        @{ key = 'D'; content = '@Inject'; correct = $false })
} $teacher).id

$qMultiple = (Post-Json '/api/v1/teacher/questions' @{
    course_id = $CourseId; question_type = 'multiple'; stem = "【$tag】下列属于 Android 四大组件的有？"
    score = 5; knowledge_tag = 'Android 基础'
    options = @(
        @{ key = 'A'; content = 'Activity'; correct = $true },
        @{ key = 'B'; content = 'Service'; correct = $true },
        @{ key = 'C'; content = 'ViewModel'; correct = $false },
        @{ key = 'D'; content = 'BroadcastReceiver'; correct = $true })
} $teacher).id

$qJudge = (Post-Json '/api/v1/teacher/questions' @{
    course_id = $CourseId; question_type = 'judge'; stem = "【$tag】Kotlin 中 val 声明的变量可以重新赋值。"
    score = 5; knowledge_tag = 'Kotlin'
    options = @(
        @{ key = 'T'; content = '正确'; correct = $false },
        @{ key = 'F'; content = '错误'; correct = $true })
} $teacher).id

$qBlank = (Post-Json '/api/v1/teacher/questions' @{
    course_id = $CourseId; question_type = 'blank'; stem = "【$tag】HTTP 状态码 404 表示资源未____。"
    score = 5; knowledge_tag = '网络'; answer_key = '找到'
} $teacher).id

$qShort = (Post-Json '/api/v1/teacher/questions' @{
    course_id = $CourseId; question_type = 'short'; stem = "【$tag】简述 TCP 三次握手的作用。"
    score = 20; knowledge_tag = '网络'; answer_key = '同步双方序号并确认收发能力'
} $teacher).id
Write-Host "题目 id：$qSingle / $qMultiple / $qJudge / $qBlank / $qShort"

Write-Host '== 2. 组卷并发布 ==' -ForegroundColor Cyan
$examBody = @{
    course_id        = $CourseId
    title            = "【验收】五题型全链路考试 - $tag"
    description      = '自动验收：单选/多选/判断/填空/简答'
    exam_type        = 'formal'
    duration_minutes = 30
    total_score      = 40
    pass_score       = 24
    max_attempts     = 2
    questions        = @(
        @{ question_id = $qSingle; score = 5; sort_order = 1 },
        @{ question_id = $qMultiple; score = 5; sort_order = 2 },
        @{ question_id = $qJudge; score = 5; sort_order = 3 },
        @{ question_id = $qBlank; score = 5; sort_order = 4 },
        @{ question_id = $qShort; score = 20; sort_order = 5 })
}
$examId = (Post-Json '/api/v1/teacher/exams' $examBody $teacher).id
Post-Json "/api/v1/teacher/exams/$examId/publish" @{} $teacher | Out-Null
Write-Host "exam_id=$examId 已发布"

Write-Host '== 3. 学生开考 ==' -ForegroundColor Cyan
$start = Post-Json "/api/v1/exams/$examId/start" @{} $student
$attemptId = $start.attempt_id
Write-Host "attempt_id=$attemptId 题目数=$(@($start.questions).Count) 截止=$($start.deadline_at)"

Write-Host '== 4. 逐题作答（满分答案）==' -ForegroundColor Cyan
$answers = @(
    @{ question_id = $qSingle; answer = 'A' },
    @{ question_id = $qMultiple; answer = 'A,B,D' },
    @{ question_id = $qJudge; answer = '错误' },
    @{ question_id = $qBlank; answer = '找到' },
    @{ question_id = $qShort; answer = '通过三次报文交换同步双方初始序号，确认收发能力与链路可用，避免历史重复连接造成混乱。' })
Put-Json "/api/v1/exam-attempts/$attemptId/answers" @{ answers = $answers } $student | Out-Null

Write-Host '== 5. 交卷并检查自动判分 ==' -ForegroundColor Cyan
$submit = Post-Json "/api/v1/exam-attempts/$attemptId/submit" @{} $student
$submit | ConvertTo-Json -Depth 4

Write-Host '== 6. 未发布成绩前，学生不应看到成绩与正确答案 ==' -ForegroundColor Cyan
try {
    $before = Get-Json "/api/v1/exam-attempts/$attemptId/result" $student
    Write-Host ("异常：未发布成绩却拿到结果，result_released={0}" -f $before.result_released) -ForegroundColor Red
} catch {
    Write-Host "已拒绝（预期）：$($_.ErrorDetails.Message)"
}

Write-Host '== 7. 教师批阅简答题并发布成绩 ==' -ForegroundColor Cyan
$forGrade = Get-Json "/api/v1/teacher/attempts/$attemptId" $teacher
$shortItem = @($forGrade.questions) | Where-Object { $_.question_type -eq 'short' }
Write-Host ("简答题待批：answerId={0} 学生答案长度={1}" -f $shortItem.question_id, $shortItem.my_answer.Length)
$gradeBody = @{
    answers       = @(@{ question_id = $shortItem.question_id; score = 18 })
    release_result = $true
}
Post-Json "/api/v1/teacher/attempts/$attemptId/grade" $gradeBody $teacher | Out-Null

Write-Host '== 8. 学生查看已发布成绩 ==' -ForegroundColor Cyan
$after = Get-Json "/api/v1/exam-attempts/$attemptId/result" $student
$after | ConvertTo-Json -Depth 4

Write-Host '== 9. 重复提交应被拒绝 ==' -ForegroundColor Cyan
try {
    Post-Json "/api/v1/exam-attempts/$attemptId/submit" @{} $student | Out-Null
    Write-Host '异常：重复提交竟然成功' -ForegroundColor Red
} catch {
    Write-Host "已拒绝（预期）：$($_.ErrorDetails.Message)"
}

Write-Host '== 结果 ==' -ForegroundColor Green
[pscustomobject]@{
    exam_id        = $examId
    attempt_id     = $attemptId
    objective      = $submit.objective_score
    subjective     = $submit.subjective_score
    total          = $submit.total_score
    released       = $after.result_released
    final_total    = $after.score
} | Format-List



