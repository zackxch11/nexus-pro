using System.Security.Cryptography;
using System.Text;

namespace NexusReceiver.Networking;

public sealed class PairingSecurityService
{
    public string CurrentPin { get; private set; } = "";
    public string? ActiveSessionToken { get; private set; }

    public PairingSecurityService() => RegeneratePin();

    public string RegeneratePin()
    {
        int pinValue = RandomNumberGenerator.GetInt32(0, 1_000_000);
        CurrentPin = pinValue.ToString("D6");
        ActiveSessionToken = null;
        return CurrentPin;
    }

    public string BuildQrPayload(string lanIp, int port) =>
        $"nexus://pair?ip={lanIp}&port={port}&pin={CurrentPin}&v=1";

    public bool VerifyPin(string candidatePin)
    {
        if (string.IsNullOrEmpty(candidatePin) || candidatePin.Length != 6) return false;
        return CryptographicOperations.FixedTimeEquals(
            Encoding.UTF8.GetBytes(CurrentPin),
            Encoding.UTF8.GetBytes(candidatePin));
    }

    public string IssueSessionToken()
    {
        byte[] bytes = RandomNumberGenerator.GetBytes(32);
        ActiveSessionToken = Convert.ToHexString(bytes).ToLowerInvariant();
        return ActiveSessionToken;
    }

    public bool ValidateSessionToken(string? candidate)
    {
        if (string.IsNullOrEmpty(ActiveSessionToken) || string.IsNullOrEmpty(candidate)) return false;
        if (ActiveSessionToken.Length != candidate.Length) return false;
        return CryptographicOperations.FixedTimeEquals(
            Encoding.UTF8.GetBytes(ActiveSessionToken),
            Encoding.UTF8.GetBytes(candidate));
    }

    public void RevokeSession() => ActiveSessionToken = null;
}
