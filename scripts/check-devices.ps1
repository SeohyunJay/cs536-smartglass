[CmdletBinding()]
param(
    [string]$AdbPath = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $AdbPath)) {
    throw "ADB not found at $AdbPath. Supply -AdbPath with your SDK's adb.exe path."
}

& $AdbPath start-server
if ($LASTEXITCODE -ne 0) {
    throw 'ADB server did not start. Run this script from a local PowerShell terminal and inspect the ADB error above.'
}

$deviceLines = @(& $AdbPath devices -l)
if ($LASTEXITCODE -ne 0) { throw 'ADB device listing failed.' }
$deviceLines | Write-Output

$readyDevices = @($deviceLines | Where-Object { $_ -match '^\S+\s+device(?:\s|$)' })
if ($readyDevices.Count -eq 0) {
    Write-Warning 'No authorized device found. Check data cables, USB debugging, and device authorization prompts.'
    exit 1
}

foreach ($deviceLine in $readyDevices) {
    $deviceSerial = ($deviceLine -split '\s+')[0]
    Write-Output "Device: $deviceSerial"
    foreach ($property in @('ro.product.model', 'ro.build.version.release', 'ro.build.version.sdk', 'ro.product.cpu.abilist')) {
        $propertyValue = & $AdbPath -s $deviceSerial shell getprop $property
        if ($LASTEXITCODE -ne 0) { throw "Could not read $property for $deviceSerial" }
        Write-Output ('  {0}: {1}' -f $property, ($propertyValue -join ' '))
    }
}
