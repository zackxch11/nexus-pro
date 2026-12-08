using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;

namespace NexusReceiver.Networking;

public static class LanNetworkUtils
{
    public static bool IsPrivateLanIpv4(IPAddress ip)
    {
        if (ip.AddressFamily != AddressFamily.InterNetwork) return false;
        byte[] b = ip.GetAddressBytes();
        return b[0] == 10
            || (b[0] == 172 && b[1] >= 16 && b[1] <= 31)
            || (b[0] == 192 && b[1] == 168)
            || IPAddress.IsLoopback(ip);
    }

    /// <summary>
    /// Prioritizes real Wi-Fi / Ethernet adapters with an IPv4 gateway over virtual
    /// adapters (WSL, Hyper-V, VirtualBox, VPN) so phones connect cleanly on the first try.
    /// </summary>
    public static string DetectPrimaryLanIp()
    {
        string? fallback = null;
        foreach (var ni in NetworkInterface.GetAllNetworkInterfaces())
        {
            if (ni.OperationalStatus != OperationalStatus.Up) continue;
            if (ni.NetworkInterfaceType is NetworkInterfaceType.Loopback or NetworkInterfaceType.Tunnel) continue;

            string desc = (ni.Description + " " + ni.Name).ToLowerInvariant();
            bool looksVirtual = desc.Contains("virtual") || desc.Contains("wsl") || desc.Contains("vethernet") || desc.Contains("vmware") || desc.Contains("vbox");
            var props = ni.GetIPProperties();
            bool hasGateway = props.GatewayAddresses.Any(g => g.Address.AddressFamily == AddressFamily.InterNetwork);

            foreach (var ua in props.UnicastAddresses)
            {
                if (ua.Address.AddressFamily != AddressFamily.InterNetwork || !IsPrivateLanIpv4(ua.Address)) continue;
                string ipStr = ua.Address.ToString();
                if (!looksVirtual && hasGateway) return ipStr;
                fallback ??= ipStr;
            }
        }
        return fallback ?? "127.0.0.1";
    }
}
