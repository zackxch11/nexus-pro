using System.ComponentModel;
using System.Diagnostics;
using System.Windows;
using System.Windows.Forms;
using System.Windows.Media;
using NexusReceiver.Models;
using NexusReceiver.Networking;
using NexusReceiver.Profiles;
using NexusReceiver.VirtualGamepad;

namespace NexusReceiver;

public partial class MainWindow : Window
{
    private readonly IVirtualGamepadBackend _backend;
    private readonly PairingSecurityService _security = new();
    private readonly NexusWebSocketServer _server;
    private readonly BluetoothReceiverServer _btServer;
    private readonly ProfileDatabase _db = new();
    private readonly NotifyIcon _trayIcon;
    private bool _minimizeToTray = true;
    private bool _exiting;
    private long _lastUiTick;
    private ConnectedDeviceInfo? _activeDevice;

    public MainWindow()
    {
        InitializeComponent();

        var driverReport = DriverStatusService.Inspect();

        var viiper = new ViiperXboxBackend();
        if (viiper.Connect())
        {
            _backend = viiper;
        }
        else
        {
            viiper.Dispose();
            var vhid = new LibVirtualHidBackend();
            if (vhid.Connect())
            {
                _backend = vhid;
            }
            else
            {
                vhid.Dispose();
                var diag = new LoopbackDiagnosticBackend();
                diag.Connect();
                _backend = diag;
            }
        }

        TxtSidebarDriver.Text = $"{_backend.DisplayName}\n{_backend.StatusMessage}";

        void OnInput(GamepadInputState state)
        {
            long now = Environment.TickCount64;
            if (now - Interlocked.Read(ref _lastUiTick) < 16) return;
            Interlocked.Exchange(ref _lastUiTick, now);
            Dispatcher.BeginInvoke(() =>
            {
                if (ViewTester.Visibility == Visibility.Visible)
                    ViewTester.UpdateState(state, _activeDevice ?? _server.ConnectedDevice);
            });
        }

        void OnConn(ConnectedDeviceInfo? device) => Dispatcher.BeginInvoke(() =>
        {
            _activeDevice = device;
            ViewDashboard.UpdateConnection(device, _backend);
            if (device is not null)
            {
                EllSidebarStatus.Fill = new SolidColorBrush(System.Windows.Media.Color.FromRgb(0x22, 0xC5, 0x5E));
                TxtSidebarConn.Text = $"Live: {device.DeviceName}";
                _db.RecordConnection(device.DeviceName, device.RemoteIp, device.ConnectedAtUtc, 0);
            }
            else
            {
                EllSidebarStatus.Fill = new SolidColorBrush(System.Windows.Media.Color.FromRgb(0xEF, 0x44, 0x44));
                TxtSidebarConn.Text = "Waiting for Phone";
            }
        });

        _server = new NexusWebSocketServer(_backend, _security, timeoutMs: 1500);
        _server.InputReceived += OnInput;
        _server.ConnectionChanged += OnConn;
        _server.LogEvent += msg => Dispatcher.BeginInvoke(() => ViewSettings.AppendLog(msg));

        _btServer = new BluetoothReceiverServer(_backend, timeoutMs: 1500);
        _btServer.InputReceived += OnInput;
        _btServer.ConnectionChanged += OnConn;
        _btServer.LogEvent += msg => Dispatcher.BeginInvoke(() => ViewSettings.AppendLog(msg));

        ViewDashboard.Bind(_server, _btServer, _security, _backend, driverReport);
        ViewSettings.Bind(_db, minimize => _minimizeToTray = minimize);

        string icoPath = Path.Combine(AppContext.BaseDirectory, "Assets", "nexus.ico");
        _trayIcon = new NotifyIcon
        {
            Text = "NEXUS Receiver v3.5 PRO",
            Icon = File.Exists(icoPath) ? new System.Drawing.Icon(icoPath) : System.Drawing.SystemIcons.Application,
            Visible = true
        };
        _trayIcon.DoubleClick += (_, _) => { Show(); WindowState = WindowState.Normal; Activate(); };
        var menu = new ContextMenuStrip();
        menu.Items.Add("Open NEXUS Receiver", null, (_, _) => { Show(); WindowState = WindowState.Normal; Activate(); });
        menu.Items.Add("Exit (Reset Virtual Controller)", null, (_, _) => { _exiting = true; ForceSafeShutdown(); System.Windows.Application.Current.Shutdown(); });
        _trayIcon.ContextMenuStrip = menu;
    }

    protected override void OnClosing(CancelEventArgs e)
    {
        if (_minimizeToTray && !_exiting)
        {
            e.Cancel = true;
            Hide();
            return;
        }
        ForceSafeShutdown();
        base.OnClosing(e);
    }

    public void ForceSafeShutdown()
    {
        _server.Stop();
        _btServer.Stop();
        _btServer.Dispose();
        _backend.ResetNeutral();
        _backend.Dispose();
        _trayIcon.Visible = false;
        _trayIcon.Dispose();
    }

    private void HighlightNav(System.Windows.Controls.Button active)
    {
        var cardBrush = (System.Windows.Media.Brush)FindResource("NexusCard");
        var cyanBrush = (System.Windows.Media.Brush)FindResource("NexusCyan");
        var textBrush = (System.Windows.Media.Brush)FindResource("NexusText");
        var mutedBrush = (System.Windows.Media.Brush)FindResource("NexusMuted");
        var transparent = System.Windows.Media.Brushes.Transparent;

        foreach (var btn in new[] { BtnNavDashboard, BtnNavTester, BtnNavSettings })
        {
            bool isSel = btn == active;
            btn.Background = isSel ? cardBrush : transparent;
            btn.BorderBrush = isSel ? cyanBrush : transparent;
            btn.Foreground = isSel ? textBrush : mutedBrush;
        }
    }

    private void NavDashboard_Click(object sender, RoutedEventArgs e)
    {
        ViewDashboard.Visibility = Visibility.Visible;
        ViewTester.Visibility = Visibility.Collapsed;
        ViewSettings.Visibility = Visibility.Collapsed;
        HighlightNav(BtnNavDashboard);
    }

    private void NavTester_Click(object sender, RoutedEventArgs e)
    {
        ViewDashboard.Visibility = Visibility.Collapsed;
        ViewTester.Visibility = Visibility.Visible;
        ViewSettings.Visibility = Visibility.Collapsed;
        HighlightNav(BtnNavTester);
    }

    private void NavSettings_Click(object sender, RoutedEventArgs e)
    {
        ViewDashboard.Visibility = Visibility.Collapsed;
        ViewTester.Visibility = Visibility.Collapsed;
        ViewSettings.Visibility = Visibility.Visible;
        ViewSettings.RefreshHistory();
        HighlightNav(BtnNavSettings);
    }

    private void OpenJoyCpl_Click(object sender, RoutedEventArgs e)
    {
        try { Process.Start(new ProcessStartInfo("joy.cpl") { UseShellExecute = true }); }
        catch { }
    }
}
