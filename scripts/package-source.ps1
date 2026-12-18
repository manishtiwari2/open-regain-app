# ---------------------------------------------------------------------------
# package-source.ps1 — create the source ZIP for OpenStudy Focus (Windows).
#
# Usage (PowerShell, from the project root or anywhere):
#   powershell -ExecutionPolicy Bypass -File scripts\package-source.ps1
#   powershell -ExecutionPolicy Bypass -File scripts\package-source.ps1 -Version 1.2.0
#
# Output:
#   dist\open-study-focus-source-<version>.zip
#
# The archive contains the full source, docs, Gradle wrapper and these
# scripts, and EXCLUDES: .git, .gradle, build outputs, local.properties,
# IDE files, keys, caches and the dist folder itself.
# ---------------------------------------------------------------------------
param(
    [string]$Version = "1.0.0"
)

$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$Name = "open-study-focus-source-$Version"
$OutDir = Join-Path $Root "dist"
$ZipPath = Join-Path $OutDir "$Name.zip"
$Stage = Join-Path ([System.IO.Path]::GetTempPath()) ("osis-" + [System.Guid]::NewGuid().ToString("N"))
$Dest = Join-Path $Stage $Name

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
if (Test-Path $ZipPath) { Remove-Item $ZipPath -Force }
New-Item -ItemType Directory -Force -Path $Dest | Out-Null

# Excluded directory / file names (matched anywhere in the tree).
$excludeDirs = @(".git", ".gradle", ".kotlin", "build", "dist", ".idea", ".cxx", "node_modules")
$excludeFiles = @("local.properties", ".DS_Store", "Thumbs.db")
$excludeExtensions = @(".iml", ".apk", ".aab", ".keystore", ".jks", ".p12")

function Copy-Tree($source, $target) {
    foreach ($item in Get-ChildItem -Force -Path $source) {
        if ($item.PSIsContainer) {
            if ($excludeDirs -contains $item.Name) { continue }
            $childTarget = Join-Path $target $item.Name
            New-Item -ItemType Directory -Force -Path $childTarget | Out-Null
            Copy-Tree $item.FullName $childTarget
        } else {
            if ($excludeFiles -contains $item.Name) { continue }
            if ($excludeExtensions -contains $item.Extension) { continue }
            Copy-Item -Path $item.FullName -Destination (Join-Path $target $item.Name)
        }
    }
}

Copy-Tree $Root $Dest

Compress-Archive -Path $Stage\$Name -DestinationPath $ZipPath -Force

# --- Verification -------------------------------------------------------
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::OpenRead($ZipPath)
try {
    $entries = $archive.Entries | ForEach-Object { $_.FullName -replace "\\", "/" }
} finally {
    $archive.Dispose()
}

$required = @(
    "README.md",
    "LICENSE",
    "gradlew",
    "gradlew.bat",
    "gradle/wrapper/gradle-wrapper.jar",
    "scripts/package-source.sh"
)
foreach ($req in $required) {
    if (-not ($entries | Where-Object { $_ -like "*$req" })) {
        Write-Error "ERROR: missing required file in ZIP: $req"
        exit 1
    }
}
$forbidden = @("local.properties", "/.git/", "/build/", "/.gradle/", "/dist/")
foreach ($forb in $forbidden) {
    if ($entries | Where-Object { $_ -like "*$forb*" }) {
        Write-Error "ERROR: forbidden path in ZIP: $forb"
        exit 1
    }
}

Remove-Item -Recurse -Force $Stage
Write-Host "Created and verified: $ZipPath"
