# Bancada do alongamento de fontes do relógio (mesmo código do app: engine/VStem.kt).
# Uso: .\tools\stemlab.ps1 [fonte.ttf|pasta ...] [-Levels "1,1.6,2.2,3"] [-Text "17:43"] [-Px 200]
# Sem fontes, usa as do app (app/src/main/res/font). Abre a pasta com uma imagem por fonte.
[CmdletBinding(PositionalBinding = $false)]
param(
    [Parameter(ValueFromRemainingArguments = $true)][string[]]$Fonts,
    [string]$Levels = "1,1.6,2.2,3",
    [string]$Text = "0123456789: 17:43 13:14",
    [int]$Px = 70,
    [double]$Comp = 1.0,
    [double]$Smooth = -1.0,
    [string]$Out = (Join-Path $env:TEMP "prismlock-stemlab"),
    [switch]$NoOpen
)
$root = Split-Path $PSScriptRoot -Parent
if (Test-Path $Out) { Remove-Item -Recurse -Force $Out }
New-Item -ItemType Directory -Force $Out | Out-Null
$fontArg = if ($Fonts) { ($Fonts | ForEach-Object { (Resolve-Path $_).Path }) -join ';' } else { "" }
$props = @("-PSTEMLAB_OUT=$Out", "-PSTEMLAB_LEVELS=$Levels", "-PSTEMLAB_TEXT=$Text", "-PSTEMLAB_PX=$Px", "-PSTEMLAB_COMP=$([string]::Format([cultureinfo]::InvariantCulture, '{0}', $Comp))", "-PSTEMLAB_SMOOTH=$([string]::Format([cultureinfo]::InvariantCulture, '{0}', $Smooth))")
if ($fontArg) { $props += "-PSTEMLAB_FONTS=$fontArg" }
Write-Verbose ($props -join ' ')
& (Join-Path $root "gradlew.bat") -q -p $root @props :app:testDebugUnitTest --tests "*StemLabTest.renderGridWhenRequested" --rerun
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Get-ChildItem $Out -Filter *.png | ForEach-Object { $_.FullName }
if (-not $NoOpen) { Invoke-Item $Out }
