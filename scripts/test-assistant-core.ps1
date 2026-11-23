[CmdletBinding()]
param(
    [string]$Jdk = 'C:\Program Files\Android\Android Studio\jbr',
    [string]$GradleCache = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1"
)
$ErrorActionPreference = 'Stop'
$taskRepo = Split-Path $PSScriptRoot -Parent
$taskCore = Join-Path $taskRepo 'android\app\src\main\java\com\seohyun\smartglassstream\assistant'
$taskOutput = Join-Path $taskRepo 'android\app\build\assistant-core-tests'
New-Item -ItemType Directory -Force -Path $taskOutput | Out-Null
$taskJunit = Get-ChildItem -LiteralPath (Join-Path $GradleCache 'junit\junit\4.13.2') -Recurse -Filter 'junit-4.13.2.jar' | Select-Object -First 1
$taskHamcrest = Get-ChildItem -LiteralPath (Join-Path $GradleCache 'org.hamcrest\hamcrest-core\1.3') -Recurse -Filter 'hamcrest-core-1.3.jar' | Select-Object -First 1
if (-not $taskJunit -or -not $taskHamcrest) { throw 'JUnit dependencies missing. Sync the project in Android Studio first.' }
$taskClasspath = "$taskOutput;$($taskJunit.FullName);$($taskHamcrest.FullName)"
$taskSources = @('TaskDefinition','TaskStateManager','AnalysisResult','FrameSnapshot','AiAnalyzer','MockAiAnalyzer','MonitoringPolicy') |
    ForEach-Object { Join-Path $taskCore "$_.java" }
$taskSources += Join-Path $taskRepo 'android\app\src\test\java\com\seohyun\smartglassstream\assistant\TaskStateManagerTest.java'
$taskSources += Join-Path $taskRepo 'android\app\src\test\java\com\seohyun\smartglassstream\assistant\MonitoringPolicyTest.java'
& (Join-Path $Jdk 'bin\javac.exe') --release 11 -cp $taskClasspath -d $taskOutput $taskSources
if ($LASTEXITCODE -ne 0) { throw 'Core compilation failed' }
& (Join-Path $Jdk 'bin\java.exe') -cp $taskClasspath org.junit.runner.JUnitCore com.seohyun.smartglassstream.assistant.TaskStateManagerTest com.seohyun.smartglassstream.assistant.MonitoringPolicyTest
if ($LASTEXITCODE -ne 0) { throw 'Core tests failed' }
