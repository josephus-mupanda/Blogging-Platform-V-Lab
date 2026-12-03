<#
  Runs the whole performance test once and keeps the results in perf/results/<Name>.

  Steps: reset the test data, start the application, warm it up, start Java Flight Recorder (jcmd),
  run the JMeter plan, stop the recording, check that no comment was lost, then build the tables and charts.

  Example:
    .\perf\run-test.ps1 -Name baseline -JMeterHome C:\tools\apache-jmeter-5.6.3
    .\perf\run-test.ps1 -Name optimized -JMeterHome C:\tools\apache-jmeter-5.6.3 -AppArgs '--app.async.core-size=4'

  Needs: java, jcmd, jfr (JDK 21), mongosh, python, and the application built with  .\mvnw.cmd clean package
#>
param(
    [Parameter(Mandatory = $true)][string]$Name,
    [string]$JMeterHome = $env:JMETER_HOME,
    [int]$Users = 20,
    [int]$Duration = 30,
    # perf/dashboard-only.jmx tests only the dashboard (used to compare thread pool sizes).
    [string]$Plan = 'blogging-platform-perf.jmx',
    # The jar to test. Default: the jar in target/.
    [string]$Jar = '',
    [string[]]$AppArgs = @(),
    [string]$Heap = '-Xmx1g',
    # Folder with java, jcmd and jfr. Default: JAVA_HOME, or the folder of the java.exe found on the PATH.
    [string]$JdkBin = $(if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin' } else { 'C:\Program Files\Java\jdk-21\bin' })
)
$ErrorActionPreference = 'Stop'
$env:PATH = "$JdkBin;$env:PATH"   # so that jcmd and jfr are found
$root = Split-Path $PSScriptRoot -Parent
$out = Join-Path $PSScriptRoot "results\$Name"
New-Item -ItemType Directory -Force $out | Out-Null

# The test databases (see db/seed-postgres.sql). The application reads these two variables.
$env:DB_POSTGRES_URL = 'jdbc:postgresql://localhost:5433/blogging_platform_v_perf'
$env:DB_MONGO_URI = 'mongodb://localhost:27017/blogging_platform_v_perf?serverSelectionTimeoutMS=3000'
$mongo = 'mongodb://localhost:27017/blogging_platform_v_perf'

# 1. The same data for every run: the comments and reviews are loaded again (the write test adds comments).
mongosh --quiet $mongo (Join-Path $root 'db\seed-mongo.js') | Out-Null
$before = [int](mongosh --quiet $mongo --eval 'db.comments.countDocuments({postId: 2})')

# 2. Start the application. Debug logging is switched off, so the measurement is not about logging.
$jarPath = if ($Jar) { $Jar } else { (Get-ChildItem (Join-Path $root 'target') -Filter 'blogging-platform-v-*.jar' | Select-Object -First 1).FullName }
# Start-Process does not quote the arguments itself, and the project path contains spaces.
$jvm = @('-Xms512m', $Heap, '-jar', ('"' + $jarPath + '"'),
    '--logging.level.com.example.Blogging_Platform_V.config.ServiceMonitoring=INFO',
    '--logging.level.org.springframework.orm.jpa.JpaTransactionManager=INFO') + $AppArgs
# The real java.exe of the JDK: the "java" of the PATH can be a launcher that starts the real one as a child process,
# and then Stop-Process would stop the launcher only.
$javaExe = Join-Path $JdkBin 'java.exe'; if (-not (Test-Path $javaExe)) { $javaExe = 'java' }
$app = Start-Process $javaExe -ArgumentList $jvm -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput (Join-Path $out 'app.log') -RedirectStandardError (Join-Path $out 'app.err')
try {
    for ($i = 0; $i -lt 90; $i++) {
        try { (New-Object Net.Sockets.TcpClient('127.0.0.1', 8080)).Close(); break } catch { Start-Sleep -Seconds 2 }
    }
    Start-Sleep -Seconds 3

    # 3. Warm-up: the JVM compiles hot code while it runs, so every endpoint is called a number of times first.
    $login = Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/auth/login' -ContentType 'application/json' `
        -Body '{"username":"admin","password":"Admin@12345"}'
    $headers = @{ Authorization = "Bearer $($login.data.token)" }
    # Cheap endpoints 100 times. The trending list is slow in the baseline (seconds), so only 5 times.
    $warm = @{ '/api/posts?size=10' = 100; '/api/posts?keyword=springneedle' = 100; '/api/posts/10' = 100;
        '/api/posts/1/comments' = 100; '/api/dashboard' = 100; '/api/analytics/trending?limit=10' = 5 }
    foreach ($path in $warm.Keys) {
        1..$warm[$path] | ForEach-Object { Invoke-RestMethod -Uri "http://127.0.0.1:8080$path" -Headers $headers | Out-Null }
    }

    # 4. Flight Recorder through jcmd, then the JMeter plan.
    jcmd $app.Id JFR.start name=run settings=profile | Out-Null
    $jtl = Join-Path $out 'results.jtl'
    Remove-Item $jtl, (Join-Path $out 'dashboard') -Recurse -Force -ErrorAction SilentlyContinue
    & (Join-Path $JMeterHome 'bin\jmeter.bat') -n -t (Join-Path $PSScriptRoot $Plan) `
        -l $jtl -e -o (Join-Path $out 'dashboard') "-Jusers=$Users" "-Jduration=$Duration" | Out-File (Join-Path $out 'jmeter.log') -Encoding utf8

    # 5. Memory and thread picture at the end (jcmd), then save the recording.
    jcmd $app.Id GC.heap_info | Out-File (Join-Path $out 'heap-info.txt') -Encoding utf8
    jcmd $app.Id Thread.print | Out-File (Join-Path $out 'thread-dump.txt') -Encoding utf8
    # jcmd does not like spaces in a path, so the file is written to the temp folder first.
    $tmp = Join-Path $env:TEMP "perf-$Name.jfr"
    jcmd $app.Id JFR.dump name=run "filename=$tmp" | Out-Null
    Move-Item $tmp (Join-Path $out 'recording.jfr') -Force
}
finally {
    Stop-Process -Id $app.Id -Force -ErrorAction SilentlyContinue
    Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
}

# 6. No data loss: every thread of the write test added 25 comments to post 2.
$after = [int](mongosh --quiet $mongo --eval 'db.comments.countDocuments({postId: 2})')
if ($Plan -eq 'blogging-platform-perf.jmx') {
    $expected = $before + $Users * 25
    $line = "Comments of post 2: before $before, after $after, expected $expected -> " + $(if ($after -eq $expected) { 'OK, nothing lost' } else { 'MISMATCH' })
    $line | Out-File (Join-Path $out 'data-check.txt') -Encoding utf8
    $line
}

# 7. Tables and charts.
python (Join-Path $PSScriptRoot 'analyze.py') stats $jtl (Join-Path $out 'stats.json') | Out-File (Join-Path $out 'stats.md') -Encoding utf8
python (Join-Path $PSScriptRoot 'analyze.py') jfr (Join-Path $out 'recording.jfr') $jtl (Join-Path $out 'jfr.json') | Out-File (Join-Path $out 'jfr.md') -Encoding utf8
python (Join-Path $PSScriptRoot 'analyze.py') charts $out
Get-Content (Join-Path $out 'stats.md'), (Join-Path $out 'jfr.md')
