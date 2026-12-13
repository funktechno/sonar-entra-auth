# updateVersion.ps1 - stamp the version from version-*.txt into the pom (PowerShell twin of updateVersion.sh).
# Usage: .\scripts\version\updateVersion.ps1 [-Version X.Y.Z[-N]]
# Changes the working tree; resetVersion.ps1 puts the committed version back. Without a version-*.txt and no -Version
# it leaves the poms alone.
param([string]$Version = "")
$ErrorActionPreference = "Stop"
$repo = git -C $PSScriptRoot rev-parse --show-toplevel

if (-not $Version) {
    $versionFile = Get-ChildItem -Path $repo -Filter "version-*.txt" -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $versionFile) {
        Write-Warning "No version-*.txt found; poms left as they are."
        exit 0
    }
    $Version = ((Get-Content $versionFile.FullName | Where-Object { $_ -like 'version=*' } | Select-Object -First 1) -split '=', 2)[1]
}
if ($Version -notmatch '^\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?$') {
    throw "'$Version' is not a version this script stamps"
}

# Same rule as updateVersion.sh: the <version> after <artifactId>sonar-entra-auth is ours.
$pattern = '(<artifactId>sonar-entra-auth</artifactId>\s*(?:<groupId>[^<]*</groupId>\s*)?<version>)[^<]*(</version>)'
foreach ($pom in 'pom.xml') {
    $path = Join-Path $repo $pom
    $text = [System.IO.File]::ReadAllText($path)
    $text = [regex]::Replace($text, $pattern, { param($m) $m.Groups[1].Value + $Version + $m.Groups[2].Value })
    [System.IO.File]::WriteAllText($path, $text, (New-Object System.Text.UTF8Encoding $false))
}
Write-Host "Stamped version $Version into the poms"
