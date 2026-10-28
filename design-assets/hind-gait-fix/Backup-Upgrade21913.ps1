param([Parameter(Mandatory)][string]$BackupRoot)
$ErrorActionPreference='Stop'

$outputRoot=[IO.Path]::GetFullPath('D:\outputs')
$backup=[IO.Path]::GetFullPath($BackupRoot)
if (-not ($backup.StartsWith($outputRoot + [IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase))) {
    throw 'Backup path must be inside D:\outputs'
}
if (Test-Path -LiteralPath $backup) { throw 'Backup directory already exists' }
$sources=[ordered]@{
    program='D:\XiaoQiangPet\XiaoQiangPet'
    data='C:\Users\15239\AppData\Local\XiaoQiangPet'
}
foreach($source in $sources.Values) { if (-not (Test-Path -LiteralPath $source -PathType Container)) { throw "Missing source: $source" } }
$reparse=@(foreach($source in $sources.Values){Get-ChildItem -LiteralPath $source -Recurse -Force -Attributes ReparsePoint -ErrorAction Stop})
if($reparse.Count){throw 'Source contains reparse points; inspect before copying'}

New-Item -ItemType Directory -Path $backup -ErrorAction Stop | Out-Null
$inventories=@()
foreach($label in $sources.Keys){
    $source=$sources[$label]
    $destination=Join-Path $backup $label
    Copy-Item -LiteralPath $source -Destination $destination -Recurse -Force -ErrorAction Stop
    $original=@(Get-ChildItem -LiteralPath $source -Recurse -File -Force -ErrorAction Stop)
    $copied=@(Get-ChildItem -LiteralPath $destination -Recurse -File -Force -ErrorAction Stop)
    if($original.Count -ne $copied.Count){throw "Backup count mismatch: $label"}
    foreach($file in $original){
        $relative=[IO.Path]::GetRelativePath($source,$file.FullName)
        $other=Join-Path $destination $relative
        if(-not (Test-Path -LiteralPath $other -PathType Leaf)){throw "Backup missing: $label/$relative"}
        $hash=(Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
        if((Get-FileHash -LiteralPath $other -Algorithm SHA256).Hash -ne $hash){throw "Backup hash mismatch: $label/$relative"}
        $inventories += [pscustomobject]@{Area=$label;RelativePath=$relative;Bytes=$file.Length;SHA256=$hash}
    }
}
$registry=@()
$registryRoots=@('HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall','HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall','HKLM:\Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall')
foreach($root in $registryRoots){
    foreach($key in @(Get-ChildItem -LiteralPath $root -ErrorAction SilentlyContinue)){
        if($key.PSChildName -like '*D752389A*' -or $key.GetValue('DisplayName') -like '*小强*'){
            $registry += [pscustomobject]@{Path=$key.Name;DisplayName=$key.GetValue('DisplayName');DisplayVersion=$key.GetValue('DisplayVersion');InstallLocation=$key.GetValue('InstallLocation');UninstallString=$key.GetValue('UninstallString')}
        }
    }
}
$shell=New-Object -ComObject WScript.Shell
$shortcutRoots=@([Environment]::GetFolderPath('Desktop'),[Environment]::GetFolderPath('StartMenu'))
$shortcuts=@()
foreach($root in $shortcutRoots){
    foreach($link in @(Get-ChildItem -LiteralPath $root -Filter '*.lnk' -File -Recurse -ErrorAction SilentlyContinue)){
        $shortcut=$shell.CreateShortcut($link.FullName)
        if($shortcut.TargetPath -like '*XiaoQiangPet*'){
            $shortcuts += [pscustomobject]@{Path=$link.FullName;TargetPath=$shortcut.TargetPath;Arguments=$shortcut.Arguments}
        }
    }
}
$inventories | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $backup 'file-inventory.json') -Encoding utf8
$registry | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $backup 'registration.json') -Encoding utf8
$shortcuts | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $backup 'shortcut-inventory.json') -Encoding utf8
[pscustomobject]@{BackupRoot=$backup;ProgramFiles=@($inventories|Where-Object Area -eq 'program').Count;DataFiles=@($inventories|Where-Object Area -eq 'data').Count;HashesVerified=$inventories.Count;RegistrationEntries=$registry.Count;Shortcuts=$shortcuts.Count} | ConvertTo-Json
