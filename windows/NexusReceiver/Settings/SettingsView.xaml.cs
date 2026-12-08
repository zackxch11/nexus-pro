using System.Windows;
using System.Windows.Controls;
using NexusReceiver.Profiles;

namespace NexusReceiver.Settings;

public partial class SettingsView : System.Windows.Controls.UserControl
{
    private ProfileDatabase? _db;
    private Action<bool>? _onTrayToggle;

    public SettingsView() => InitializeComponent();

    public void Bind(ProfileDatabase db, Action<bool> onTrayToggle)
    {
        _db = db;
        _onTrayToggle = onTrayToggle;
        RefreshHistory();
    }

    public void RefreshHistory()
    {
        if (_db is null) return;
        LstHistory.Items.Clear();
        foreach (var row in _db.GetRecentConnections())
        {
            LstHistory.Items.Add($"{row.ConnectedAtUtc} — {row.DeviceName} ({row.IpAddress})");
        }
    }

    public void AppendLog(string line)
    {
        TxtLogs.AppendText($"[{DateTime.Now:HH:mm:ss}] {line}{Environment.NewLine}");
        TxtLogs.ScrollToEnd();
    }

    private void TrayChanged(object sender, RoutedEventArgs e)
    {
        _onTrayToggle?.Invoke(ChkMinimizeTray.IsChecked == true);
    }
}
