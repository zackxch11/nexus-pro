using NexusReceiver.VirtualGamepad;

namespace NexusReceiver.Networking;

/// <summary>
/// Mandatory safety watchdog: guarantees the virtual Xbox controller returns to
/// an all-zero neutral state if input stalls, times out, or drops.
/// </summary>
public sealed class InputWatchdog : IDisposable
{
    private readonly IVirtualGamepadBackend _backend;
    private readonly int _timeoutMs;
    private readonly System.Threading.Timer _timer;
    private long _lastPacketTicks;
    private volatile bool _active;

    public event Action<string>? SafetyResetTriggered;

    public InputWatchdog(IVirtualGamepadBackend backend, int timeoutMs = 500)
    {
        _backend = backend;
        _timeoutMs = Math.Clamp(timeoutMs, 250, 5000);
        _timer = new System.Threading.Timer(OnTick, null, Timeout.Infinite, Timeout.Infinite);
    }

    public void Arm()
    {
        Interlocked.Exchange(ref _lastPacketTicks, Environment.TickCount64);
        _active = true;
        _timer.Change(50, 50);
    }

    public void Feed() => Interlocked.Exchange(ref _lastPacketTicks, Environment.TickCount64);

    public void TriggerImmediateReset(string reason)
    {
        _active = false;
        _timer.Change(Timeout.Infinite, Timeout.Infinite);
        _backend.ResetNeutral();
        SafetyResetTriggered?.Invoke(reason);
    }

    private void OnTick(object? _)
    {
        if (!_active) return;
        long elapsed = Environment.TickCount64 - Interlocked.Read(ref _lastPacketTicks);
        if (elapsed > _timeoutMs)
        {
            TriggerImmediateReset($"Watchdog timeout ({elapsed} ms > {_timeoutMs} ms)");
        }
    }

    public void Dispose()
    {
        TriggerImmediateReset("Watchdog disposed");
        _timer.Dispose();
    }
}
