Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

& "$PSScriptRoot\build.ps1"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$manifestPath = (Resolve-Path "out").Path + "\MANIFEST.MF"
$manifestLines = @(
    "Manifest-Version: 1.0",
    "Main-Class: main.ui.DungeonFrame",
    ""
)
[System.IO.File]::WriteAllLines($manifestPath, $manifestLines, [System.Text.UTF8Encoding]::new($false))

& jar cfm "out/dungeon-studio.jar" "$manifestPath" -C "out/classes" .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "Packaged out/dungeon-studio.jar successfully." -ForegroundColor Green