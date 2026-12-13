# resetVersion.ps1 - put the poms back to the committed base version (0.1.0) after updateVersion.ps1.
# Usage: .\scripts\version\resetVersion.ps1
# Changes the working tree.
& (Join-Path $PSScriptRoot "updateVersion.ps1") -Version 0.1.0
