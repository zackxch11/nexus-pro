using System.Text.Json.Serialization;

namespace NexusReceiver.Models;

[Flags]
public enum XboxButtons : ushort
{
    None       = 0x0000,
    DpadUp     = 0x0001,
    DpadDown   = 0x0002,
    DpadLeft   = 0x0004,
    DpadRight  = 0x0008,
    Start      = 0x0010,
    Back       = 0x0020,
    LeftThumb  = 0x0040,
    RightThumb = 0x0080,
    LeftBumper = 0x0100,
    RightBumper= 0x0200,
    Guide      = 0x0400,
    A          = 0x1000,
    B          = 0x2000,
    X          = 0x4000,
    Y          = 0x8000
}

public sealed record GamepadInputState(
    ushort Buttons,
    float LeftX,
    float LeftY,
    float RightX,
    float RightY,
    float LeftTrigger,
    float RightTrigger
)
{
    public static GamepadInputState Neutral { get; } = new(0, 0f, 0f, 0f, 0f, 0f, 0f);

    public bool IsValid()
    {
        return float.IsFinite(LeftX) && LeftX is >= -1f and <= 1f
            && float.IsFinite(LeftY) && LeftY is >= -1f and <= 1f
            && float.IsFinite(RightX) && RightX is >= -1f and <= 1f
            && float.IsFinite(RightY) && RightY is >= -1f and <= 1f
            && float.IsFinite(LeftTrigger) && LeftTrigger is >= 0f and <= 1f
            && float.IsFinite(RightTrigger) && RightTrigger is >= 0f and <= 1f;
    }
}

public sealed class WireEnvelope
{
    [JsonPropertyName("v")] public int Version { get; set; } = 1;
    [JsonPropertyName("type")] public string Type { get; set; } = "";
    [JsonPropertyName("seq")] public uint Sequence { get; set; }
    [JsonPropertyName("ts")] public long TimestampMs { get; set; }
    [JsonPropertyName("sessionToken")] public string? SessionToken { get; set; }
    [JsonPropertyName("payload")] public System.Text.Json.JsonElement Payload { get; set; }
}

public sealed class ConnectedDeviceInfo
{
    public string DeviceName { get; set; } = "Unknown Android";
    public string RemoteIp { get; set; } = "";
    public string AndroidVersion { get; set; } = "";
    public int BatteryPercent { get; set; } = 100;
    public bool IsCharging { get; set; }
    public DateTime ConnectedAtUtc { get; set; } = DateTime.UtcNow;
    public double LatencyMs { get; set; }
    public double InputRateHz { get; set; }
}
