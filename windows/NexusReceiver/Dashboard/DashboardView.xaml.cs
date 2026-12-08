using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media.Imaging;
using NexusReceiver.Models;
using NexusReceiver.Networking;
using NexusReceiver.VirtualGamepad;
using QRCoder;

namespace NexusReceiver.Dashboard;

public partial class DashboardView : System.Windows.Controls.UserControl
{
    private NexusWebSocketServer? _server;
    private BluetoothReceiverServer? _btServer;
    private PairingSecurityService? _security;
    private IVirtualGamepadBackend? _backend;
    private string _lanIp = "127.0.0.1";

    public DashboardView() => InitializeComponent();

    public void Bind(
        NexusWebSocketServer server,
        BluetoothReceiverServer btServer,
        PairingSecurityService security,
        IVirtualGamepadBackend backend,
        DriverHealthReport report)
    {
        _server = server;
        _btServer = btServer;
        _security = security;
        _backend = backend;
        _lanIp = LanNetworkUtils.DetectPrimaryLanIp();

        TxtLanIp.Text = $"LAN IP: {_lanIp}:47890";
        TxtDriverBanner.Text = report.Summary;
        TxtVirtualController.Text = $"Backend: {backend.DisplayName}\n{backend.StatusMessage}";
        TxtBtStatus.Text = "Bluetooth: Ready (Click Start Direct Bluetooth — no COM port needed)";
        RefreshPairingUi();
    }

    private void RefreshPairingUi()
    {
        if (_security is null) return;
        TxtPin.Text = $"PIN: {_security.CurrentPin}";
        string payload = _security.BuildQrPayload(_lanIp, 47890);
        using var gen = new QRCodeGenerator();
        using var data = gen.CreateQrCode(payload, QRCodeGenerator.ECCLevel.M);
        using var qr = new PngByteQRCode(data);
        byte[] bytes = qr.GetGraphic(8);
        var bmp = new BitmapImage();
        bmp.BeginInit();
        bmp.StreamSource = new MemoryStream(bytes);
        bmp.CacheOption = BitmapCacheOption.OnLoad;
        bmp.EndInit();
        ImgQr.Source = bmp;
    }

    public void UpdateConnection(ConnectedDeviceInfo? device, IVirtualGamepadBackend backend)
    {
        if (device is null)
        {
            TxtConnStatus.Text = "Status: Waiting for NEXUS Mobile...";
            TxtPhoneInfo.Text = "Phone: None";
            TxtLatency.Text = "Latency: -- ms | Rate: 0 Hz";
            TxtBattery.Text = "Phone Battery: --%";
            BtnDisconnect.IsEnabled = false;
        }
        else
        {
            TxtConnStatus.Text = "Status: Connected (Active)";
            TxtPhoneInfo.Text = $"Phone: {device.DeviceName} ({device.RemoteIp})";
            TxtLatency.Text = $"Latency: {device.LatencyMs:F1} ms | Rate: {device.InputRateHz:F1} Hz";
            TxtBattery.Text = $"Phone Battery: {device.BatteryPercent}% {(device.IsCharging ? "(Charging)" : "")}";
            BtnDisconnect.IsEnabled = true;
        }
    }

    private void ToggleServer_Click(object sender, RoutedEventArgs e)
    {
        if (_server is null) return;
        if (_server.IsRunning)
        {
            _server.Stop();
            BtnToggleServer.Content = "Start Wi-Fi";
        }
        else
        {
            _server.Start(_lanIp, 47890);
            BtnToggleServer.Content = "Stop Wi-Fi";
        }
    }

    private async void ToggleBt_Click(object sender, RoutedEventArgs e)
    {
        if (_btServer is null) return;
        if (_btServer.IsRunning)
        {
            _btServer.Stop();
            BtnToggleBt.Content = "Start Direct Bluetooth (No COM Port)";
            TxtBtStatus.Text = "Bluetooth: Stopped";
        }
        else
        {
            try
            {
                BtnToggleBt.IsEnabled = false;
                await _btServer.StartDirectAsync();
                BtnToggleBt.Content = "Stop Direct Bluetooth";
                TxtBtStatus.Text = "Bluetooth: Direct RFCOMM Listening — tap your PC in NEXUS Mobile!";
            }
            catch (Exception ex)
            {
                TxtBtStatus.Text = $"Bluetooth error: {ex.Message} (Make sure PC Bluetooth is ON)";
            }
            finally
            {
                BtnToggleBt.IsEnabled = true;
            }
        }
    }

    private async void Disconnect_Click(object sender, RoutedEventArgs e)
    {
        if (_server is not null) await _server.DisconnectClientAsync();
        _btServer?.Stop();
    }

    private void RegenPin_Click(object sender, RoutedEventArgs e)
    {
        _security?.RegeneratePin();
        RefreshPairingUi();
    }
}
