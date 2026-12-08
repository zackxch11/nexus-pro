using System.Text;
using System.Text.Json;
using NexusReceiver.Models;
using NexusReceiver.VirtualGamepad;
using Windows.Devices.Bluetooth.Rfcomm;
using Windows.Networking.Sockets;
using Windows.Storage.Streams;

namespace NexusReceiver.Networking;

/// <summary>
/// Direct Windows Bluetooth Classic (RFCOMM SPP) receiver using WinRT RfcommServiceProvider.
/// ZERO COM ports required! Just pair your phone with Windows Bluetooth once and click Start.
/// </summary>
public sealed class BluetoothReceiverServer : IDisposable
{
    private static readonly Guid SppUuid = new("00001101-0000-1000-8000-00805F9B34FB");
    private readonly IVirtualGamepadBackend _backend;
    private readonly InputWatchdog _watchdog;
    private RfcommServiceProvider? _provider;
    private StreamSocketListener? _listener;
    private StreamSocket? _activeSocket;
    private CancellationTokenSource? _cts;
    private uint _lastSeq;

    public bool IsRunning { get; private set; }
    public string ActivePortName { get; private set; } = "Direct RFCOMM SPP";

    public event Action<GamepadInputState>? InputReceived;
    public event Action<ConnectedDeviceInfo?>? ConnectionChanged;
    public event Action<string>? LogEvent;

    public BluetoothReceiverServer(IVirtualGamepadBackend backend, int timeoutMs = 1500)
    {
        _backend = backend;
        _watchdog = new InputWatchdog(backend, timeoutMs);
        _watchdog.SafetyResetTriggered += reason =>
        {
            InputReceived?.Invoke(GamepadInputState.Neutral);
            LogEvent?.Invoke($"[BT SAFETY] Neutral enforced: {reason}");
        };
    }

    public async Task StartDirectAsync()
    {
        Stop();
        _cts = new CancellationTokenSource();

        _provider = await RfcommServiceProvider.CreateAsync(RfcommServiceId.FromUuid(SppUuid));
        _listener = new StreamSocketListener();
        _listener.ConnectionReceived += OnConnectionReceived;

        await _listener.BindServiceNameAsync(
            _provider.ServiceId.AsString(),
            SocketProtectionLevel.BluetoothEncryptionAllowNullAuthentication);

        _provider.StartAdvertising(_listener, radioDiscoverable: true);
        IsRunning = true;
        ActivePortName = "Direct Bluetooth (No COM Port)";
        LogEvent?.Invoke("Direct Bluetooth RFCOMM SPP listener started (no COM port needed).");
    }

    private async void OnConnectionReceived(StreamSocketListener sender, StreamSocketListenerConnectionReceivedEventArgs args)
    {
        try
        {
            _activeSocket?.Dispose();
            _activeSocket = args.Socket;
            _lastSeq = 0;

            using var reader = new StreamReader(_activeSocket.InputStream.AsStreamForRead(), Encoding.UTF8);
            var ct = _cts?.Token ?? CancellationToken.None;

            while (!ct.IsCancellationRequested)
            {
                string? line = await reader.ReadLineAsync(ct);
                if (line is null) break;
                line = line.Trim();
                if (line.Length == 0) continue;
                ProcessLine(line);
            }
        }
        catch (Exception ex)
        {
            if (_cts is { IsCancellationRequested: false })
                LogEvent?.Invoke($"Bluetooth session ended: {ex.Message}");
        }
        finally
        {
            _watchdog.TriggerImmediateReset("Bluetooth client disconnected");
            ConnectionChanged?.Invoke(null);
            try { _activeSocket?.Dispose(); } catch { }
            _activeSocket = null;
        }
    }

    private void ProcessLine(string json)
    {
        WireEnvelope? env;
        try { env = JsonSerializer.Deserialize<WireEnvelope>(json); }
        catch { _watchdog.TriggerImmediateReset("Malformed Bluetooth JSON"); return; }

        if (env is null || env.Version != 1) return;

        if (env.Type == "pair_req")
        {
            string name = env.Payload.TryGetProperty("deviceName", out var dn) ? dn.GetString() ?? "Android (Bluetooth)" : "Android (Bluetooth)";
            _watchdog.Arm();
            ConnectionChanged?.Invoke(new ConnectedDeviceInfo
            {
                DeviceName = $"{name} [Direct Bluetooth]",
                RemoteIp = "Bluetooth RFCOMM",
                ConnectedAtUtc = DateTime.UtcNow
            });
            LogEvent?.Invoke($"Direct Bluetooth connected: {name}");
        }
        else if (env.Type == "heartbeat")
        {
            _watchdog.Feed();
        }
        else if (env.Type == "input_state")
        {
            if (env.Sequence <= _lastSeq && _lastSeq != 0) return;
            _lastSeq = env.Sequence;
            try
            {
                var p = env.Payload;
                var state = new GamepadInputState(
                    p.GetProperty("buttons").GetUInt16(),
                    p.GetProperty("lx").GetSingle(),
                    p.GetProperty("ly").GetSingle(),
                    p.GetProperty("rx").GetSingle(),
                    p.GetProperty("ry").GetSingle(),
                    p.GetProperty("lt").GetSingle(),
                    p.GetProperty("rt").GetSingle()
                );
                if (!state.IsValid()) { _watchdog.TriggerImmediateReset("Invalid Bluetooth axis"); return; }
                _watchdog.Feed();
                _backend.SubmitState(state);
                InputReceived?.Invoke(state);
            }
            catch
            {
                _watchdog.TriggerImmediateReset("Malformed Bluetooth input_state");
            }
        }
    }

    public void Stop()
    {
        if (!IsRunning && _provider is null && _listener is null) return;
        IsRunning = false;
        _cts?.Cancel();
        _watchdog.TriggerImmediateReset("Bluetooth stopped");
        try { _provider?.StopAdvertising(); } catch { }
        try { _activeSocket?.Dispose(); } catch { }
        try { _listener?.Dispose(); } catch { }
        _provider = null;
        _activeSocket = null;
        _listener = null;
        LogEvent?.Invoke("Direct Bluetooth listener stopped.");
    }

    public void Dispose()
    {
        Stop();
        _watchdog.Dispose();
    }
}
