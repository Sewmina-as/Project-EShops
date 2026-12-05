$ErrorActionPreference = "Stop"
Push-Location $PSScriptRoot
try {
    if (-not (Test-Path -LiteralPath ".env.demo")) {
        $random = [Security.Cryptography.RandomNumberGenerator]::Create()
        try {
            $bytes = New-Object byte[] 32
            $random.GetBytes($bytes)
            $password = [Convert]::ToBase64String($bytes)
            [IO.File]::WriteAllText((Join-Path $PSScriptRoot ".env.demo"), "POSTGRES_PASSWORD=$password")
        } finally { $random.Dispose() }
    }
    docker compose --env-file .env.demo -f compose.dev.yml up -d --build --wait
    if ($LASTEXITCODE -ne 0) { throw "Docker Compose failed. See the first pull, build or container error above. For container status run: docker compose --env-file .env.demo -f compose.dev.yml ps -a" }
    Write-Host "Kadevia is available at http://localhost:3000"
} finally { Pop-Location }
