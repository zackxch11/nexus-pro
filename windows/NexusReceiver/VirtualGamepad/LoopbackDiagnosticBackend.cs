using NexusReceiver.Models;

namespace NexusReceiver.VirtualGamepad;

/// <summary>
/// Explicit diagnostic-only backend for UI testing and automated verification when
/// the Windows Virtual HID Driver is not installed. Clearly labeled as non-hardware.
/// </summary>
public sealed class LoopbackDiagnosticBackend : IVirtualGamepadBackend
{
    public BackendKind Kind => BackendKind.LoopbackDiagnosticOnly;
    public string DisplayName => "Diagnostic Loopback (No OS Virtual Driver)";
    public bool IsHardwareXboxDriver => false;
    public bool IsConnected { get; private set; }
    public string StatusMessage { get; private set; } = "Diagnostic mode — games will not see a virtual Xbox controller until libvirtualhid driver is installed.";
    public GamepadInputState LastState { get; private set; } = GamepadInputState.Neutral;

    public bool Connect()
    {
        IsConnected = true;
        LastState = GamepadInputState.Neutral;
        return true;
    }

    public bool SubmitState(GamepadInputState state)
    {
        if (!IsConnected) return false;
        LastState = state.IsValid() ? state : GamepadInputState.Neutral;
        return state.IsValid();
    }

    public void ResetNeutral() => LastState = GamepadInputState.Neutral;
    public void Disconnect() { ResetNeutral(); IsConnected = false; }
    public void Dispose() => Disconnect();
}
