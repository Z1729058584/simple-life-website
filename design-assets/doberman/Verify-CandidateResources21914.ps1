$ErrorActionPreference='Stop'
$dll=Join-Path $PSScriptRoot 'publish-21914\XiaoQiangPet.dll'
$wanted=@{}
foreach($stage in @('Puppy','Junior','Adult')){
    $source=Join-Path (Join-Path $PSScriptRoot 'sprites') $stage
    foreach($file in Get-ChildItem -LiteralPath $source -Filter '*.png' -File){
        if($file.Name -in @('contact.png','walk-comparison.png','direction_front_concept.png')){continue}
        $key="assets/skins/doberman/$($stage.ToLowerInvariant())/$($file.Name.ToLowerInvariant())"
        $wanted[$key]=$file.FullName
    }
}
$wanted['assets/skins/schnauzer/walk_1.png']=Join-Path $PSScriptRoot '..\identity-audit\schnauzer-prototype\walk_1.png'
$assembly=[Reflection.Assembly]::LoadFrom($dll)
$reader=[System.Resources.ResourceReader]::new($assembly.GetManifestResourceStream('XiaoQiangPet.g.resources'))
$matched=@()
try{
    foreach($item in $reader){
        if(-not $wanted.ContainsKey($item.Key)){continue}
        $stream=$item.Value;$stream.Position=0
        $actual=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($stream))
        $expected=(Get-FileHash -LiteralPath $wanted[$item.Key] -Algorithm SHA256).Hash
        if($actual -ne $expected){throw "Embedded frame differs: $($item.Key)"}
        $matched += [pscustomobject]@{Resource=$item.Key;SHA256=$actual}
    }
}finally{$reader.Dispose()}
if($wanted.Count -ne 49 -or $matched.Count -ne $wanted.Count){throw "Expected 49 images, found $($matched.Count)"}
$matched|Sort-Object Resource|ConvertTo-Json -Depth 3|Set-Content -LiteralPath (Join-Path $PSScriptRoot 'candidate-21914-resource-hashes.json') -Encoding utf8
[pscustomobject]@{Version=$assembly.GetName().Version.ToString();DobermanSprites=48;SchnauzerCorrections=1;Matched=$matched.Count;DllSHA256=(Get-FileHash -LiteralPath $dll).Hash}|ConvertTo-Json
