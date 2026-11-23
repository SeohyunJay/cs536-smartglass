[CmdletBinding()]
param([string]$PythonExe = 'python', [ValidateSet('openai', 'gemini')][string]$Provider = 'openai')
$ErrorActionPreference = 'Stop'
$taskKeyName = if ($Provider -eq 'gemini') { 'GEMINI_API_KEY' } else { 'OPENAI_API_KEY' }
$taskOldKey = [Environment]::GetEnvironmentVariable($taskKeyName, 'Process')
$taskOldProvider = $env:ASSISTANT_PROVIDER
$taskOldToken = $env:ASSISTANT_PROXY_TOKEN
try {
    $env:ASSISTANT_PROVIDER = $Provider
    if (-not $taskOldKey) {
        $taskSecret = Read-Host "$Provider API key (hidden; never saved to a file)" -AsSecureString
        $taskPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($taskSecret)
        try { [Environment]::SetEnvironmentVariable($taskKeyName, [Runtime.InteropServices.Marshal]::PtrToStringBSTR($taskPointer), 'Process') }
        finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($taskPointer) }
    }
    $taskRandomBytes = New-Object byte[] 24
    $taskRandom = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $taskRandom.GetBytes($taskRandomBytes) } finally { $taskRandom.Dispose() }
    $env:ASSISTANT_PROXY_TOKEN = ([BitConverter]::ToString($taskRandomBytes)).Replace('-', '').ToLowerInvariant()
    Write-Host 'Enter this temporary LOCAL PROXY token into the phone app:'
    Write-Host $env:ASSISTANT_PROXY_TOKEN
    Write-Host "Provider: $Provider. Do not enter the provider API key into the phone. Stop with Ctrl+C."
    if ($Provider -eq 'gemini') { Write-Host 'Gemini free-tier quotas apply; Google may use free-tier content to improve products.' }
    & $PythonExe (Join-Path $PSScriptRoot '..\backend\server.py')
    if ($LASTEXITCODE -ne 0) { throw "Proxy exited with code $LASTEXITCODE" }
} finally {
    [Environment]::SetEnvironmentVariable($taskKeyName, $taskOldKey, 'Process')
    $env:ASSISTANT_PROVIDER = $taskOldProvider
    $env:ASSISTANT_PROXY_TOKEN = $taskOldToken
}
