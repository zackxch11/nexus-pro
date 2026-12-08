using System.ServiceProcess;

namespace NexusReceiver.VirtualGamepad;

public sealed record DriverHealthReport(
    bool BrokerServiceInstalled,
    bool BrokerServiceRunning,
    bool BridgeDllPresent,
    string Summary
);

public static class DriverStatusService
{
    public static DriverHealthReport Inspect()
    {
        bool dllPresent = File.Exists(Path.Combine(AppContext.BaseDirectory, "NexusVirtualHidBridge.dll"));
        bool installed = false;
        bool running = false;

        try
        {
            using var sc = new ServiceController("libvirtualhid_broker");
            installed = true;
            running = sc.Status == ServiceControllerStatus.Running;
        }
        catch
        {
            installed = false;
            running = false;
        }

        string summary = (installed, running, dllPresent) switch
        {
            (true, true, true) => "Ready — LizardByte libvirtualhid_broker running",
            (true, false, true) => "Driver installed but libvirtualhid_broker service is stopped",
            (false, _, _) => "LizardByte Virtual HID Driver not installed (Diagnostic mode only)",
            (_, _, false) => "Driver found, but NexusVirtualHidBridge.dll is missing"
        };

        return new DriverHealthReport(installed, running, dllPresent, summary);
    }
}
