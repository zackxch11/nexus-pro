using System.Net;
using System.Net.WebSockets;
using System.Text;
using System.Text.Json;
using NexusReceiver.Models;
using NexusReceiver.VirtualGamepad;

namespace NexusReceiver.Networking;

public sealed class NexusWebSocketServer : IAsyncDisposable
{
    private readonly IVirtualGamepadBackend _backend;
    private readonly PairingSecurityService _security;
    private readonly InputWatchdog _watchdog;
    private HttpListener? _listener;
    private CancellationTokenSource? _cts;
    private WebSocket? _activeSocket;
    private readonly SemaphoreSlim _sendLock = new(1, 1);
    private uint _lastSeq;
    private long _packetCountWindow;
    private long _windowStartTick;

    public bool IsRunning { get; private set; }
    public string BoundIp { get; private set; } = "127.0.0.1";
    public int Port { get; private set; } = 47890;
    public ConnectedDeviceInfo? ConnectedDevice { get; private set; }

    public event Action<GamepadInputState>? InputReceived;
    public event Action<ConnectedDeviceInfo?>? ConnectionChanged;
    public event Action<string>? LogEvent;

    public NexusWebSocketServer(IVirtualGamepadBackend backend, PairingSecurityService security, int timeoutMs = 500)
    {
        _backend = backend;
        _security = security;
        _watchdog = new InputWatchdog(backend, timeoutMs);
        _watchdog.SafetyResetTriggered += reason =>
        {
            InputReceived?.Invoke(GamepadInputState.Neutral);
            LogEvent?.Invoke($"[SAFETY] Neutral state enforced: {reason}");
        };
    }

    public void Start(string lanIp, int port = 47890)
    {
        if (IsRunning) return;
        if (!IPAddress.TryParse(lanIp, out var ip) || !LanNetworkUtils.IsPrivateLanIpv4(ip))
            throw new InvalidOperationException($"Refusing to bind non-LAN address: {lanIp}");

        BoundIp = lanIp;
        Port = port;
        _cts = new CancellationTokenSource();
        _listener = new HttpListener();
        _listener.Prefixes.Add($"http://{lanIp}:{port}/nexus/");
        _listener.Start();
        IsRunning = true;
        LogEvent?.Invoke($"Receiver listening on ws://{lanIp}:{port}/nexus/ (LAN only)");
        _ = AcceptLoopAsync(_cts.Token);
    }

    private async Task AcceptLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested && _listener is { IsListening: true })
        {
            try
            {
                var ctx = await _listener.GetContextAsync();
                if (!ctx.Request.IsWebSocketRequest)
                {
                    ctx.Response.StatusCode = 400;
                    ctx.Response.Close();
                    continue;
                }
                if (_activeSocket is { State: WebSocketState.Open })
                {
                    ctx.Response.StatusCode = 409; // Single-controller mode
                    ctx.Response.Close();
                    continue;
                }
                var wsCtx = await ctx.AcceptWebSocketAsync(subProtocol: null);
                _activeSocket = wsCtx.WebSocket;
                await HandleClientAsync(wsCtx.WebSocket, ctx.Request.RemoteEndPoint?.Address.ToString() ?? "unknown", ct);
            }
            catch (ObjectDisposedException) { break; }
            catch (HttpListenerException) { break; }
            catch (Exception ex) { LogEvent?.Invoke($"Accept error: {ex.Message}"); }
        }
    }

    private async Task HandleClientAsync(WebSocket ws, string remoteIp, CancellationToken ct)
    {
        var buffer = new byte[8192];
        _lastSeq = 0;
        _packetCountWindow = 0;
        _windowStartTick = Environment.TickCount64;

        try
        {
            while (ws.State == WebSocketState.Open && !ct.IsCancellationRequested)
            {
                var result = await ws.ReceiveAsync(buffer, ct);
                if (result.MessageType == WebSocketMessageType.Close) break;
                if (!result.EndOfMessage)
                {
                    _watchdog.TriggerImmediateReset("Fragmented WebSocket frame");
                    continue;
                }

                if (result.MessageType == WebSocketMessageType.Binary)
                {
                    ProcessBinaryInput(buffer.AsSpan(0, result.Count));
                    continue;
                }

                if (result.MessageType != WebSocketMessageType.Text)
                {
                    _watchdog.TriggerImmediateReset("Unsupported WebSocket frame");
                    continue;
                }

                string json = Encoding.UTF8.GetString(buffer, 0, result.Count);
                ProcessPacket(ws, json, remoteIp, ct);
            }
        }
        catch (Exception ex)
        {
            LogEvent?.Invoke($"Client session ended: {ex.Message}");
        }
        finally
        {
            _watchdog.TriggerImmediateReset("Client disconnected");
            _security.RevokeSession();
            ConnectedDevice = null;
            _activeSocket = null;
            ConnectionChanged?.Invoke(null);
            if (ws.State is WebSocketState.Open or WebSocketState.CloseReceived)
            {
                try { await ws.CloseAsync(WebSocketCloseStatus.NormalClosure, "Session closed", CancellationToken.None); } catch { }
            }
            ws.Dispose();
        }
    }

    private void ProcessBinaryInput(ReadOnlySpan<byte> data)
    {
        if (ConnectedDevice is null || data.Length < 16 || data[0] != 0x4E || data[1] != 0x58)
            return;

        ushort buttons = BitConverter.ToUInt16(data.Slice(2, 2));
        float lt = data[4] / 255f;
        float rt = data[5] / 255f;
        short lx = BitConverter.ToInt16(data.Slice(6, 2));
        short ly = BitConverter.ToInt16(data.Slice(8, 2));
        short rx = BitConverter.ToInt16(data.Slice(10, 2));
        short ry = BitConverter.ToInt16(data.Slice(12, 2));

        var state = new GamepadInputState(
            buttons,
            lx >= 0 ? lx / 32767f : lx / 32768f,
            ly >= 0 ? ly / 32767f : ly / 32768f,
            rx >= 0 ? rx / 32767f : rx / 32768f,
            ry >= 0 ? ry / 32767f : ry / 32768f,
            lt,
            rt
        );

        _watchdog.Feed();
        _backend.SubmitState(state);
        InputReceived?.Invoke(state);
        UpdateRateStats();
    }

    private void ProcessPacket(WebSocket ws, string json, string remoteIp, CancellationToken ct)
    {
        WireEnvelope? env;
        try
        {
            env = JsonSerializer.Deserialize<WireEnvelope>(json);
        }
        catch
        {
            _watchdog.TriggerImmediateReset("Malformed JSON packet");
            return;
        }

        if (env is null || env.Version != 1)
        {
            _watchdog.TriggerImmediateReset("Invalid protocol version");
            return;
        }

        switch (env.Type)
        {
            case "pair_req":
                HandlePairRequest(ws, env, remoteIp, ct);
                break;

            case "input_state":
                if (!_security.ValidateSessionToken(env.SessionToken))
                {
                    _watchdog.TriggerImmediateReset("Unauthorized input_state token");
                    return;
                }
                if (env.Sequence <= _lastSeq && _lastSeq != 0)
                {
                    return; // Drop stale out-of-order packet
                }
                _lastSeq = env.Sequence;
                if (!TryParseInput(env.Payload, out var state) || !state.IsValid())
                {
                    _watchdog.TriggerImmediateReset("Malformed or out-of-range input_state");
                    return;
                }
                _watchdog.Feed();
                _backend.SubmitState(state);
                InputReceived?.Invoke(state);
                UpdateRateStats();
                break;

            case "heartbeat":
                if (_security.ValidateSessionToken(env.SessionToken))
                {
                    _watchdog.Feed();
                    SendJson(ws, new { v = 1, type = "heartbeat_ack", seq = env.Sequence, ts = env.TimestampMs, payload = new { serverTs = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds() } }, ct);
                }
                break;

            case "device_telemetry":
                if (_security.ValidateSessionToken(env.SessionToken) && ConnectedDevice is not null)
                {
                    if (env.Payload.TryGetProperty("batteryPercent", out var bp)) ConnectedDevice.BatteryPercent = bp.GetInt32();
                    if (env.Payload.TryGetProperty("isCharging", out var ch)) ConnectedDevice.IsCharging = ch.GetBoolean();
                    if (env.Payload.TryGetProperty("latencyMs", out var lat)) ConnectedDevice.LatencyMs = lat.GetDouble();
                    ConnectionChanged?.Invoke(ConnectedDevice);
                }
                break;

            case "disconnect":
                _watchdog.TriggerImmediateReset("Mobile requested clean disconnect");
                break;
        }
    }

    private void HandlePairRequest(WebSocket ws, WireEnvelope env, string remoteIp, CancellationToken ct)
    {
        string pin = env.Payload.TryGetProperty("pin", out var p) ? p.GetString() ?? "" : "";
        if (!_security.VerifyPin(pin))
        {
            SendJson(ws, new { v = 1, type = "error", seq = env.Sequence, ts = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(), payload = new { code = "INVALID_PIN", message = "Pairing PIN mismatch" } }, ct);
            LogEvent?.Invoke($"Rejected pairing attempt from {remoteIp}: invalid PIN");
            return;
        }

        string token = _security.IssueSessionToken();
        ConnectedDevice = new ConnectedDeviceInfo
        {
            DeviceName = env.Payload.TryGetProperty("deviceName", out var dn) ? dn.GetString() ?? "Android Phone" : "Android Phone",
            AndroidVersion = env.Payload.TryGetProperty("androidVersion", out var av) ? av.GetString() ?? "" : "",
            BatteryPercent = env.Payload.TryGetProperty("batteryPercent", out var bp) ? bp.GetInt32() : 100,
            IsCharging = env.Payload.TryGetProperty("isCharging", out var ic) && ic.GetBoolean(),
            RemoteIp = remoteIp,
            ConnectedAtUtc = DateTime.UtcNow
        };
        _watchdog.Arm();
        ConnectionChanged?.Invoke(ConnectedDevice);
        SendJson(ws, new
        {
            v = 1,
            type = "pair_ack",
            seq = env.Sequence,
            ts = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds(),
            sessionToken = token,
            payload = new { accepted = true, maxRateHz = 120, driverActive = _backend.IsHardwareXboxDriver }
        }, ct);
        LogEvent?.Invoke($"Paired with {ConnectedDevice.DeviceName} ({remoteIp})");
    }

    private static bool TryParseInput(JsonElement p, out GamepadInputState state)
    {
        state = GamepadInputState.Neutral;
        try
        {
            state = new GamepadInputState(
                p.GetProperty("buttons").GetUInt16(),
                p.GetProperty("lx").GetSingle(),
                p.GetProperty("ly").GetSingle(),
                p.GetProperty("rx").GetSingle(),
                p.GetProperty("ry").GetSingle(),
                p.GetProperty("lt").GetSingle(),
                p.GetProperty("rt").GetSingle()
            );
            return true;
        }
        catch { return false; }
    }

    private void UpdateRateStats()
    {
        _packetCountWindow++;
        long now = Environment.TickCount64;
        long elapsed = now - _windowStartTick;
        if (elapsed >= 1000 && ConnectedDevice is not null)
        {
            ConnectedDevice.InputRateHz = Math.Round(_packetCountWindow * 1000.0 / elapsed, 1);
            _packetCountWindow = 0;
            _windowStartTick = now;
        }
    }

    private void SendJson(WebSocket ws, object obj, CancellationToken ct)
    {
        if (ws.State != WebSocketState.Open) return;
        byte[] bytes = Encoding.UTF8.GetBytes(JsonSerializer.Serialize(obj));
        _ = Task.Run(async () =>
        {
            await _sendLock.WaitAsync(ct);
            try
            {
                if (ws.State == WebSocketState.Open)
                    await ws.SendAsync(bytes, WebSocketMessageType.Text, true, ct);
            }
            catch { }
            finally { _sendLock.Release(); }
        }, ct);
    }

    public async Task DisconnectClientAsync()
    {
        _watchdog.TriggerImmediateReset("Manual disconnect from Windows dashboard");
        if (_activeSocket is { State: WebSocketState.Open })
        {
            try { await _activeSocket.CloseAsync(WebSocketCloseStatus.NormalClosure, "Disconnected by user", CancellationToken.None); } catch { }
        }
    }

    public void Stop()
    {
        if (!IsRunning) return;
        IsRunning = false;
        _watchdog.TriggerImmediateReset("Receiver stopped");
        _cts?.Cancel();
        try { _listener?.Stop(); _listener?.Close(); } catch { }
        LogEvent?.Invoke("Receiver stopped cleanly.");
    }

    public async ValueTask DisposeAsync()
    {
        await DisconnectClientAsync();
        Stop();
        _watchdog.Dispose();
    }
}
