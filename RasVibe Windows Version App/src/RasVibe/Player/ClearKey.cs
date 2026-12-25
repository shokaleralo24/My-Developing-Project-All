using System.Text;
using System.Text.Json;
using System.Text.RegularExpressions;
using RasVibe.Models;

namespace RasVibe.Player;

/// <summary>
/// ClearKey keys from playlists/links (#KODIPROP license_key, |drmLicense=):
/// "KID:KEY", "KID1:KEY1,KID2:KEY2", a bare KEY, or JSON {"keys":[{"kid":"..","k":".."}]}.
/// Turned into FFmpeg options so mpv decrypts DASH/MP4 (CENC) itself.
/// </summary>
public static class ClearKey
{
    private static readonly Regex Hex32 = new("^[0-9a-fA-F]{32}$");

    public static List<(string? Kid, string Key)> Parse(string? license)
    {
        var list = new List<(string?, string)>();
        var s = (license ?? "").Trim();
        if (s.Length == 0 || s.StartsWith("http", StringComparison.OrdinalIgnoreCase)) return list;
        if (s.StartsWith("{"))
        {
            try
            {
                using var d = JsonDocument.Parse(s);
                if (d.RootElement.TryGetProperty("keys", out var keys) && keys.ValueKind == JsonValueKind.Array)
                {
                    foreach (var k in keys.EnumerateArray())
                    {
                        var kid = k.TryGetProperty("kid", out var a) ? B64UrlToHex(a.GetString()) : null;
                        var key = k.TryGetProperty("k", out var b) ? B64UrlToHex(b.GetString()) : null;
                        if (key != null && Hex32.IsMatch(key)) list.Add((kid != null && Hex32.IsMatch(kid) ? kid : null, key));
                    }
                }
                else
                {
                    foreach (var p in d.RootElement.EnumerateObject())
                    {
                        var kid = Clean(p.Name); var key = Clean(p.Value.ToString());
                        if (Hex32.IsMatch(key)) list.Add((Hex32.IsMatch(kid) ? kid : null, key));
                    }
                }
            }
            catch { }
            return list;
        }
        foreach (var pair in s.Split(new[] { ',', ';', ' ', '\n' }, StringSplitOptions.RemoveEmptyEntries))
        {
            var i = pair.IndexOfAny(new[] { ':', '=' });
            if (i > 0)
            {
                var kid = Clean(pair[..i]); var key = Clean(pair[(i + 1)..]);
                if (Hex32.IsMatch(key)) list.Add((Hex32.IsMatch(kid) ? kid : null, key));
            }
            else if (Hex32.IsMatch(Clean(pair))) list.Add((null, Clean(pair)));
        }
        return list;
    }

    /// <summary>Value for mpv's demuxer-lavf-o ("" when the stream has no ClearKey keys).</summary>
    public static string LavfOptions(StreamOption s)
    {
        var type = (s.LicenseType ?? "").ToLowerInvariant();
        if (type.Length > 0 && !type.Contains("clearkey") && !type.Contains("org.w3")) return "";
        var keys = Parse(s.LicenseKey);
        if (keys.Count == 0) return "";
        var first = keys[0].Key;
        var opts = new List<string>
        {
            "cenc_decryption_key=" + first,   // DASH (dashdec), FFmpeg 6+
            "decryption_key=" + first,        // plain MP4 (mov)
        };
        var byKid = string.Join(":", keys.Where(k => k.Kid != null).Select(k => k.Kid + "=" + k.Key));
        if (byKid.Length > 0)
        {
            // Several keys (audio/video) by KID, FFmpeg 7.1+; %n% = literal text for mpv
            opts.Add($"cenc_decryption_keys=%{byKid.Length}%{byKid}");
            opts.Add($"decryption_keys=%{byKid.Length}%{byKid}");
        }
        return string.Join(",", opts);
    }

    private static string Clean(string v) => v.Trim().Trim('"', '\'').Replace("-", "").ToLowerInvariant();

    private static string? B64UrlToHex(string? v)
    {
        if (string.IsNullOrWhiteSpace(v)) return null;
        var c = Clean(v!);
        if (Hex32.IsMatch(c)) return c;
        var s = v!.Trim().Replace('-', '+').Replace('_', '/');
        s = s.PadRight(s.Length + (4 - s.Length % 4) % 4, '=');
        try
        {
            var b = Convert.FromBase64String(s);
            var sb = new StringBuilder();
            foreach (var x in b) sb.Append(x.ToString("x2"));
            return sb.ToString();
        }
        catch { return null; }
    }
}
