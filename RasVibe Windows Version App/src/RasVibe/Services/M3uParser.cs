using System.Text.Json;
using System.Text.RegularExpressions;
using RasVibe.Models;

namespace RasVibe.Services;

/// <summary>
/// M3U parser that keeps the per-channel extras phones use:
/// #EXTVLCOPT (user-agent / referrer), #EXTHTTP JSON headers, "|Header=" suffixes
/// and #KODIPROP DRM license info (clearkey) — needed for sources like Tapmad.
/// </summary>
public static class M3uParser
{
    private static readonly Regex Attr = new("([a-zA-Z0-9-]+)=\"([^\"]*)\"");

    public static List<Channel> Parse(string text)
    {
        var result = new List<Channel>();
        Channel? cur = null;
        foreach (var rawLine in text.Split('\n'))
        {
            var line = rawLine.Trim();
            if (line.Length == 0) continue;
            if (line.StartsWith("#EXTINF", StringComparison.OrdinalIgnoreCase))
            {
                cur = new Channel();
                foreach (System.Text.RegularExpressions.Match m in Attr.Matches(line))
                {
                    switch (m.Groups[1].Value.ToLowerInvariant())
                    {
                        case "tvg-logo": cur.Logo = m.Groups[2].Value; break;
                        case "group-title": cur.Group = m.Groups[2].Value; break;
                        case "tvg-name": if (cur.Name.Length == 0) cur.Name = m.Groups[2].Value; break;
                    }
                }
                var comma = LastCommaOutsideQuotes(line);
                if (comma >= 0 && comma < line.Length - 1) cur.Name = line[(comma + 1)..].Trim();
            }
            else if (line.StartsWith("#EXTVLCOPT", StringComparison.OrdinalIgnoreCase))
            {
                cur ??= new Channel();
                var opt = line[(line.IndexOf(':') + 1)..].Trim();
                var eq = opt.IndexOf('=');
                if (eq > 0)
                {
                    var k = opt[..eq].Trim().ToLowerInvariant(); var v = opt[(eq + 1)..].Trim();
                    if (k == "http-user-agent") cur.Stream.Headers["User-Agent"] = v;
                    else if (k == "http-referrer" || k == "http-referer") cur.Stream.Headers["Referer"] = v;
                    else if (k == "http-origin") cur.Stream.Headers["Origin"] = v;
                    else cur.Stream.VlcOptions.Add(":" + opt);
                }
            }
            else if (line.StartsWith("#EXTHTTP", StringComparison.OrdinalIgnoreCase))
            {
                cur ??= new Channel();
                try
                {
                    using var d = JsonDocument.Parse(line[(line.IndexOf(':') + 1)..]);
                    foreach (var p in d.RootElement.EnumerateObject())
                        cur.Stream.Headers[p.Name] = p.Value.ToString();
                }
                catch { }
            }
            else if (line.StartsWith("#KODIPROP", StringComparison.OrdinalIgnoreCase))
            {
                cur ??= new Channel();
                var prop = line[(line.IndexOf(':') + 1)..].Trim();
                var eq = prop.IndexOf('=');
                if (eq > 0)
                {
                    var k = prop[..eq].Trim().ToLowerInvariant(); var v = prop[(eq + 1)..].Trim();
                    if (k.EndsWith("license_type")) cur.Stream.LicenseType = v;
                    else if (k.EndsWith("license_key")) cur.Stream.LicenseKey = v;
                    else if (k.EndsWith("stream_headers"))
                        foreach (var kv in v.Split('&'))
                        {
                            var e = kv.IndexOf('=');
                            if (e > 0) cur.Stream.Headers[Uri.UnescapeDataString(kv[..e])] = Uri.UnescapeDataString(kv[(e + 1)..]);
                        }
                }
            }
            else if (!line.StartsWith('#'))
            {
                cur ??= new Channel();
                cur.Stream.Url = StreamLinkParser.ApplyPipeHeaders(line, cur.Stream);
                cur.Stream.Label = cur.Name;
                if (cur.Name.Length == 0) cur.Name = $"Channel {result.Count + 1}";
                result.Add(cur);
                cur = null;
            }
        }
        return result;
    }

    private static int LastCommaOutsideQuotes(string s)
    {
        bool q = false; int last = -1;
        for (int i = 0; i < s.Length; i++)
        {
            if (s[i] == '"') q = !q;
            else if (s[i] == ',' && !q) last = i;
        }
        return last;
    }
}
