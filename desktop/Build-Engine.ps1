param([Parameter(Mandatory)][string]$Destination,[string]$Go='go')
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath($Destination)
New-Item -ItemType Directory -Force -Path "$root/core","$root/docs" | Out-Null
Copy-Item -LiteralPath "$PSScriptRoot/guide.html" -Destination "$root/docs/guide.html"
Push-Location "$PSScriptRoot/../core"
try {
    if((& $Go env GOOS) -ne 'windows' -or (& $Go env GOARCH) -ne 'amd64'){throw 'Windows x64 is required.'}
    & $Go mod verify
    if($LASTEXITCODE){throw 'Module verification failed.'}
    $flags='-X github.com/III85III/ONYX/core/internal/version.Current=2.3.22'
    & $Go build -mod=readonly -buildvcs=false -trimpath -ldflags $flags -o "$root/core/onyx-core.exe" ./cmd/firefox-vpn-core
    if($LASTEXITCODE){throw 'Core build failed.'}
    & $Go build -mod=readonly -buildvcs=false -trimpath -tags with_gvisor -ldflags "-H windowsgui $flags" -o "$root/core/onyx-tun.exe" ./cmd/firefox-vpn-tun
    if($LASTEXITCODE){throw 'TUN build failed.'}
    $manifest=@{}
    foreach($part in 'core','tun'){
        $src="$root/core/onyx-$part.exe"
        $hash=(Get-FileHash -LiteralPath $src).Hash
        foreach($prefix in 'onyx','firefox-vpn','iii85iii'){
            $name="$prefix-$part.exe"
            if($prefix -ne 'onyx'){Copy-Item -LiteralPath $src -Destination "$root/core/$name"}
            $manifest[$name]=$hash
        }
    }
    $manifest | ConvertTo-Json | Set-Content -Encoding ASCII "$root/core/manifest.json"
} finally { Pop-Location }
