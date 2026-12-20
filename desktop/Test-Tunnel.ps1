param([Parameter(Mandatory)][string]$PackageDirectory)
$ErrorActionPreference='Stop'
$flags=[Reflection.BindingFlags]'Static,NonPublic'
$setup=[Reflection.Assembly]::LoadFile((Resolve-Path "$PackageDirectory/ONYX-VPN-Setup.exe").Path)
$testFolder=Join-Path ([IO.Path]::GetTempPath()) ('onyx-tunnel-test-'+[guid]::NewGuid().ToString('N'))
$versions=Join-Path $testFolder 'Versions'
$install=$setup.GetType('Setup',$true).GetMethod('Install',$flags)
$exe=$install.Invoke($null,[string[]]@($versions))
$root=Split-Path $exe
$app=[Reflection.Assembly]::LoadFile($exe)
foreach($asm in $setup,$app){
    $t=$asm.GetType('TunnelSetup',$true)
    $req=$t.GetMethod('Request',$flags).Invoke($null,[string[]]@($root))
    $sid=[Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    if(!$req.UseShellExecute -or $req.Verb -ne 'runas' -or $req.Arguments -ne "install-as-admin -user $sid" -or $req.FileName -ne "$root\core\onyx-tun.exe"){throw 'Incorrect UAC request'}
    $ensure=$t.GetMethod('EnsureWith',$flags)
    $script:installs=0
    $script:waits=0
    $start=[Action]{$script:installs++}
    $delay=[Action[int]]{param($ms) $script:waits++}
    $ensure.Invoke($null,@($false,[Func[bool]]{$true},$start,$delay))
    if($script:installs){throw 'Ready service prompted again'}
    $ensure.Invoke($null,@($false,[Func[bool]]{$script:installs -eq 1 -and $script:waits -gt 6},$start,$delay))
    if($script:installs -ne 1 -or $script:waits -ne 7){throw 'Missing service was not installed exactly once'}
    $ensure.Invoke($null,@($true,[Func[bool]]{$true},$start,$delay))
    if($script:installs -ne 2){throw 'Repair did not reinstall'}
    $cancelled=$false
    try{$ensure.Invoke($null,@($false,[Func[bool]]{$false},[Action]{throw 'cancelled'},$delay))}catch{$cancelled=$_.Exception.ToString().Contains('cancelled')}
    if(!$cancelled){throw 'Cancelled UAC was ignored'}
    $timeout=$false
    try{$ensure.Invoke($null,@($true,[Func[bool]]{$false},$start,$delay))}catch{$timeout=$_.Exception.ToString().Contains('did not become available')}
    if(!$timeout){throw 'Setup reported success without service readiness'}
    $t.GetMethod('Verify',$flags).Invoke($null,[string[]]@($root))
}
$helper=Join-Path $root 'core/onyx-tun.exe'
[IO.File]::AppendAllText($helper,'tampered')
$rejected=$false
try{$t.GetMethod('Verify',$flags).Invoke($null,[string[]]@($root))}catch{$rejected=$_.Exception.ToString().Contains('integrity check failed')}
if(!$rejected){throw 'Corrupted helper accepted'}
$repaired=$install.Invoke($null,[string[]]@($versions))
if($exe -eq $repaired){throw 'Unexpected reuse of corrupted installation'}
$t.GetMethod('Verify',$flags).Invoke($null,[string[]]@((Split-Path $repaired)))
"PASS: UAC request, simulated fresh install, repair, cancellation, timeout, tamper rejection and recovery."
"Live service pipe accessible to current user: "+$t.GetMethod('Ready',$flags).Invoke($null,@())

