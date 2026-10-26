$ErrorActionPreference = 'Stop'

$backupRoot = 'D:\outputs\桌宠覆盖升级备份-2.19.10-20261026'
$programRoot = 'D:\XiaoQiangPet\XiaoQiangPet'
$dataRoot = 'C:\Users\15239\AppData\Local\XiaoQiangPet'
$registryKey = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\{D752389A-6CD9-47E0-BE2D-B5591F0E4231}_is1'
$registryExport = 'HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\{D752389A-6CD9-47E0-BE2D-B5591F0E4231}_is1'
$shortcutPaths = @(
    'C:\Users\15239\Desktop\小强桌面宠物.lnk',
    'C:\Users\15239\AppData\Roaming\Microsoft\Windows\Start Menu\Programs\小强桌面宠物\小强桌面宠物.lnk',
    'C:\Users\15239\AppData\Roaming\Microsoft\Windows\Start Menu\Programs\小强桌面宠物\召回桌宠到主屏幕.lnk'
)

if (Test-Path -LiteralPath $backupRoot) { throw 'Backup folder already exists; stop before changing it.' }
if (Get-Process -Name XiaoQiangPet -ErrorAction SilentlyContinue) { throw 'Pet is still running.' }
if ($env:XIAOQIANG_DATA_DIR) { throw 'Custom data directory is configured; verify it before backup.' }
if (!(Test-Path -LiteralPath $programRoot) -or !(Test-Path -LiteralPath $dataRoot)) { throw 'Program or data directory is missing.' }
$exe = Join-Path $programRoot 'XiaoQiangPet.exe'
if ((Get-Item -LiteralPath $exe).VersionInfo.FileVersion -ne '2.19.9.0') { throw 'Installed version changed.' }
$registration = Get-ItemProperty -LiteralPath $registryKey
if ($registration.DisplayVersion -ne '2.19.8' -or
    $registration.DisplayName -ne '小强桌面宠物 2.19.8' -or
    $registration.InstallDate -ne '20261025' -or
    $registration.InstallLocation.TrimEnd('\') -ne $programRoot) {
    throw 'Registration changed from the recorded 2.19.9 post-install anomaly; inspect before backup.'
}
foreach ($shortcut in $shortcutPaths) { if (!(Test-Path -LiteralPath $shortcut)) { throw "Expected shortcut missing: $shortcut" } }

$sources = @(
    @{ Label = 'program'; Root = $programRoot },
    @{ Label = 'user-data'; Root = $dataRoot }
)
foreach ($source in $sources) {
    if (Get-ChildItem -LiteralPath $source.Root -Recurse -Force -Attributes ReparsePoint -ErrorAction SilentlyContinue) {
        throw "Reparse point found in $($source.Label); inspect before backup."
    }
}

New-Item -ItemType Directory -Path $backupRoot -ErrorAction Stop | Out-Null
$manifest = [System.Collections.Generic.List[object]]::new()
foreach ($source in $sources) {
    $root = $source.Root.TrimEnd('\')
    foreach ($file in Get-ChildItem -LiteralPath $root -File -Recurse -Force) {
        $relative = $file.FullName.Substring($root.Length).TrimStart('\')
        $target = Join-Path (Join-Path $backupRoot $source.Label) $relative
        New-Item -ItemType Directory -Path (Split-Path -Path $target -Parent) -Force | Out-Null
        $before = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
        Copy-Item -LiteralPath $file.FullName -Destination $target -ErrorAction Stop
        $copied = (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash
        $after = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
        if ($before -ne $copied -or $before -ne $after) { throw "Backup hash mismatch: $($file.FullName)" }
        $manifest.Add([pscustomobject]@{ Label = $source.Label; Source = $file.FullName; Backup = $target; Bytes = $file.Length; SHA256 = $before })
    }
}
for ($i = 0; $i -lt $shortcutPaths.Count; $i++) {
    $source = $shortcutPaths[$i]
    $target = Join-Path $backupRoot ("shortcuts\{0}-{1}" -f ($i + 1), (Split-Path -Path $source -Leaf))
    New-Item -ItemType Directory -Path (Split-Path -Path $target -Parent) -Force | Out-Null
    $before = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash
    Copy-Item -LiteralPath $source -Destination $target -ErrorAction Stop
    if ($before -ne (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -or
        $before -ne (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash) {
        throw "Shortcut backup hash mismatch: $source"
    }
    $manifest.Add([pscustomobject]@{ Label = 'shortcut'; Source = $source; Backup = $target; Bytes = (Get-Item -LiteralPath $source).Length; SHA256 = $before })
}

& reg.exe export $registryExport (Join-Path $backupRoot 'registration-before.reg') /y | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Uninstall registration export failed.' }
$manifest | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $backupRoot 'file-manifest-before.json') -Encoding utf8
$counts = $manifest | Group-Object Label | ForEach-Object { "{0}={1}" -f $_.Name, $_.Count }
Write-Output ("backup={0} files={1} {2} hashes=verified" -f $backupRoot, $manifest.Count, ($counts -join ' '))
