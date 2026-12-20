using System;
using System.IO;
using System.Diagnostics;
using System.ServiceProcess;
using System.Security.Principal;
using System.Security.Cryptography;
using System.Runtime.InteropServices;
using Microsoft.Win32.SafeHandles;
using System.ComponentModel;
using System.Threading;

internal static class TunnelSetup {
    // Approved engine payload, pinned independently of the writable manifest.
    const string Core = "a27dc5971843205d4174d106a658e83a5733c0d986396792f746f0b694eeeca1";
    const string Tun = "23b499e01b1ed5f13fa18a869eaa59fc6236e1119af5fb7bb6963c503baf2c49";
    const string Service = "FirefoxVPNTun";

    static FileStream OpenVerified(string file, string expected) {
        var stream = new FileStream(file, FileMode.Open, FileAccess.Read, FileShare.Read);
        try {
            using (var sha = SHA256.Create()) {
                string hash = BitConverter.ToString(sha.ComputeHash(stream)).Replace("-", "");
                if (!String.Equals(hash,expected,StringComparison.OrdinalIgnoreCase))
                    throw new InvalidDataException("ONYX integrity check failed for " + Path.GetFileName(file));
            }
            return stream;
        } catch { stream.Dispose(); throw; }
    }

    internal static void Verify(string root) {
        string dir=Path.Combine(root,"core");
        foreach(string prefix in new[]{"onyx","iii85iii","firefox-vpn"}) {
            using(OpenVerified(Path.Combine(dir,prefix+"-core.exe"),Core)) {}
            using(OpenVerified(Path.Combine(dir,prefix+"-tun.exe"),Tun)) {}
        }
    }

    [DllImport("kernel32.dll",CharSet=CharSet.Unicode,SetLastError=true)]
    static extern SafeFileHandle CreateFile(string path,uint access,uint sharing,IntPtr attributes,uint disposition,uint flags,IntPtr template);

    // Probe with the same minimal read/write permissions as the Go client.
    // SECURITY_IDENTIFICATION prevents the server from impersonating the caller.
    internal static bool Ready() {
        try {
            using(var service=new ServiceController(Service)) {
                if(service.Status!=ServiceControllerStatus.Running)return false;
            }
            using(var pipe=CreateFile(@"\\.\pipe\firefox-vpn-tun",0x80000002,0,IntPtr.Zero,3,0x110000,IntPtr.Zero))
                return !pipe.IsInvalid;
        } catch(InvalidOperationException){return false;}
          catch(Win32Exception){return false;}
    }

    internal static ProcessStartInfo Request(string root) {
        using(var user=WindowsIdentity.GetCurrent()) {
            string dir=Path.Combine(root,"core");
            return new ProcessStartInfo(Path.Combine(dir,"onyx-tun.exe"),
                "install-as-admin -user "+user.User.Value) {
                UseShellExecute=true, Verb="runas", WorkingDirectory=dir
            };
        }
    }

    static bool LegacyService() {
        string path=Convert.ToString(Microsoft.Win32.Registry.GetValue(
            @"HKEY_LOCAL_MACHINE\SYSTEM\CurrentControlSet\Services\FirefoxVPNTun","ImagePath",""));
        return path.IndexOf(@"\III85III VPN\iii85iii-tun.exe",StringComparison.OrdinalIgnoreCase)>=0;
    }

    internal static void Ensure(string root,bool repair) {
        if(!repair && LegacyService())repair=true;
        EnsureWith(repair,Ready,delegate { Install(root); },Thread.Sleep);
    }
    internal static void EnsureWith(bool repair,Func<bool> ready,Action install,Action<int> delay) {
        if(!repair) {
            for(int i=0;i<5;i++){if(ready())return;delay(250);}
        }
        install();
        for(int i=0;i<60;i++){if(ready())return;delay(250);}
        throw new IOException("The ONYX tunnel service did not become available. Use Repair VPN and check Windows service permissions.");
    }
    static void Install(string root) {
        var request=Request(root);
        using(OpenVerified(request.FileName,Tun)) {
            try {
                using(var child=Process.Start(request)) {
                    if(child==null)throw new IOException("Windows could not start ONYX tunnel setup.");
                    if(!child.WaitForExit(90000))throw new IOException("Tunnel setup is still pending. Check Windows before retrying.");
                    if(child.ExitCode!=0)throw new IOException("Tunnel setup failed (exit "+child.ExitCode+"). Check the Windows service and retry Repair VPN.");
                }
            } catch(Win32Exception ex) {
                if(ex.NativeErrorCode==1223)throw new OperationCanceledException("Windows approval cancelled. Select Connect again to install the VPN service.");
                throw;
            }
        }
    }
}
