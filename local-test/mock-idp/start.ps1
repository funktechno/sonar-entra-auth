# start.ps1 - run the mock identity provider on 127.0.0.1:9200 (see README.md).
# Usage: pwsh local-test/mock-idp/start.ps1
node (Join-Path $PSScriptRoot 'server.mjs')
