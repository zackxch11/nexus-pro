using System.Diagnostics;
using System.Net.Sockets;
using System.Text;
using System.Text.Json;
using NexusReceiver.Models;

namespace NexusReceiver.VirtualGamepad;

public sealed class ViiperXboxBackend : IVirtualGamepadBackend
{
    private readonly string _host;
    private readonly int _apiPort;
    private Process? _managedServer;
    private TcpClient? _streamClient;
    private NetworkStream? _stream;
    private CancellationTokenSource? _drainCts;
    private int _busId;
    private string _devId = "";
    private readonly object _sync = new();
    private readonly byte[] _reportBuf = new byte[20];

    public BackendKind Kind => BackendKind.ViiperFreeXbox360;
    public string DisplayName => "VIIPER Free Virtual Xbox 360 (USB/IP)";
    public bool IsHardwareXboxDriver => true;
    public bool IsConnected { get; private set; }
    public string StatusMessage { get; private set; } = "Not connected";

    public ViiperXboxBackend(string host = "127.0.0.1", int apiPort = 3242)
    {
        _host = host;
        _apiPort = apiPort;
    }

    public bool Connect()
    {
        try
        {
            TryAutoStartLocalViiper();

            string busResp = SendCommand("bus/create");
            using var busDoc = JsonDocument.Parse(busResp);
            _busId = busDoc.RootElement.TryGetProperty("busId", out var bProp) ? bProp.GetInt32() : 1;

            string addResp = SendCommand($"bus/{_busId}/add {{\"type\":\"xbox360\"}}");
            using var devDoc = JsonDocument.Parse(addResp);
            _devId = devDoc.RootElement.TryGetProperty("devId", out var dProp)
                ? dProp.GetString() ?? "1"
                : (devDoc.RootElement.TryGetProperty("id", out var iProp) ? iProp.ToString() : "1");

            _streamClient = new TcpClient { NoDelay = true };
            _streamClient.Connect(_host, _apiPort);
            _stream = _streamClient.GetStream();
            byte[] handshake = Encoding.UTF8.GetBytes($"bus/{_busId}/{_devId}\0");
            _stream.Write(handshake, 0, handshake.Length);
            _stream.Flush();

            // Drain incoming rumble/LED output reports from VIIPER so TCP receive buffer never stalls
            _drainCts = new CancellationTokenSource();
            _ = Task.Run(() => DrainFeedbackLoop(_stream, _drainCts.Token));

            IsConnected = true;
            StatusMessage = $"Virtual Xbox 360 Active (Bus {_busId}, Dev {_devId})";
            ResetNeutral();
            return true;
        }
        catch (Exception ex)
        {
            StatusMessage = $"VIIPER not running ({ex.Message}).";
            Disconnect();
            return false;
        }
    }

    private static void DrainFeedbackLoop(NetworkStream stream, CancellationToken ct)
    {
        byte[] discard = new byte[256];
        try
        {
            while (!ct.IsCancellationRequested)
            {
                int n = stream.Read(discard, 0, discard.Length);
                if (n <= 0) break;
            }
        }
        catch { /* Stream closed */ }
    }

    private void TryAutoStartLocalViiper()
    {
        if (CanReachApi()) return;

        string? exePath = new[]
        {
            Path.Combine(AppContext.BaseDirectory, "viiper.exe"),
            Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "VIIPER", "viiper.exe")
        }.FirstOrDefault(File.Exists);

        if (exePath is null) return;

        _managedServer = Process.Start(new ProcessStartInfo
        {
            FileName = exePath,
            Arguments = "server --no-tray --api.auto-attach-local-client=true",
            CreateNoWindow = true,
            UseShellExecute = false
        });
        Thread.Sleep(600);
    }

    private bool CanReachApi()
    {
        try
        {
            using var probe = new TcpClient();
            var task = probe.ConnectAsync(_host, _apiPort);
            return task.Wait(250) && probe.Connected;
        }
        catch { return false; }
    }

    private string SendCommand(string command)
    {
        using var client = new TcpClient { ReceiveTimeout = 1500, SendTimeout = 1500, NoDelay = true };
        client.Connect(_host, _apiPort);
        using var ns = client.GetStream();
        byte[] req = Encoding.UTF8.GetBytes(command + "\0");
        ns.Write(req, 0, req.Length);
        ns.Flush();

        using var ms = new MemoryStream();
        byte[] buf = new byte[1024];
        int read;
        while ((read = ns.Read(buf, 0, buf.Length)) > 0)
        {
            int nul = Array.IndexOf(buf, (byte)0, 0, read);
            if (nul >= 0) { ms.Write(buf, 0, nul); break; }
            ms.Write(buf, 0, read);
        }
        return Encoding.UTF8.GetString(ms.ToArray());
    }

    public bool SubmitState(GamepadInputState state)
    {
        if (!IsConnected || _stream is null) return false;
        if (!state.IsValid()) { ResetNeutral(); return false; }

        uint btns = (uint)(state.Buttons & 0xF7FF);
        byte lt = (byte)Math.Round(Math.Clamp(state.LeftTrigger, 0f, 1f) * 255f);
        byte rt = (byte)Math.Round(Math.Clamp(state.RightTrigger, 0f, 1f) * 255f);
        short lx = FloatToShort(state.LeftX);
        short ly = FloatToShort(state.LeftY);
        short rx = FloatToShort(state.RightX);
        short ry = FloatToShort(state.RightY);

        lock (_sync)
        {
            // VIIPER Xbox360Input wire layout (20 bytes, little-endian):
            // uint32 buttons (4), uint8 lt (1), uint8 rt (1), int16 lx (2), int16 ly (2), int16 rx (2), int16 ry (2), uint8 reserved[6] (6 zeros)
            BitConverter.TryWriteBytes(_reportBuf.AsSpan(0, 4), btns);
            _reportBuf[4] = lt;
            _reportBuf[5] = rt;
            BitConverter.TryWriteBytes(_reportBuf.AsSpan(6, 2), lx);
            BitConverter.TryWriteBytes(_reportBuf.AsSpan(8, 2), ly);
            BitConverter.TryWriteBytes(_reportBuf.AsSpan(10, 2), rx);
            BitConverter.TryWriteBytes(_reportBuf.AsSpan(12, 2), ry);
            _reportBuf.AsSpan(14, 6).Clear();

            try { _stream.Write(_reportBuf, 0, 20); _stream.Flush(); return true; }
            catch { IsConnected = false; return false; }
        }
    }

    private static short FloatToShort(float v)
    {
        float c = Math.Clamp(v, -1f, 1f);
        return c >= 0f ? (short)Math.Round(c * 32767f) : (short)Math.Round(c * 32768f);
    }

    public void ResetNeutral() { if (IsConnected) SubmitState(GamepadInputState.Neutral); }

    public void Disconnect()
    {
        if (IsConnected)
        {
            try { SubmitState(GamepadInputState.Neutral); } catch { }
            try { SendCommand($"bus/{_busId}/remove {_devId}"); } catch { }
        }
        IsConnected = false;
        try { _drainCts?.Cancel(); _drainCts?.Dispose(); } catch { }
        _drainCts = null;
        try { _stream?.Dispose(); } catch { }
        try { _streamClient?.Dispose(); } catch { }
        _stream = null;
        _streamClient = null;
        try { if (_managedServer is { HasExited: false }) _managedServer.Kill(true); } catch { }
    }

    public void Dispose() => Disconnect();
}
