using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using NexusReceiver.Models;

namespace NexusReceiver.ControllerTester;

public partial class ControllerTesterView : System.Windows.Controls.UserControl
{
    private double _peakHz;

    private static readonly SolidColorBrush IdleBg = new(System.Windows.Media.Color.FromRgb(0x16, 0x20, 0x33));
    private static readonly SolidColorBrush CyanOn = new(System.Windows.Media.Color.FromRgb(0x00, 0xE5, 0xFF));
    private static readonly SolidColorBrush GreenOn = new(System.Windows.Media.Color.FromRgb(0x22, 0xC5, 0x5E));
    private static readonly SolidColorBrush RedOn = new(System.Windows.Media.Color.FromRgb(0xEF, 0x44, 0x44));
    private static readonly SolidColorBrush BlueOn = new(System.Windows.Media.Color.FromRgb(0x3B, 0x82, 0xF6));
    private static readonly SolidColorBrush YellowOn = new(System.Windows.Media.Color.FromRgb(0xFA, 0xCC, 0x15));
    private static readonly SolidColorBrush RingIdle = new(System.Windows.Media.Color.FromRgb(0x2D, 0x42, 0x63));

    public ControllerTesterView() => InitializeComponent();

    public void UpdateState(GamepadInputState s, ConnectedDeviceInfo? dev)
    {
        double hz = dev?.InputRateHz ?? 0;
        if (hz > _peakHz) _peakHz = hz;

        TxtTelemetry.Text = $"Rate: {hz:F1} Hz (Peak: {_peakHz:F1} Hz) | Latency: {(dev?.LatencyMs ?? 0):F1} ms | Mask: 0x{s.Buttons:X4}";

        // Stick knob movement (socket 120px, knob 46px -> center offset 37, travel +-34px)
        Canvas.SetLeft(DotLeftStick, 37 + s.LeftX * 34);
        Canvas.SetTop(DotLeftStick, 37 - s.LeftY * 34);
        TxtLeftStick.Text = $"LX: {s.LeftX:F2}  LY: {s.LeftY:F2}";

        Canvas.SetLeft(DotRightStick, 37 + s.RightX * 34);
        Canvas.SetTop(DotRightStick, 37 - s.RightY * 34);
        TxtRightStick.Text = $"RX: {s.RightX:F2}  RY: {s.RightY:F2}";

        // Triggers
        BarLt.Value = s.LeftTrigger * 100.0;
        TxtLt.Text = $"LT {s.LeftTrigger * 100.0:F0}%";
        BarRt.Value = s.RightTrigger * 100.0;
        TxtRt.Text = $"RT {s.RightTrigger * 100.0:F0}%";

        // Button highlights
        var f = (XboxButtons)s.Buttons;
        PadA.Background = f.HasFlag(XboxButtons.A) ? GreenOn : IdleBg;
        PadB.Background = f.HasFlag(XboxButtons.B) ? RedOn : IdleBg;
        PadX.Background = f.HasFlag(XboxButtons.X) ? BlueOn : IdleBg;
        PadY.Background = f.HasFlag(XboxButtons.Y) ? YellowOn : IdleBg;

        PadLB.Background = f.HasFlag(XboxButtons.LeftBumper) ? CyanOn : IdleBg;
        PadRB.Background = f.HasFlag(XboxButtons.RightBumper) ? CyanOn : IdleBg;
        PadBack.Background = f.HasFlag(XboxButtons.Back) ? CyanOn : IdleBg;
        PadStart.Background = f.HasFlag(XboxButtons.Start) ? CyanOn : IdleBg;
        PadGuide.Background = f.HasFlag(XboxButtons.Guide) ? CyanOn : IdleBg;

        PadUp.Background = f.HasFlag(XboxButtons.DpadUp) ? CyanOn : IdleBg;
        PadDown.Background = f.HasFlag(XboxButtons.DpadDown) ? CyanOn : IdleBg;
        PadLeft.Background = f.HasFlag(XboxButtons.DpadLeft) ? CyanOn : IdleBg;
        PadRight.Background = f.HasFlag(XboxButtons.DpadRight) ? CyanOn : IdleBg;

        RingL3.Stroke = f.HasFlag(XboxButtons.LeftThumb) ? CyanOn : RingIdle;
        RingR3.Stroke = f.HasFlag(XboxButtons.RightThumb) ? CyanOn : RingIdle;

        TxtActiveButtons.Text = f == XboxButtons.None ? "Pressed: None (Neutral)" : $"Pressed: {f}";
    }

    private void ResetPeak_Click(object sender, RoutedEventArgs e)
    {
        _peakHz = 0;
        TxtTelemetry.Text = "Peak stats reset — move a stick to measure live Hz.";
    }
}
