$ErrorActionPreference='Stop'
$assemblyPath='D:\XiaoQiangPet\XiaoQiangPet\XiaoQiangPet.dll'
$assets='E:\work-zht\createShortVideo\xiaoqiang-walk-validation\src\XiaoQiangPet\Assets'
$wanted=@('assets/sprites/idle_0.png','assets/sprites/eat_0.png',
    'assets/skins/schnauzer/idle_0.png','assets/skins/schnauzer/eat_0.png',
    'assets/skins/schnauzer/eat_bowl_0.png')
$wanted+=@(0..7|ForEach-Object {"assets/sprites/highdpi/walk_v11_$_.png"})
$wanted+=@(0..3|ForEach-Object {"assets/skins/schnauzer/walk_$_.png"})
$assembly=[Reflection.Assembly]::LoadFrom($assemblyPath)
$reader=[System.Resources.ResourceReader]::new($assembly.GetManifestResourceStream('XiaoQiangPet.g.resources'))
$result=@()
try {
    foreach($entry in $reader){
        if($wanted -notcontains $entry.Key){continue}
        $stream=$entry.Value
        $stream.Position=0
        $embeddedHash=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($stream))
        $relative=$entry.Key.Substring('assets/'.Length).Replace('/','\')
        $source=Join-Path $assets $relative
        $sourceHash=(Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash
        $result += [pscustomobject]@{Resource=$entry.Key;EmbeddedSHA256=$embeddedHash;SourceSHA256=$sourceHash;Match=($embeddedHash -eq $sourceHash)}
    }
} finally {$reader.Dispose()}
if($result.Count -ne $wanted.Count -or @($result|Where-Object {-not $_.Match}).Count){throw 'Installed resource audit failed'}
$result|Sort-Object Resource|ConvertTo-Json -Depth 4|Set-Content -LiteralPath (Join-Path $PSScriptRoot 'resource-hashes.json') -Encoding utf8
[pscustomobject]@{InstalledVersion=$assembly.GetName().Version.ToString();InstalledDllSHA256=(Get-FileHash -LiteralPath $assemblyPath).Hash;ExpectedResources=$wanted.Count;MatchingResources=$result.Count;Failed=0}|ConvertTo-Json
