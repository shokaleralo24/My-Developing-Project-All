using RasVibe.Models;

namespace RasVibe.Services;

/// <summary>
/// Parses the link format used in matches.json / movies.json:
/// "Label,,URL,)Label2,,URL2" — URL may end with "&lt;Capture&gt;" and may carry
/// "|User-Agent=..&amp;Referer=.." style headers.
/// </summary>
public static class StreamLinkParser
{
    public static List<StreamOption> Parse(string? raw)
    {
        var list = new List<StreamOption>();
        if (string.IsNullOrWhiteSpace(raw)) return list;
        foreach (var part in raw.Split(",)", StringSplitOptions.RemoveEmptyEntries))
        {
            var p = part.Trim();
            string label, url;
            var i = p.IndexOf(",,", StringComparison.Ordinal);
            if (i >= 0) { label = p[..i].Trim(); url = p[(i + 2)..].Trim(); }
            else { label = $"Server {list.Count + 1}"; url = p; }
            if (url.Length == 0) continue;
            var opt = new StreamOption { Label = label.Length > 0 ? label : $"Server {list.Count + 1}" };
            if (url.EndsWith("<Capture>", StringComparison.OrdinalIgnoreCase))
            {
                opt.NeedsCapture = true;
                url = url[..^"<Capture>".Length];
            }
            opt.Url = ApplyPipeHeaders(url, opt);
            list.Add(opt);
        }
        return list;
    }

    /// <summary>Kodi/ExoPlayer style "url|User-Agent=x&amp;Referer=y". Returns the clean URL.</summary>
    public static string ApplyPipeHeaders(string url, StreamOption opt)
    {
        var pipe = url.IndexOf('|');
        if (pipe < 0) return url;
        foreach (var kv in url[(pipe + 1)..].Split('&', StringSplitOptions.RemoveEmptyEntries))
        {
            var eq = kv.IndexOf('=');
            if (eq <= 0) continue;
            opt.Headers[Uri.UnescapeDataString(kv[..eq]).Trim()] = Uri.UnescapeDataString(kv[(eq + 1)..]).Trim();
        }
        return url[..pipe];
    }
}
