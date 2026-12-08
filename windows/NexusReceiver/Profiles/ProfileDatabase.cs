using Microsoft.Data.Sqlite;

namespace NexusReceiver.Profiles;

public sealed record ConnectionHistoryEntry(long Id, string DeviceName, string IpAddress, string ConnectedAtUtc, int DurationSeconds);

public sealed class ProfileDatabase
{
    private readonly string _connString;

    public ProfileDatabase(string? dbPath = null)
    {
        string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "NEXUSController");
        Directory.CreateDirectory(dir);
        string path = dbPath ?? Path.Combine(dir, "nexus_receiver.db");
        _connString = $"Data Source={path}";
        Initialize();
    }

    private void Initialize()
    {
        using var conn = new SqliteConnection(_connString);
        conn.Open();
        using var cmd = conn.CreateCommand();
        cmd.CommandText = """
            CREATE TABLE IF NOT EXISTS connection_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                device_name TEXT NOT NULL,
                ip_address TEXT NOT NULL,
                connected_at_utc TEXT NOT NULL,
                duration_seconds INTEGER NOT NULL DEFAULT 0
            );
            CREATE TABLE IF NOT EXISTS profiles (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                json_payload TEXT NOT NULL,
                updated_at_utc TEXT NOT NULL
            );
            CREATE TABLE IF NOT EXISTS app_settings (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            );
        """;
        cmd.ExecuteNonQuery();
    }

    public void RecordConnection(string deviceName, string ip, DateTime connectedAtUtc, int durationSeconds)
    {
        using var conn = new SqliteConnection(_connString);
        conn.Open();
        using var cmd = conn.CreateCommand();
        cmd.CommandText = "INSERT INTO connection_history (device_name, ip_address, connected_at_utc, duration_seconds) VALUES ($n, $ip, $ts, $d)";
        cmd.Parameters.AddWithValue("$n", deviceName);
        cmd.Parameters.AddWithValue("$ip", ip);
        cmd.Parameters.AddWithValue("$ts", connectedAtUtc.ToString("O"));
        cmd.Parameters.AddWithValue("$d", durationSeconds);
        cmd.ExecuteNonQuery();
    }

    public List<ConnectionHistoryEntry> GetRecentConnections(int limit = 25)
    {
        var list = new List<ConnectionHistoryEntry>();
        using var conn = new SqliteConnection(_connString);
        conn.Open();
        using var cmd = conn.CreateCommand();
        cmd.CommandText = "SELECT id, device_name, ip_address, connected_at_utc, duration_seconds FROM connection_history ORDER BY id DESC LIMIT $l";
        cmd.Parameters.AddWithValue("$l", limit);
        using var reader = cmd.ExecuteReader();
        while (reader.Read())
        {
            list.Add(new ConnectionHistoryEntry(reader.GetInt64(0), reader.GetString(1), reader.GetString(2), reader.GetString(3), reader.GetInt32(4)));
        }
        return list;
    }

    public void SetSetting(string key, string value)
    {
        using var conn = new SqliteConnection(_connString);
        conn.Open();
        using var cmd = conn.CreateCommand();
        cmd.CommandText = "INSERT INTO app_settings (key, value) VALUES ($k, $v) ON CONFLICT(key) DO UPDATE SET value = excluded.value";
        cmd.Parameters.AddWithValue("$k", key);
        cmd.Parameters.AddWithValue("$v", value);
        cmd.ExecuteNonQuery();
    }

    public string? GetSetting(string key)
    {
        using var conn = new SqliteConnection(_connString);
        conn.Open();
        using var cmd = conn.CreateCommand();
        cmd.CommandText = "SELECT value FROM app_settings WHERE key = $k";
        cmd.Parameters.AddWithValue("$k", key);
        return cmd.ExecuteScalar() as string;
    }
}
