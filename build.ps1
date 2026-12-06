Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

New-Item -ItemType Directory -Force -Path "out/classes" | Out-Null

$sources = @(Get-ChildItem -Path "src/main" -Filter "*.java" -Recurse | ForEach-Object { $_.FullName })
if ($sources.Count -eq 0) {
    throw "No Java source files found under src/main."
}

$argFile = "out/sources.txt"
[System.IO.File]::WriteAllLines((Resolve-Path "out").Path + "\sources.txt", $sources, [System.Text.UTF8Encoding]::new($false))

& javac --release 21 -encoding UTF-8 -d "out/classes" "@$argFile"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Build succeeded: $($sources.Count) files compiled to out/classes." -ForegroundColor Green