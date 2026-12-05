<#
.SYNOPSIS
    Merges the per-format latest-linux.yml files into the one a GitHub release publishes.

.DESCRIPTION
    The Nucleus plugin writes a latest-linux.yml next to each Linux package (deb, rpm,
    AppImage), each listing only its own file. A release can hold one latest-linux.yml, and the
    in-app updater picks from its file list the format Ryntra was installed as, so every
    package has to be in that one list. The first feed given supplies the top-level path and
    checksum, which only older electron-style clients read.

.EXAMPLE
    ./tools/merge-linux-update-feed.ps1 -Feeds deb/latest-linux.yml, rpm/latest-linux.yml, AppImage/latest-linux.yml -Output release/latest-linux.yml
#>
param(
    [Parameter(Mandatory)] [string[]] $Feeds,
    [Parameter(Mandatory)] [string] $Output
)

$ErrorActionPreference = 'Stop'

$header = $null
$entries = @()
foreach ($feed in $Feeds) {
    $lines = Get-Content -LiteralPath $feed
    $version = ($lines | Where-Object { $_ -match '^version:' } | Select-Object -First 1)
    if ($null -eq $header) {
        $header = @{
            Version = $version
            Tail = $lines | Where-Object { $_ -match '^(path|sha512|releaseDate):' }
        }
    } elseif ($version -ne $header.Version) {
        throw "$feed is for a different version: '$version', expected '$($header.Version)'"
    }
    $inFiles = $false
    foreach ($line in $lines) {
        if ($line -match '^files:') { $inFiles = $true; continue }
        if ($inFiles -and $line -match '^\S') { $inFiles = $false }
        if ($inFiles) { $entries += $line }
    }
}

$merged = @($header.Version, 'files:') + $entries + $header.Tail
(($merged -join "`n") + "`n") | Set-Content -LiteralPath $Output -NoNewline -Encoding utf8NoBOM
Write-Output "Wrote $Output with $(@($entries | Where-Object { $_ -match '- url:' }).Count) files"
