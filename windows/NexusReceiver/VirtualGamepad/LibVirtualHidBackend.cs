using System.Runtime.InteropServices;
using NexusReceiver.Models;

namespace NexusReceiver.VirtualGamepad;

/// <summary>
/// Real Windows virtual Xbox 360 controller backend powered by LizardByte libvirtualhid
/// (user-mode UMDF2 + Virtual HID Framework driver). Never silently fakes a hardware controller.
/// </summary>
public sealed class LibVirtualHidBackend : IVirtualGamepadBackend
{
    private const string BridgeDll = "NexusVirtualHidBridge.dll";

    [StructLayout(LayoutKind.Sequential, Pack = 1)]
    private struct NativeGamepadReport
    {
        public ushort Buttons;
        public byte Lt;
        public byte Rt;
        public short Lx;
        public short Ly;
        public short Rx;
        public short Ry;
    }

    [DllImport(BridgeDll, CallingConvention = CallingConvention.Cdecl)]
    private static extern int nexus_vhid_init();

    [DllImport(BridgeDll, CallingConvention = CallingConvention.Cdecl)]
    private static extern int nexus_vhid_create_xbox360();

    [DllImport(BridgeDll, CallingConvention = CallingConvention.Cdecl)]
    private static extern int nexus_vhid_submit_report(ref NativeGamepadReport report);

    [DllImport(BridgeDll, CallingConvention = CallingConvention.Cdecl)]
    private static extern int nexus_vhid_reset_neutral();

    [DllImport(BridgeDll, CallingConvention = CallingConvention.Cdecl)]
    private static extern int nexus_vhid_destroy();

    [DllImport(BridgeDll, CallingConvention = CallingConvention.Cdecl)]
    private static extern void nexus_vhid_normalize_to_report(
        ushort buttons, float lx, float ly, float rx, float ry, float lt, float rt,
        out NativeGamepadReport outReport);

    public BackendKind Kind => BackendKind.LibVirtualHidXbox360;
    public string DisplayName => "LizardByte libvirtualhid (UMDF2/VHF Xbox 360)";
    public bool IsHardwareXboxDriver => true;
    public bool IsConnected { get; private set; }
    public string StatusMessage { get; private set; } = "Not initialized";

    public bool Connect()
    {
        try
        {
            int initRes = nexus_vhid_init();
            if (initRes != 0)
            {
                StatusMessage = $"libvirtualhid driver unavailable (code {initRes}). Install LizardByte Virtual HID Driver.";
                return false;
            }
            int createRes = nexus_vhid_create_xbox360();
            if (createRes == -3)
            {
                StatusMessage = "LizardByte Virtual HID Driver requires an active Windows driver license.";
                nexus_vhid_destroy();
                return false;
            }
            if (createRes != 0)
            {
                StatusMessage = $"Failed to create virtual Xbox 360 device (code {createRes}).";
                nexus_vhid_destroy();
                return false;
            }
            IsConnected = true;
            StatusMessage = "Virtual Xbox 360 Controller Active (UMDF2/VHF)";
            ResetNeutral();
            return true;
        }
        catch (DllNotFoundException)
        {
            StatusMessage = "NexusVirtualHidBridge.dll not found. Run scripts/build_all.ps1 with libvirtualhid SDK.";
            return false;
        }
        catch (Exception ex)
        {
            StatusMessage = $"Virtual HID error: {ex.Message}";
            return false;
        }
    }

    public bool SubmitState(GamepadInputState state)
    {
        if (!IsConnected) return false;
        if (!state.IsValid())
        {
            ResetNeutral();
            return false;
        }
        nexus_vhid_normalize_to_report(
            state.Buttons, state.LeftX, state.LeftY, state.RightX, state.RightY,
            state.LeftTrigger, state.RightTrigger, out var report);
        return nexus_vhid_submit_report(ref report) == 0;
    }

    public void ResetNeutral()
    {
        if (!IsConnected) return;
        try { nexus_vhid_reset_neutral(); } catch { /* ignore during shutdown */ }
    }

    public void Disconnect()
    {
        if (!IsConnected) return;
        ResetNeutral();
        try { nexus_vhid_destroy(); } catch { /* ignore */ }
        IsConnected = false;
        StatusMessage = "Disconnected";
    }

    public void Dispose() => Disconnect();
}
