using System.Text.Json;
using System.Text.RegularExpressions;
using RasVibe.Models;

namespace RasVibe.Services;

/// <summary>
/// M3U parser that keeps the per-channel extras phones use:
/// #EXTVLCOPT (user-agent / referrer / origin / cookie), #EXTHTTP JSON headers, "|Header=" suffixes
/// and #KODIPROP (clearkey license_key, stream headers) — needed for sources like Tapmad, Fancode, Toffee.
/// Everything between one #EXTINF and the next belongs to that channel, so option lines
/// written after the URL (as in some playlists) are not lost or given to the next channel.
/// </summary>
public static class M3uParser
{
    private static readonly Regex Attr = new("([a-zA-Z0-9-]+)=\"([^\"]*)\"");

    public static List<Channel> Parse(string text)
    {
        var result = new List<Channel>();
        Channel? cur = null;
        bool hasUrl = false;

        void Flush()
        {
            if (cur != null && hasUrl)
            {
                if (cur.Name.Length == 0) cur.Name = $"Channel {result.Count + 1}";
                cur.Stream.Label = cur.Name;
                result.Add(cur);
            }
            cur = null; hasUrl = false;
        }

        foreach (var rawLine in text.Split('\n'))
        {
            var line = rawLine.Trim().TrimStart('\uFEFF');
            if (line.Length == 0) continue;
            if (line.StartsWith("#EXTINF", StringComparison.OrdinalIgnoreCase))
            {
                Flush();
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
            else if (line.StartsWith("#EXTGRP", StringComparison.OrdinalIgnoreCase))
            {
                cur ??= new Channel();
                if (cur.Group.Length == 0) cur.Group = line[(line.IndexOf(':') + 1)..].Trim();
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
                    else if (k == "http-cookie") cur.Stream.Headers["Cookie"] = v;
                }
            }
            else if (line.StartsWith("#EXTHTTP", StringComparison.OrdinalIgnoreCase))
            {
                cur ??= new Channel();
                try
                {
                    using var d = JsonDocument.Parse(line[(line.IndexOf(':') + 1)..]);
                    foreach (var p in d.RootElement.EnumerateObject())
                        cur.Stream.Headers[NormalizeHeader(p.Name)] = p.Value.ToString();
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
                    if (k.EndsWith("license_type")) cur.Stream.LicenseType = v.ToLowerInvariant();
                    else if (k.EndsWith("license_key")) cur.Stream.LicenseKey = v;
                    else if (k.EndsWith("stream_headers") || k.EndsWith("common_headers") || k.EndsWith("manifest_headers"))
                        foreach (var kv in v.Split('&'))
                        {
                            var e = kv.IndexOf('=');
                            if (e > 0) cur.Stream.Headers[NormalizeHeader(Uri.UnescapeDataString(kv[..e]))] = Uri.UnescapeDataString(kv[(e + 1)..]);
                        }
                }
            }
            else if (!line.StartsWith("#"))
            {
                if (hasUrl)
                {
                    // A second URL without its own #EXTINF: a new channel with the same name/logo
                    var prev = cur!;
                    Flush();
                    cur = new Channel { Name = prev.Name, Logo = prev.Logo, Group = prev.Group };
                }
                cur ??= new Channel();
                cur.Stream.Url = StreamLinkParser.ApplyPipeHeaders(line, cur.Stream);
                hasUrl = true;
            }
        }
        Flush();
        return result;
    }

    private static string NormalizeHeader(string name)
    {
        switch (name.Trim().ToLowerInvariant())
        {
            case "user-agent": case "useragent": return "User-Agent";
            case "referer": case "referrer": return "Referer";
            case "origin": return "Origin";
            case "cookie": return "Cookie";
            default: return name.Trim();
        }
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
