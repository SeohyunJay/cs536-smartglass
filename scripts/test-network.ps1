[CmdletBinding()]
param([string]$Jdk='C:\Program Files\Android\Android Studio\jbr')
$ErrorActionPreference='Stop'
$taskRepo=Split-Path $PSScriptRoot -Parent
$taskSources=Join-Path $taskRepo 'android\app\src\main\java\com\seohyun\smartglassstream'
$taskOut=Join-Path $taskRepo 'android\app\build\network-tests'
New-Item -ItemType Directory -Force -Path $taskOut | Out-Null
& (Join-Path $Jdk 'bin\javac.exe') --release 11 -d $taskOut (Join-Path $taskSources 'FrameServer.java') (Join-Path $taskSources 'HudServer.java') (Join-Path $PSScriptRoot 'FrameServerCheck.java') (Join-Path $PSScriptRoot 'HudServerCheck.java')
if($LASTEXITCODE -ne 0){throw 'Network test compilation failed'}
foreach($taskTest in @('FrameServerCheck','HudServerCheck')){
    & (Join-Path $Jdk 'bin\java.exe') -cp $taskOut "com.seohyun.smartglassstream.$taskTest"
    if($LASTEXITCODE -ne 0){throw "$taskTest failed"}
}
