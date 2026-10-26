$ErrorActionPreference = 'Stop'

$backupRoot = 'D:\outputs\桌宠覆盖升级备份-2.19.10-20261026'
$programRoot = 'D:\XiaoQiangPet\XiaoQiangPet'
$candidateRoot = 'D:\outputs\小强桌宠-v2.19.10-聊天无额度候选\portable'
$registryKey = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\{D752389A-6CD9-47E0-BE2D-B5591F0E4231}_is1'
$manifest = @(Get-Content -Raw -LiteralPath (Join-Path $backupRoot 'file-manifest-before.json') | ConvertFrom-Json)

$backupErrors = [System.Collections.Generic.List[string]]::new()
$dataChanges = [System.Collections.Generic.List[string]]::new()
foreach ($item in $manifest) {
    if (!(Test-Path -LiteralPath $item.Backup) -or
        (Get-FileHash -LiteralPath $item.Backup -Algorithm SHA256).Hash -ne $item.SHA256) {
        $backupErrors.Add($item.Label)
    }
    if ($item.Label -eq 'user-data') {
        if (!(Test-Path -LiteralPath $item.Source) -or
            (Get-FileHash -LiteralPath $item.Source -Algorithm SHA256).Hash -ne $item.SHA256) {
            $dataChanges.Add((Split-Path -Path $item.Source -Leaf))
        }
    }
}

$programErrors = [System.Collections.Generic.List[string]]::new()
$candidateFiles = @(Get-ChildItem -LiteralPath $candidateRoot -File -Recurse -Force)
foreach ($file in $candidateFiles) {
    $relative = $file.FullName.Substring($candidateRoot.Length).TrimStart('\')
    $installed = Join-Path $programRoot $relative
    if (!(Test-Path -LiteralPath $installed) -or
        (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash -ne
        (Get-FileHash -LiteralPath $installed -Algorithm SHA256).Hash) {
        $programErrors.Add($relative)
    }
}

$version = (Get-Item -LiteralPath (Join-Path $programRoot 'XiaoQiangPet.exe')).VersionInfo.FileVersion
$registration = Get-ItemProperty -LiteralPath $registryKey
$processes = @(Get-Process -Name XiaoQiangPet -ErrorAction SilentlyContinue)
$result = [pscustomobject]@{
    Version = $version
    RegisteredVersion = $registration.DisplayVersion
    RegisteredName = $registration.DisplayName
    RegisteredInstallDate = $registration.InstallDate
    RegisteredPathMatches = $registration.InstallLocation.TrimEnd('\') -eq $programRoot
    CandidateFiles = $candidateFiles.Count
    ProgramErrors = @($programErrors)
    BackupFiles = $manifest.Count
    BackupErrors = @($backupErrors)
    DataChangesSinceBackup = @($dataChanges)
    RunningProcesses = $processes.Count
    InstallLogExists = Test-Path -LiteralPath (Join-Path $backupRoot 'install-2.19.10.log')
}
$result | ConvertTo-Json -Depth 4
if ($version -ne '2.19.10.0' -or $registration.DisplayVersion -ne '2.19.10' -or
    $registration.DisplayName -ne '小强桌面宠物 2.19.10' -or
    !$result.RegisteredPathMatches -or $candidateFiles.Count -ne 501 -or
    $programErrors.Count -gt 0 -or $backupErrors.Count -gt 0) {
    throw 'Installation audit failed; retain backup and inspect before further testing.'
}
