param(
    [switch]$Apply
)

$ErrorActionPreference = 'Stop'
$project = 'E:\work-zht\createShortVideo\xiaoqiang-walk-validation\src\XiaoQiangPet\Assets'
$staging = Join-Path $PSScriptRoot 'candidates'
$backupRoot = Join-Path $PSScriptRoot ('backup-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))

$groups = @(
    @{ Key='orange'; Relative='Skins\OrangeLonghair'; Prefix='walk'; Count=8 },
    @{ Key='bluewhite'; Relative='Skins\BlueWhiteFemale'; Prefix='walk'; Count=8 },
    @{ Key='ragdoll'; Relative='Skins\Ragdoll'; Prefix='walk'; Count=8 },
    @{ Key='schnauzer'; Relative='Skins\Schnauzer'; Prefix='walk'; Count=4 },
    @{ Key='kitten'; Relative='Skins\Growth\Kitten'; Prefix='walk'; Count=4 },
    @{ Key='junior'; Relative='Skins\Growth\Junior'; Prefix='walk'; Count=4 },
    @{ Key='xiaoqiang'; Relative='Sprites\HighDpi'; Prefix='walk_v11'; Count=8 }
)

$items = @()
foreach ($group in $groups) {
    for ($index=0; $index -lt $group.Count; $index++) {
        $name = '{0}_{1}.png' -f $group.Prefix, $index
        $original = Join-Path (Join-Path $project $group.Relative) $name
        $candidate = Join-Path (Join-Path $staging $group.Key) $name
        if (-not (Test-Path -LiteralPath $original -PathType Leaf)) { throw "Missing original: $original" }
        if (-not (Test-Path -LiteralPath $candidate -PathType Leaf)) { throw "Missing candidate: $candidate" }
        $items += [pscustomobject]@{ Original=$original; Candidate=$candidate; Relative=(Join-Path $group.Relative $name) }
    }
}

if (-not $Apply) {
    Write-Output "Dry run: $($items.Count) exact PNG files, no writes. Use -Apply to back up and replace source assets."
    exit 0
}

foreach ($item in $items) {
    $backup = Join-Path $backupRoot $item.Relative
    New-Item -ItemType Directory -Force -Path (Split-Path $backup -Parent) | Out-Null
    Copy-Item -LiteralPath $item.Original -Destination $backup
    if ((Get-FileHash -LiteralPath $item.Original -Algorithm SHA256).Hash -ne
        (Get-FileHash -LiteralPath $backup -Algorithm SHA256).Hash) { throw "Backup hash mismatch: $($item.Relative)" }
}

foreach ($item in $items) {
    Copy-Item -LiteralPath $item.Candidate -Destination $item.Original
    if ((Get-FileHash -LiteralPath $item.Candidate -Algorithm SHA256).Hash -ne
        (Get-FileHash -LiteralPath $item.Original -Algorithm SHA256).Hash) { throw "Applied hash mismatch: $($item.Relative)" }
}

Write-Output "Applied $($items.Count) PNGs. Original frames backed up at $backupRoot"
