$configuration = Join-Path $PSScriptRoot '.env'
if (-not (Test-Path -LiteralPath $configuration)) {
    throw 'Create backend/.env before starting Ollama.'
}

$setting = Get-Content -LiteralPath $configuration |
    Where-Object { $_ -match '^OLLAMA_BASE_URL=' } |
    Select-Object -First 1
if (-not $setting) {
    throw 'Set OLLAMA_BASE_URL in backend/.env.'
}

$address = [uri](($setting -split '=', 2)[1].Trim())
$env:OLLAMA_HOST = "$($address.Host):$($address.Port)"
$env:OLLAMA_IGPU_ENABLE = '1'

try {
    Invoke-RestMethod -Uri "$($address.AbsoluteUri.TrimEnd('/'))/api/tags" -TimeoutSec 2 | Out-Null
    Write-Output "Ollama is already running at $($address.AbsoluteUri)"
    exit 0
} catch {
    $executable = (Get-Command ollama -ErrorAction Stop).Source
    Start-Process -FilePath $executable -ArgumentList 'serve' -WindowStyle Hidden | Out-Null
}

for ($attempt = 0; $attempt -lt 20; $attempt++) {
    Start-Sleep -Milliseconds 500
    try {
        Invoke-RestMethod -Uri "$($address.AbsoluteUri.TrimEnd('/'))/api/tags" -TimeoutSec 2 | Out-Null
        Write-Output "Ollama is ready at $($address.AbsoluteUri)"
        exit 0
    } catch { }
}

throw "Ollama did not start at $($address.AbsoluteUri). Check whether the port is available."
