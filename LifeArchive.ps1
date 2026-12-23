param([ValidateSet('start','stop')][string]$Action, [switch]$NoBrowser)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$run = Join-Path $PSScriptRoot '.runtime'
$api = Join-Path $PSScriptRoot 'backend'
$web = Join-Path $PSScriptRoot 'frontend'
$jar = Join-Path $api 'target\life-archive-1.0.0-SNAPSHOT.jar'
$vite = Join-Path $web 'node_modules\vite\bin\vite.js'
$url = 'http://127.0.0.1:5173'
$started = @()

function Get-ArchiveProcess($name) {
    $path = Join-Path $run "$name.json"
    if (!(Test-Path -LiteralPath $path)) {return}
    $saved = Get-Content -Raw -LiteralPath $path | ConvertFrom-Json
    $proc = Get-Process -Id $saved.id -ErrorAction SilentlyContinue
    if (!$proc -or $proc.StartTime.ToUniversalTime().Ticks.ToString() -ne $saved.created) {return}
    $expected = if ($name -eq 'api') {$jar} else {$vite}
    $info = Get-CimInstance Win32_Process -Filter "ProcessId=$($proc.Id)"
    if (!$info -or !$info.CommandLine.Contains($expected)) {throw "无法确认 $name 的归属，为避免误关其他程序已停止操作。"}
    return $proc
}

function Stop-ArchiveService($name) {
    $proc = Get-ArchiveProcess $name
    if ($proc) {
        Write-Host "正在停止 $name ..."
        Stop-Process -InputObject $proc -ErrorAction Stop
        if (!$proc.WaitForExit(10000)) {throw "等待 $name 退出超时"}
    }
    $file = Join-Path $run "$name.json"
    if (Test-Path -LiteralPath $file) {Remove-Item -LiteralPath $file}
}

function Start-ArchiveService($name,$exe,$work,$arguments) {
    $proc = Start-Process -FilePath $exe -ArgumentList $arguments -WorkingDirectory $work -WindowStyle Hidden -PassThru -RedirectStandardOutput "$run\$name.log" -RedirectStandardError "$run\$name-error.log"
    try {
        @{id=$proc.Id; created=$proc.StartTime.ToUniversalTime().Ticks.ToString()} |
            ConvertTo-Json | Set-Content -LiteralPath "$run\$name.json" -Encoding ASCII
    } catch {
        if (!$proc.HasExited) {Stop-Process -InputObject $proc}
        throw
    }
    $script:started += $name
    return $proc
}

function Wait-ArchiveService($proc,$endpoint,$name) {
    for ($i=0; $i -lt 60; $i++) {
        if ($proc.HasExited) {break}
        try {
            $result = Invoke-RestMethod -Uri "$endpoint/api/health" -TimeoutSec 2 -UseBasicParsing
            if ($result.data.app -eq 'LifeArchive' -and $result.code -eq 200 -and !$proc.HasExited) {return}
        } catch { }
        Start-Sleep -Milliseconds 600
    }
    throw "$name 未能正常启动，请查看 .runtime 下的 $name.log 和 $name-error.log。"
}

try {
    [void][IO.Directory]::CreateDirectory($run)
    $lock = [IO.File]::Open("$run\launcher.lock",'OpenOrCreate','ReadWrite','None')
    if ($Action -eq 'stop') {
        Stop-ArchiveService 'web'
        Stop-ArchiveService 'api'
        Write-Host 'LifeArchive 本机版已停止，数据已保留。'
        exit 0
    }

    $server = Get-ArchiveProcess 'api'
    $client = Get-ArchiveProcess 'web'
    $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners().Port
    if (!$server -and $listeners -contains 8080) {throw '8080 端口已被其他程序占用，请先释放端口。'}
    if (!$client -and $listeners -contains 5173) {throw '5173 端口已被其他程序占用，请先释放端口。'}

    if (!$client -and !(Test-Path -LiteralPath $vite)) {
        Push-Location -LiteralPath $web
        try {
            & npm.cmd ci
            if ($LASTEXITCODE -ne 0) {throw '前端依赖安装失败，请检查网络和 Node.js。'}
        } finally {Pop-Location}
    }
    if (!$server) {
        $artifact = Get-Item -LiteralPath $jar -ErrorAction SilentlyContinue
        $sources = Get-ChildItem -Path "$api\src\main","$api\pom.xml" -Recurse -File
        if (!$artifact -or ($sources | Where-Object LastWriteTimeUtc -gt $artifact.LastWriteTimeUtc)) {
            Write-Host '首次运行或后端源码已更新，正在打包 ...'
            $mvn = if (Get-Command mvn.cmd -ErrorAction SilentlyContinue) {'mvn.cmd'} else {"$api\mvnw.cmd"}
            & $mvn -f "$api\pom.xml" package '-DskipTests' -B -ntp
            if ($LASTEXITCODE -ne 0) {throw '后端构建失败，请检查 JDK 22 和 Maven 依赖。'}
        }
        Write-Host '正在启动 LifeArchive 本地数据库和后端 ...'
        if (Test-Path -LiteralPath '.env') {
            foreach ($line in Get-Content -LiteralPath '.env' -Encoding UTF8) {
                if ($line -match '^\s*(LIFEARCHIVE_JWT_SECRET|DEEPSEEK_API_KEY)\s*=\s*(.+)$') {
                    [Environment]::SetEnvironmentVariable($Matches[1],$Matches[2].Trim().Trim('"').Trim("'"),'Process')
                }
            }
        }
        $server = Start-ArchiveService 'api' 'java.exe' $api @('-jar',('"'+$jar+'"'),'--spring.profiles.active=dev,local')
    }
    Wait-ArchiveService $server 'http://127.0.0.1:8080' 'api'
    if (!$client) {
        Write-Host '正在启动前端 ...'
        $env:LIFEARCHIVE_JWT_SECRET = $null
        $env:DEEPSEEK_API_KEY = $null
        $client = Start-ArchiveService 'web' 'node.exe' $web @(('"'+$vite+'"'),'--host','127.0.0.1','--port','5173','--strictPort')
    }
    Wait-ArchiveService $client $url 'web'
    Write-Host "LifeArchive 已就绪：$url"
    if (!$NoBrowser) {Start-Process -FilePath $url}
} catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    foreach ($name in $started) {Stop-ArchiveService $name}
    exit 1
} finally {
    if ($lock) {$lock.Dispose()}
}
