param(
  [Parameter(Mandatory = $true)]
  [string] $WikiDirectory
)

$ErrorActionPreference = 'Stop'

$sourceDirectory = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..\docs')).Path
$targetDirectory = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($WikiDirectory)
New-Item -ItemType Directory -Force -Path $targetDirectory | Out-Null

# The Winter version comes from gradle.properties, so a new major version needs no change here.
$properties = Get-Content -LiteralPath (Join-Path $PSScriptRoot '..\gradle.properties')
$version = ($properties | Where-Object { $_ -match '^version\s*=' }) -replace '^version\s*=\s*', '' -replace '-SNAPSHOT$', ''
if (-not $version) {
  throw 'gradle.properties does not declare a version.'
}
$major = $version.Split('.')[0]

# Windows PowerShell and PowerShell 7 use different default encodings. Always read and write UTF-8 without a BOM.
$utf8 = New-Object System.Text.UTF8Encoding($false)

function Read-Page([string] $path) {
  return [System.IO.File]::ReadAllText($path, $utf8).Replace("`r`n", "`n")
}

function Write-Page([string] $name, [string] $content) {
  [System.IO.File]::WriteAllText((Join-Path $targetDirectory $name), $content.TrimEnd("`n") + "`n", $utf8)
}

function Convert-Links([string] $content) {
  return [regex]::Replace($content, '\]\((?<page>[a-z0-9-]+)\.md(?<fragment>#[^)]+)?\)', '](${page}${fragment})')
}

foreach ($file in Get-ChildItem -LiteralPath $sourceDirectory -Filter '*.md' -File) {
  if ($file.Name -ne 'README.md') {
    Write-Page $file.Name (Convert-Links (Read-Page $file.FullName))
  }
}

$index = Read-Page (Join-Path $sourceDirectory 'README.md')
if ($index.IndexOf('## Start here') -lt 0) {
  throw 'Documentation index is missing its Start here section.'
}
$wikiHome = $index.Substring($index.IndexOf('## Start here'))
Write-Page 'Home.md' (Convert-Links @"
# Winter $major Wiki

These pages mirror the versioned guides in the $version branch's docs directory. For Winter 3, the latest release, read the [3.0.0 guides](https://github.com/thewinterframework/winter/tree/3.0.0/docs).

$wikiHome
"@.Replace("`r`n", "`n"))

Write-Page '_Sidebar.md' @"
**Winter $major**

- [Home](Home)
- [Getting started](getting-started)
- [Configuration](configuration)
- [Architecture](architecture)
- [Components](components)
- [Lifecycle and modules](lifecycle)
- [Dependency injection](dependency-injection)
- [Exposed APIs and multi-module builds](expose-and-multi-module)
- [Conditions and decorators](conditions-and-decorators)
- [Scheduling](scheduling)
- [Paper integration](paper-and-yaml)
- [Velocity integration](velocity)
- [Text and utilities](utilities)
- [Testing](testing)
- [Extension points](extensions)
- [API map](api-reference)
- [Migration](migration)
- [Troubleshooting](troubleshooting)

**Addons**

- [Configuration addon](https://github.com/thewinterframework/configuration/tree/4.0.0)
- [Command addon](https://github.com/thewinterframework/command/tree/5.0.0)
"@.Replace("`r`n", "`n")

Write-Output "Synced $((Get-ChildItem -LiteralPath $targetDirectory -Filter '*.md' -File).Count) wiki pages to $targetDirectory"
