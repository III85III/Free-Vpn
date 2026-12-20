param([Parameter(Mandatory)][string]$CoreDirectory,[Parameter(Mandatory)][string]$Destination,[string]$SigningThumbprint,[switch]$RequireSignature)
$ErrorActionPreference='Stop'
if($RequireSignature -and !$SigningThumbprint){throw 'Code signing certificate required.'}
function Protect-OnyxBinary([string]$File) {
    if(!$SigningThumbprint){return}
    if($SigningThumbprint -notmatch '^[0-9a-f]{40}$'){throw 'Invalid signing certificate thumbprint.'}
    $cert=Get-ChildItem Cert:\CurrentUser\My,Cert:\LocalMachine\My -CodeSigningCert | Where-Object { $_.Thumbprint -eq $SigningThumbprint -and $_.HasPrivateKey -and $_.NotAfter -gt (Get-Date) } | Select-Object -First 1
    if(!$cert){throw 'A matching code signing certificate with a private key is required.'}
    $sig=Set-AuthenticodeSignature -LiteralPath $File -Certificate $cert -HashAlgorithm SHA256 -TimestampServer 'http://timestamp.digicert.com'
    if($sig.Status -ne 'Valid' -or !$sig.TimeStamperCertificate){throw 'Signing or timestamp validation failed.'}
}
$out=Join-Path $PSScriptRoot 'output'
$Destination=[IO.Path]::GetFullPath($Destination)
New-Item -Type Directory -Force -Path $Destination | Out-Null
$stage=Join-Path $Destination ('package-'+[guid]::NewGuid().ToString('N'))
New-Item -Type Directory -Path $stage | Out-Null
New-Item -ItemType Directory -Path "$stage/core","$stage/licenses","$stage/docs" | Out-Null
Copy-Item -LiteralPath "$PSScriptRoot/guide.html" -Destination "$stage/docs"
$manifest=Get-Content -LiteralPath "$CoreDirectory/manifest.json" -Raw | ConvertFrom-Json
$tunnelSource=Get-Content "$PSScriptRoot/TunnelSetup.cs" -Raw
$hashes=@{}
foreach($part in 'core','tun'){
    $name="onyx-$part.exe"
    $target="$stage/core/$name"
    Copy-Item -LiteralPath "$CoreDirectory/$name" -Destination $target
    $before=(Get-FileHash -LiteralPath $target).Hash.ToLowerInvariant()
    if($before -ne $manifest.$name -or !$tunnelSource.Contains($before)){throw "Unapproved engine build: $name"}
    Protect-OnyxBinary $target
    $after=(Get-FileHash -LiteralPath $target).Hash.ToLowerInvariant()
    $tunnelSource=$tunnelSource.Replace($before,$after)
    $hashes[$name]=$after
    foreach($prefix in 'iii85iii','firefox-vpn'){
        Copy-Item -LiteralPath $target -Destination "$stage/core/$prefix-$part.exe"
        $hashes["$prefix-$part.exe"]=$after
    }
}
$hashes|ConvertTo-Json|Set-Content "$stage/core/manifest.json" -Encoding ASCII
$tunnel=Join-Path $Destination ('TunnelSetup-'+[guid]::NewGuid().ToString('N')+'.cs')
[IO.File]::WriteAllText($tunnel,$tunnelSource)
& (Join-Path $PSScriptRoot 'Build.ps1') -TunnelSource $tunnel
Protect-OnyxBinary "$out/onyx_vpn.exe"
$files=@('onyx_vpn.exe','onyx_vpn.exe.config','Microsoft.Web.WebView2.Core.dll','Microsoft.Web.WebView2.WinForms.dll','WebView2Loader.dll','interface/index.html','interface/tailwind.css','interface/icon.png','assets/brand/onyx.ico','assets/brand/iii85iii-luxury.ico','assets/brand/iii85iii-luxury.png','assets/brand/infinity_loop.png','assets/fonts/Lato-Regular.ttf','assets/fonts/Lato-Bold.ttf','assets/fonts/Lato-Black.ttf','assets/fonts/OFL.txt','assets/fonts/Vazirmatn-Regular.ttf','assets/fonts/Vazirmatn-Bold.ttf','assets/fonts/Vazirmatn-OFL.txt')
foreach($file in $files){
    $target=Join-Path $stage $file
    New-Item -Type Directory -Force -Path (Split-Path $target) | Out-Null
    Copy-Item -LiteralPath (Join-Path $out $file) -Destination $target
}
foreach($name in @('GPL-3.0.txt','NOTICE.txt')){
    Copy-Item -LiteralPath "$PSScriptRoot/../licenses/$name" -Destination "$stage/licenses"
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip=Join-Path $Destination 'ONYX-Windows-x64.zip'
[IO.Compression.ZipFile]::CreateFromDirectory($stage,$zip)
$compiler=Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319/csc.exe'
$setup=(Resolve-Path (Join-Path $PSScriptRoot 'Setup.cs')).Path
$appManifest=(Resolve-Path (Join-Path $PSScriptRoot 'app.manifest')).Path
$icon=(Resolve-Path (Join-Path $out 'assets/brand/onyx.ico')).Path
$installer=Join-Path $Destination 'ONYX-VPN-Setup.exe'
& $compiler /nologo /r:System.ServiceProcess.dll /target:winexe /platform:x64 /optimize+ /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll /r:Microsoft.CSharp.dll /r:System.Windows.Forms.dll "/win32manifest:$appManifest" "/win32icon:$icon" "/resource:$zip,payload.zip" "/out:$installer" $setup $tunnel
if($LASTEXITCODE){throw 'Could not compile ONYX Setup.'}

Protect-OnyxBinary $installer
