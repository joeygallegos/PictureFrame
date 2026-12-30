param([string] $SigningDirectory = $env:PICFRAME_SIGNING_DIRECTORY)

$ErrorActionPreference = 'Stop'
if (-not $SigningDirectory) {
    $settings = Join-Path $PSScriptRoot '.picframe-local.psd1'
    if (Test-Path -LiteralPath $settings -PathType Leaf) {
        $SigningDirectory = (Import-PowerShellDataFile -LiteralPath $settings).SigningDirectory
    }
}
if (-not $SigningDirectory) {
    throw 'Set PICFRAME_SIGNING_DIRECTORY or configure SigningDirectory in .picframe-local.psd1.'
}
& (Join-Path $PSScriptRoot 'outputs\android\build.ps1') -SigningDirectory $SigningDirectory
