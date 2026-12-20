# ONYX Windows 1.1.36

This is a local Windows test build. The GitHub update feed is unchanged. The desktop and installer stay at normal user integrity. A missing, inaccessible or legacy tunnel service triggers a Windows UAC request for onyx-tun.exe. The initiating Windows SID is passed to the service installer. The desktop checks for the running service and opens its named pipe with limited permissions. An explicit Repair VPN can reinstall it.

## Build from a trusted checkout on Windows x64

Use Go 1.27.5, PowerShell 7 and the .NET Framework 4.x x64 compiler. Run from the repository root in a fresh output directory.

```powershell
$env:CGO_ENABLED='0'
./desktop/Build-Engine.ps1 -Destination "$PWD/build36"
./desktop/Package.ps1 -CoreDirectory "$PWD/build36/core" -Destination "$PWD/dist36"
./desktop/Test-Package.ps1 -PackageDirectory "$PWD/dist36"
./desktop/Test-Tunnel.ps1 -PackageDirectory "$PWD/dist36"
```

The desktop source pins the approved unsigned core and helper SHA-256 digests. If a rebuilt digest differs, stop and review the source, dependencies and compiler before approving a new build. For a signed release, use -RequireSignature -SigningThumbprint with a trusted code signing certificate when calling Package.ps1. This signs and timestamps both engine programs, the desktop and setup. The package pins the resulting signed engine digests. The signing branch needs a certificate to test.

## Verification

Run the new installer on a clean Windows x64 VM using a standard user. Check the Windows approval prompt, including approval with another administrator account. Check that the normal app can connect, that it does not prompt again after a restart, and that declining approval leaves the app usable with a retry. Check upgrade from the previous III85III VPN service, Easy Connect, disconnect, Repair VPN, and app rules. Do not overwrite an active production VPN to run these tests.

The local tests used an isolated data directory with no account and no route activation. Service installation, delays, cancellation, timeout and repair were simulated. Only access to the already installed service was probed. A live clean-system install and a routed network session remain unverified.
