param(
    [string]$SourceRoot = "$PSScriptRoot\..\androidApp\src\main\kotlin\com\ryntra\mobile",
    [string]$TargetRoot = "$PSScriptRoot\..\desktopApp\src\main\kotlin\com\ryntra\mobile"
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path $SourceRoot)) {
    throw "Source root not found: $SourceRoot"
}
$SourceRoot = (Resolve-Path $SourceRoot).Path
$TargetRoot = ($TargetRoot | ForEach-Object { $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($_) })

# Files that do not make sense on the desktop client (Glance widgets and their
# renderers) or that need a hand-written port. DashboardScreen navigates from a
# Windows side pane instead of the phone's tab bar, and LoginScreen loads its logo
# through Compose resources; port Android changes to them by hand.
$excluded = @(
    'ui\dashboard\DashboardScreen.kt',
    'ui\login\LoginScreen.kt'
)

# Import lines that must change in every copied file. Order matters: the more
# specific paths are rewritten first.
$importRewrites = [ordered]@{
    'androidx.compose.ui.res.stringResource'   = 'com.ryntra.mobile.strings.stringResource'
    'androidx.compose.ui.res.pluralStringResource' = 'com.ryntra.mobile.strings.pluralStringResource'
    'androidx.activity.compose.BackHandler'    = 'com.ryntra.mobile.platform.BackHandler'
}

function Copy-PortedFile {
    param([string]$Source, [string]$Destination)
    $content = Get-Content $Source -Raw -Encoding UTF8
    if ($null -eq $content) { $content = "" }
    foreach ($property in $importRewrites.Keys) {
        $content = $content.Replace("import $property", "import $($importRewrites[$property])")
    }
    $dir = Split-Path $Destination
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    Set-Content -Path $Destination -Value $content -Encoding UTF8 -NoNewline
}

$copied = 0
$skipped = @()
Get-ChildItem -Recurse -File -Path $SourceRoot -Filter *.kt | ForEach-Object {
    $relative = $_.FullName.Substring($SourceRoot.Length + 1)
    if ($relative -like 'widgets\*') { $skipped += $relative; return }
    if ($excluded -contains $relative) { $skipped += $relative; return }
    if ($relative -eq 'RyntraViewModel.kt') { $skipped += $relative; return }
    if ($relative -eq 'MainActivity.kt') { $skipped += $relative; return }
    if ($relative -eq 'RyntraApplication.kt') { $skipped += $relative; return }
    if ($relative -like 'auth\*') { $skipped += $relative; return }
    if ($relative -like 'notifications\*') { $skipped += $relative; return }
    if ($relative -like 'media\*') { $skipped += $relative; return }
    if ($relative -like 'security\*') { $skipped += $relative; return }
    if ($relative -eq 'preferences\RyntraPreferences.kt') { $skipped += $relative; return }
    if ($relative -eq 'preferences\SearchHistoryStore.kt') { $skipped += $relative; return }
    if ($relative -eq 'preferences\AppLocale.kt') { $skipped += $relative; return }
    if ($relative -eq 'ui\RyntraApp.kt') { $skipped += $relative; return }
    if ($relative -eq 'ui\theme\RyntraTheme.kt') { $skipped += $relative; return }
    Copy-PortedFile -Source $_.FullName -Destination (Join-Path $TargetRoot $relative)
    $copied++
}

Write-Host "Copied $copied files."
$skipped | ForEach-Object { Write-Host "Skipped: $_" }
