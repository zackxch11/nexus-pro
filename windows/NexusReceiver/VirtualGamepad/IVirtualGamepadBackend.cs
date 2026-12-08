using NexusReceiver.Models;

namespace NexusReceiver.VirtualGamepad;

public enum BackendKind
{
    ViiperFreeXbox360,
    LibVirtualHidXbox360,
    LoopbackDiagnosticOnly
}

public interface IVirtualGamepadBackend : IDisposable
{
    BackendKind Kind { get; }
    string DisplayName { get; }
    bool IsHardwareXboxDriver { get; }
    bool IsConnected { get; }
    string StatusMessage { get; }

    bool Connect();
    bool SubmitState(GamepadInputState state);
    void ResetNeutral();
    void Disconnect();
}
