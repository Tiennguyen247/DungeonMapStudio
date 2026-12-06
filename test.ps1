Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

& "$PSScriptRoot\build.ps1"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

New-Item -ItemType Directory -Force -Path "out/test-classes" | Out-Null

$mainSources = @(Get-ChildItem -Path "src/main" -Filter "*.java" -Recurse | ForEach-Object { $_.FullName })
$testSources = @(Get-ChildItem -Path "src/test" -Filter "*.java" -Recurse | ForEach-Object { $_.FullName })
$allSources = @($mainSources + $testSources)

$argFile = (Resolve-Path "out").Path + "\test-sources.txt"
[System.IO.File]::WriteAllLines($argFile, $allSources, [System.Text.UTF8Encoding]::new($false))

& javac --release 21 -encoding UTF-8 -d "out/test-classes" "@$argFile"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

& java -ea -cp "out/test-classes" test.dungeon.DungeonTestSuite
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }