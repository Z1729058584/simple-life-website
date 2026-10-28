param([Parameter(Mandatory)][string]$BackupRoot)
$ErrorActionPreference='Stop'
$target='D:\XiaoQiangPet\XiaoQiangPet'
$data='C:\Users\15239\AppData\Local\XiaoQiangPet'
$backup=[IO.Path]::GetFullPath($BackupRoot)
if(-not (Test-Path -LiteralPath $backup -PathType Container)){throw 'Backup is missing'}

$dll=Join-Path $target 'XiaoQiangPet.dll'
$exe=Join-Path $target 'XiaoQiangPet.exe'
$expectedDll='50C29164613566218C3CCD712318E076FB72CF15DFCDA3F3320403DF3277006B'
$actualDll=(Get-FileHash -LiteralPath $dll -Algorithm SHA256).Hash
if($actualDll -ne $expectedDll){throw 'Installed DLL differs from reviewed candidate'}
$dllVersion=(Get-Item -LiteralPath $dll).VersionInfo.FileVersion
$exeVersion=(Get-Item -LiteralPath $exe).VersionInfo.FileVersion
if($dllVersion -ne '2.19.14.0' -or $exeVersion -ne '2.19.14.0'){
    throw "Unexpected installed versions: DLL=$dllVersion EXE=$exeVersion"
}

$inventory=@(Get-Content -LiteralPath (Join-Path $backup 'file-inventory.json') -Raw | ConvertFrom-Json)
$originalData=@($inventory | Where-Object Area -eq 'data')
$missing=0
$changed=0
foreach($row in $originalData){
    $file=Join-Path $data $row.RelativePath
    if(-not (Test-Path -LiteralPath $file -PathType Leaf)){$missing++;continue}
    if((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $row.SHA256){$changed++}
}
if($missing){throw "$missing original data files are missing"}

$key='HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\{D752389A-6CD9-47E0-BE2D-B5591F0E4231}_is1'
$registration=Get-ItemProperty -LiteralPath $key -ErrorAction Stop
$location=[IO.Path]::GetFullPath($registration.InstallLocation).TrimEnd('\')
if($location -ne $target){throw 'Installer registration points to another directory'}
$shortcuts=@(Get-Content -LiteralPath (Join-Path $backup 'shortcut-inventory.json') -Raw | ConvertFrom-Json)
$shell=New-Object -ComObject WScript.Shell
$shortcutChanges=0
foreach($record in $shortcuts){
    if(-not (Test-Path -LiteralPath $record.Path -PathType Leaf)){$shortcutChanges++;continue}
    $current=$shell.CreateShortcut($record.Path)
    if($current.TargetPath -ne $record.TargetPath -or $current.Arguments -ne $record.Arguments){$shortcutChanges++}
}

[pscustomobject]@{
    InstalledDllVersion=$dllVersion
    InstalledExeVersion=$exeVersion
    DllMatchesCandidate=$true
    OriginalDataFiles=$originalData.Count
    MissingOriginalData=$missing
    ChangedOriginalData=$changed
    RegistrationVersion=$registration.DisplayVersion
    RegistrationLocation=$location
    ShortcutsChecked=$shortcuts.Count
    ChangedShortcuts=$shortcutChanges
} | ConvertTo-Json
