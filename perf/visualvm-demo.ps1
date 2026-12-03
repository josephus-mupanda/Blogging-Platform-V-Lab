<#
  Everything in ONE terminal, to take the VisualVM screenshots.

  What it does:
    1. puts the test data back (and, for the baseline, removes the index of the optimized version)
    2. starts the application (the baseline jar or the current jar)
    3. waits: you open VisualVM, double-click the application, open the Monitor tab, press Enter
    4. runs the JMeter plan and tells you, with a beep, which screenshot to take and when
    5. stops the application

  Examples (from the project folder):
    .\perf\visualvm-demo.ps1 -Version baseline  -JMeterHome C:\tools\apache-jmeter-5.6.3
    .\perf\visualvm-demo.ps1 -Version optimized -JMeterHome C:\tools\apache-jmeter-5.6.3

  The baseline jar is the one built from the git tag lab5-baseline in ..\bp-baseline (see docs\profiling-workflow.md, 4.1).
  The optimized jar is target\blogging-platform-v-0.0.1-SNAPSHOT.jar (.\mvnw.cmd clean package).
#>
param(
    [Parameter(Mandatory = $true)][ValidateSet('baseline', 'optimized')][string]$Version,
    [string]$JMeterHome = $env:JMETER_HOME,
    [string]$Jar = '',
    [int]$Duration = 30,      # seconds per endpoint (the plan tests 7 endpoints one after the other, then the trending list)
    [switch]$NoPause          # do not wait for Enter (used to test this script)
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$jarName = 'blogging-platform-v-0.0.1-SNAPSHOT.jar'
if (-not $Jar) {
    $Jar = if ($Version -eq 'baseline') { Join-Path (Split-Path $root -Parent) "bp-baseline\target\$jarName" } else { Join-Path $root "target\$jarName" }
}
if (-not (Test-Path $Jar)) { throw "Jar not found: $Jar (see docs\profiling-workflow.md, section 4.1)" }
$jmeter = Join-Path $JMeterHome 'bin\jmeter.bat'
if (-not (Test-Path $jmeter)) { throw "JMeter not found: $jmeter (use -JMeterHome)" }
function Test-Port8080 { try { (New-Object Net.Sockets.TcpClient('127.0.0.1', 8080)).Close(); return $true } catch { return $false } }
if (Test-Port8080) { throw 'Port 8080 is already used: stop the other application first.' }

$env:DB_POSTGRES_URL = 'jdbc:postgresql://localhost:5433/blogging_platform_v_perf'
$env:DB_MONGO_URI = 'mongodb://localhost:27017/blogging_platform_v_perf?serverSelectionTimeoutMS=3000'
$mongo = 'mongodb://localhost:27017/blogging_platform_v_perf'

function Say([string]$text, [string]$color = 'White') { Write-Host $text -ForegroundColor $color }
function Cue([string]$text) { [Console]::Beep(900, 300); Write-Host ''; Write-Host $text -ForegroundColor Yellow }

# 1. The data
Say "== 1/4  Test data ($Version version)" Cyan
mongosh --quiet $mongo (Join-Path $root 'db\seed-mongo.js') | Out-Null
if ($Version -eq 'baseline') {
    # The optimized version created this index. The baseline did not have it.
    mongosh --quiet $mongo --eval "try { db.comments.dropIndex('postId_createdAt') } catch (e) { }" | Out-Null
    Say 'Data reloaded, index of the optimized version removed.'
} else {
    Say 'Data reloaded (the application creates its index at startup).'
}

# 2. The application
Say "== 2/4  Starting the application ($Jar)" Cyan
$log = Join-Path $env:TEMP "visualvm-$Version.log"
$jvm = @('-Xms512m', '-Xmx1g', '-jar', ('"' + $Jar + '"'),
    '--logging.level.com.example.Blogging_Platform_V.config.ServiceMonitoring=INFO',
    '--logging.level.org.springframework.orm.jpa.JpaTransactionManager=INFO')
# The real java.exe of the JDK (the "java" of the PATH can be a small launcher that starts the real one as a child).
$javaExe = if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
$app = Start-Process $javaExe -ArgumentList $jvm -PassThru -WindowStyle Hidden -RedirectStandardOutput $log -RedirectStandardError "$log.err"
$jtl = Join-Path $env:TEMP "visualvm-$Version.jtl"
try {
    $up = $false
    for ($i = 0; $i -lt 90; $i++) {
        try { (New-Object Net.Sockets.TcpClient('127.0.0.1', 8080)).Close(); $up = $true; break } catch { Start-Sleep -Seconds 2 }
    }
    if (-not $up) { throw "The application did not start. See $log and $log.err" }
    Start-Sleep -Seconds 5
    Say "The application runs (process $($app.Id))." Green

    # 3. VisualVM
    Say '== 3/4  VisualVM' Cyan
    Say "  a) In VisualVM, in the list 'Local' on the left, double-click the line  org.springframework.boot.loader.launch.JarLauncher (pid $($app.Id))"
    Say '     (a Spring Boot jar is shown under the name of its launcher class; the pid is the number above)'
    Say '  b) Open the tab "Monitor" and keep this window visible'
    if (-not $NoPause) { Read-Host '  c) Press Enter here when you are ready (the load starts at once)' | Out-Null }

    # 4. The load, with the cues
    Say '== 4/4  Load test running. Screenshots to take (the clock starts now):' Cyan
    Say '   Threads tab at the DASHBOARD test, Sampler > CPU during it, Monitor tab and Sampler > Memory at the TRENDING test.'
    $jm = Start-Process $jmeter -ArgumentList @('-n', '-t', ('"' + (Join-Path $PSScriptRoot 'blogging-platform-perf.jmx') + '"'),
        '-l', ('"' + $jtl + '"'), "-Jusers=20", "-Jduration=$Duration") -PassThru -WindowStyle Hidden
    $watch = [Diagnostics.Stopwatch]::StartNew()
    # The plan: 01 feed, 02 search, 03 post detail, 04 comments of post 1, 05 comments of other posts
    # (each $Duration seconds), then 06 dashboard, 07 add comment (a few seconds), 08 trending.
    $dash = 5 * $Duration + 3; $trend = 6 * $Duration + 10
    $sent = @{}
    while (-not $jm.WaitForExit(500)) {
        $t = [int]$watch.Elapsed.TotalSeconds
        $clock = '{0}:{1:00}' -f [math]::Floor($t / 60), ($t % 60)
        if ($t -ge $dash - 8 -and -not $sent.pre) {
            $sent.pre = $true; Cue "[$clock] Get ready: the DASHBOARD test starts in about 5 seconds."
        }
        if ($t -ge $dash -and -not $sent.dash) {
            $sent.dash = $true
            Cue "[$clock] DASHBOARD test now. TAKE: the 'Threads' tab. Then click Sampler > CPU > 'CPU' now and press Stop after 20 seconds, and take that screenshot."
        }
        if ($t -ge $trend -and -not $sent.trend) {
            $sent.trend = $true
            Cue "[$clock] TRENDING test now. TAKE: the 'Monitor' tab (heap, CPU, threads), then Sampler > Memory > 'Memory' and take it while it runs."
        }
        if ($t % 20 -eq 0 -and -not $sent["t$t"]) { $sent["t$t"] = $true; Say "[$clock] running..." DarkGray }
    }
    Say ''
    Say '[done] The load test is finished. You can stop watching VisualVM.' Green
}
finally {
    Stop-Process -Id $app.Id -Force -ErrorAction SilentlyContinue
    # Whatever still listens on 8080 is our application (it must not stay alive after the script).
    Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
    Remove-Item $jtl, $log, "$log.err" -Force -ErrorAction SilentlyContinue
}
Say ''
Say "The application is stopped. Save your screenshots in docs\screenshots\ as:" Cyan
Say "  visualvm-monitor-$Version.png   visualvm-sampler-cpu-$Version.png   visualvm-sampler-memory-$Version.png   visualvm-threads-$Version.png"
