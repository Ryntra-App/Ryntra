param(
    [string]$OutDir = "$PSScriptRoot\..\desktopApp\src\main\resources\strings",
    [string]$RFile = "$PSScriptRoot\..\desktopApp\src\main\kotlin\com\ryntra\mobile\RStrings.kt"
)

$ErrorActionPreference = "Stop"

function Convert-AndroidEscape {
    param([string]$Value)
    # Reverse what aapt does when reading values/strings.xml: XML entities first,
    # then the backslash escapes Android stores inside the XML text.
    $v = $Value
    $v = $v -replace '&quot;', '"'
    $v = $v -replace '&apos;', "'"
    $v = $v -replace '&lt;', '<'
    $v = $v -replace '&gt;', '>'
    $v = $v -replace '&amp;', '&'
    $v = $v -replace '\\n', "`n"
    $v = $v -replace '\\t', "`t"
    $v = $v -replace "\\'", "'"
    $v = $v -replace '\\"', '"'
    $v = $v -replace '\\\\', '\'
    $v = $v -replace '@', '@'
    $v = $v.Trim()
    return $v
}

function Read-StringsXml {
    param([string]$Path)
    $raw = Get-Content $Path -Raw -Encoding UTF8
    $map = [ordered]@{}
    $regex = [regex]'<string name="([^"]+)"[^>]*>(.*?)</string>'
    foreach ($m in $regex.Matches($raw)) {
        $map[$m.Groups[1].Value] = Convert-AndroidEscape $m.Groups[2].Value
    }
    # Plurals: quantity -> text per plural name.
    $plurals = [ordered]@{}
    $pluralRegex = [regex]'<plurals name="([^"]+)"[^>]*>([\s\S]*?)</plurals>'
    $itemRegex = [regex]'<item quantity="(\w+)"[^>]*>(.*?)</item>'
    foreach ($m in $pluralRegex.Matches($raw)) {
        $quantities = [ordered]@{}
        foreach ($item in $itemRegex.Matches($m.Groups[2].Value)) {
            $quantities[$item.Groups[1].Value] = Convert-AndroidEscape $item.Groups[2].Value
        }
        $plurals[$m.Groups[1].Value] = $quantities
    }
    return [pscustomobject]@{ Strings = $map; Plurals = $plurals }
}

$en = Read-StringsXml "$PSScriptRoot\..\androidApp\src\main\res\values\strings.xml"
$ru = Read-StringsXml "$PSScriptRoot\..\androidApp\src\main\res\values-ru\strings.xml"
$enStrings = $en.Strings
$ruStrings = $ru.Strings

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$enStrings | ConvertTo-Json | Set-Content "$OutDir\en.json" -Encoding UTF8
$ruStrings | ConvertTo-Json | Set-Content "$OutDir\ru.json" -Encoding UTF8
$en.Plurals | ConvertTo-Json -Depth 4 | Set-Content "$OutDir\en_plurals.json" -Encoding UTF8
$ru.Plurals | ConvertTo-Json -Depth 4 | Set-Content "$OutDir\ru_plurals.json" -Encoding UTF8

# Generate the R object the ported composables reference instead of the
# Android resource id class. Identifiers come from the English file, which
# is the source of truth; every key must exist in every locale.
$missing = @($enStrings.Keys | Where-Object { -not $ruStrings.Contains($_) })
if ($missing.Count -gt 0) {
    Write-Warning "Keys missing from ru.json: $($missing -join ', ')"
}

# Stable int ids, mirroring how the Android app hands @StringRes Int values
# around. 0 stays a sentinel for "no string", so ids start at 1. Plurals live
# in their own id space starting at 10_001.
$id = 1
$idProps = New-Object System.Collections.Generic.List[string]
$keyLiterals = New-Object System.Collections.Generic.List[string]
foreach ($key in $enStrings.Keys) {
    $idProps.Add("        val ``$key`` = $id")
    $keyLiterals.Add("`"$key`"")
    $id++
}
$idsBody = ($idProps -join "`n")
$keysBody = ($keyLiterals -join ", ")

$pluralId = 10001
$pluralIdProps = New-Object System.Collections.Generic.List[string]
$pluralKeyLiterals = New-Object System.Collections.Generic.List[string]
foreach ($key in $en.Plurals.Keys) {
    $pluralIdProps.Add("        val ``$key`` = $pluralId")
    $pluralKeyLiterals.Add("`"$key`"")
    $pluralId++
}
$pluralIdsBody = ($pluralIdProps -join "`n")
$pluralKeysBody = ($pluralKeyLiterals -join ", ")

$kt = @"
package com.ryntra.mobile

/**
 * Generated from androidApp/src/main/res/values/strings.xml by
 * tools/strings-to-desktop.ps1. Do not edit by hand: re-run the script.
 *
 * Ids are stable ints mirroring the Android resource names, so ported
 * composables keep their original `stringResource(R.string.x)` call
 * sites and their `@StringRes Int` parameters. Plurals use ids from
 * 10_001 upward.
 */
object R {
    object string {
$idsBody

        /** Id -> key, aligned with the ids above (id 1 = keys[0]). */
        @JvmField
        val keys = arrayOf($keysBody)
    }

    object plurals {
$pluralIdsBody

        /** Id -> key, aligned with the ids above (id 10001 = keys[0]). */
        @JvmField
        val keys = arrayOf($pluralKeysBody)
    }
}
"@

New-Item -ItemType Directory -Force -Path (Split-Path $RFile) | Out-Null
Set-Content $RFile $kt -Encoding UTF8

Write-Host "Wrote $OutDir\en.json ($($enStrings.Count) keys), $OutDir\ru.json ($($ruStrings.Count) keys), RStrings.kt ($($en.Plurals.Count) plurals)"
