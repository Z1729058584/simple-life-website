$ErrorActionPreference='Stop'
$dll='D:\XiaoQiangPet\XiaoQiangPet\XiaoQiangPet.dll'
$candidateRoot=Join-Path $PSScriptRoot 'candidates'
$groups=@(
    @{Key='xiaoqiang';Resource='assets/sprites/highdpi';Prefix='walk_v11';Count=8},
    @{Key='kitten';Resource='assets/skins/growth/kitten';Prefix='walk';Count=4},
    @{Key='junior';Resource='assets/skins/growth/junior';Prefix='walk';Count=4},
    @{Key='bluewhite';Resource='assets/skins/bluewhitefemale';Prefix='walk';Count=8},
    @{Key='ragdoll';Resource='assets/skins/ragdoll';Prefix='walk';Count=8},
    @{Key='orange';Resource='assets/skins/orangelonghair';Prefix='walk';Count=8},
    @{Key='schnauzer';Resource='assets/skins/schnauzer';Prefix='walk';Count=4}
)
$wanted=@{}
foreach($group in $groups){
    for($i=0;$i -lt $group.Count;$i++){
        $name="$($group.Prefix)_$i.png"
        $resource="$($group.Resource)/$name"
        $wanted[$resource]=(Join-Path (Join-Path $candidateRoot $group.Key) $name)
    }
}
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
if($matched.Count -ne $wanted.Count){throw "Expected $($wanted.Count) frames; found $($matched.Count)"}
$matched|Sort-Object Resource|ConvertTo-Json -Depth 3|Set-Content -LiteralPath (Join-Path $PSScriptRoot 'installed-21913-walk-resources.json') -Encoding utf8
[pscustomobject]@{InstalledVersion=$assembly.GetName().Version.ToString();Groups=$groups.Count;Frames=$matched.Count;Matched=$matched.Count;DLLSHA256=(Get-FileHash -LiteralPath $dll).Hash}|ConvertTo-Json
