param(
    [Parameter(Mandatory)][string]$InstallerPath,
    [Parameter(Mandatory)][ValidatePattern('^[A-Fa-f0-9]{64}$')][string]$ExpectedSHA256,
    [Parameter(Mandatory)][string]$ReadmePath,
    [Parameter(Mandatory)][string]$OutputDirectory
)
$ErrorActionPreference='Stop'
$InstallerPath=[IO.Path]::GetFullPath($InstallerPath)
$ReadmePath=[IO.Path]::GetFullPath($ReadmePath)
$OutputDirectory=[IO.Path]::GetFullPath($OutputDirectory)
if(Test-Path -LiteralPath $OutputDirectory){throw 'ZIP output directory already exists; refusing overwrite'}
$exe=Get-Item -LiteralPath $InstallerPath
if((Get-FileHash -LiteralPath $InstallerPath).Hash -ne $ExpectedSHA256){throw 'Original installer identity mismatch'}
New-Item -ItemType Directory -Path $OutputDirectory | Out-Null
$name=[IO.Path]::GetFileNameWithoutExtension($exe.Name)+'.zip'
$primary=Join-Path $OutputDirectory $name
$repeat=Join-Path $OutputDirectory 'reproducibility-copy.zip'
$checksums=$ExpectedSHA256.ToUpperInvariant()+'  '+$exe.Name+"`n"+(Get-FileHash -LiteralPath $ReadmePath).Hash+'  README-zh-CN.txt'+"`n"
$sumBytes=[Text.UTF8Encoding]::new($false).GetBytes($checksums)
function BuildZip([string]$path){
    $stream=[IO.File]::Open($path,[IO.FileMode]::CreateNew,[IO.FileAccess]::Write)
    $zip=[IO.Compression.ZipArchive]::new($stream,[IO.Compression.ZipArchiveMode]::Create)
    try{
        foreach($name in @($exe.Name,'README-zh-CN.txt','SHA256SUMS.txt') | Sort-Object -CaseSensitive){
            $entry=$zip.CreateEntry($name,[IO.Compression.CompressionLevel]::NoCompression)
            $entry.LastWriteTime=[DateTimeOffset]'2026-10-27T00:00:00Z'
            $entry.ExternalAttributes=0
            $output=$entry.Open()
            try{
                if($name -eq 'SHA256SUMS.txt'){$output.Write($sumBytes,0,$sumBytes.Length)}
                else{
                    $source=if($name -eq $exe.Name){$InstallerPath}else{$ReadmePath}
                    $input=[IO.File]::OpenRead($source)
                    try{$input.CopyTo($output)}finally{$input.Dispose()}
                }
            }finally{$output.Dispose()}
        }
    }finally{$zip.Dispose();$stream.Dispose()}
}
BuildZip $primary
BuildZip $repeat
$zipHash=(Get-FileHash -LiteralPath $primary).Hash
if($zipHash -ne (Get-FileHash -LiteralPath $repeat).Hash){throw 'ZIP reproducibility failed'}
$archive=[IO.Compression.ZipFile]::OpenRead($primary)
try{
    $entries=@(foreach($entry in $archive.Entries){
        $stream=$entry.Open()
        try{$hash=[Convert]::ToHexString([Security.Cryptography.SHA256]::HashData($stream))}finally{$stream.Dispose()}
        [pscustomobject]@{Name=$entry.FullName;Bytes=$entry.Length;SHA256=$hash;FixedDate=$entry.LastWriteTime.ToString('o')}
    })
}finally{$archive.Dispose()}
if($entries.Count -ne 3 -or @($entries | Where-Object {$_.Name -eq $exe.Name -and $_.SHA256 -eq $ExpectedSHA256 -and $_.Bytes -eq $exe.Length}).Count -ne 1){throw 'ZIP installer validation failed'}
$receipt=[ordered]@{ZipPath=$primary;ZipBytes=(Get-Item -LiteralPath $primary).Length;ZipSHA256=$zipHash;RebuiltTwiceByteIdentical=$true;Compression='Stored; fixed timestamps, entry order and external attributes';InstallerNotModified=$true;InstallerSHA256=$ExpectedSHA256.ToUpperInvariant();Entries=$entries;Installed=$false;Published=$false;SafetyWarningBypass=$false}
$receipt | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath (Join-Path $OutputDirectory 'zip-identity.json') -Encoding utf8
$receipt | ConvertTo-Json -Depth 6
