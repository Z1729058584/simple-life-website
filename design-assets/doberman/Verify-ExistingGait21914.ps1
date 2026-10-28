$ErrorActionPreference='Stop'
$baselinePath=Join-Path $PSScriptRoot '..\hind-gait-fix\installed-21913-walk-resources.json'
$candidateDll=Join-Path $PSScriptRoot 'publish-21914\XiaoQiangPet.dll'
$baseline=@(Get-Content -LiteralPath $baselinePath -Raw | ConvertFrom-Json)
if($baseline.Count -ne 44){throw "Expected 44 baseline gait frames; found $($baseline.Count)"}
$wanted=@{}
foreach($row in $baseline){$wanted[$row.Resource]=$row.SHA256}
$assembly=[Reflection.Assembly]::LoadFrom($candidateDll)
$reader=[System.Resources.ResourceReader]::new($assembly.GetManifestResourceStream('XiaoQiangPet.g.resources'))
$found=0
$changed=@()
try{
    foreach($item in $reader){
        if(-not $wanted.ContainsKey($item.Key)){continue}
        $stream=$item.Value
        $stream.Position=0
        $actual=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($stream))
        $found++
        if($actual -ne $wanted[$item.Key]){$changed += $item.Key}
    }
}finally{$reader.Dispose()}
if($found -ne 44){throw "Expected 44 gait resources; found $found"}
if($changed.Count -ne 1 -or $changed[0] -ne 'assets/skins/schnauzer/walk_1.png'){
    throw "Unexpected gait resource changes: $($changed -join ', ')"
}
[pscustomobject]@{
    BaselineFrames=44
    UnchangedFrames=43
    IntendedSchnauzerCorrection=$changed[0]
    CandidateVersion=$assembly.GetName().Version.ToString()
} | ConvertTo-Json
