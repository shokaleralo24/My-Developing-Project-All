using System.Text.RegularExpressions;
using RasVibe.Models;

namespace RasVibe.Services;

/// <summary>
/// Parses the link format used in matches.json / movies.json:
/// "Label,,URL,)Label2,,URL2" — URL may end with "&lt;Capture&gt;" and may carry
/// "|User-Agent=..&amp;Referer=..|Cookie=..|drmScheme=clearkey&amp;drmLicense=KID:KEY" (same rules as the mobile app).
/// </summary>
public static class StreamLinkParser
{
    private static readonly Regex AndSplit = new(@"&(?=[A-Za-z0-9_-]+\s*=)");

    public static List<StreamOption> Parse(string? raw)
    {
        var list = new List<StreamOption>();
        if (string.IsNullOrWhiteSpace(raw)) return list;
        foreach (var part in raw!.Split(new[] { ",)" }, StringSplitOptions.RemoveEmptyEntries))
        {
            var p = part.Trim();
            string label, url;
            var i = p.IndexOf(",,", StringComparison.Ordinal);
            if (i >= 0) { label = p[..i].Trim(); url = p[(i + 2)..].Trim(); }
            else { label = $"Server {list.Count + 1}"; url = p; }
            if (url.Length == 0) continue;
            var opt = new StreamOption { Label = label.Length > 0 ? label : $"Server {list.Count + 1}" };
            if (WebCapture.HasCaptureMark(url))
            {
                opt.NeedsCapture = true;
                url = WebCapture.StripCaptureMark(url);
            }
            opt.Url = ApplyPipeHeaders(url, opt);
            list.Add(opt);
        }
        return list;
    }

    /// <summary>
    /// Kodi/NSPlayer style "url|User-Agent=x&amp;Referer=y|drmScheme=clearkey&amp;drmLicense=kid:key".
    /// Headers and DRM go into <paramref name="opt"/>; returns the clean URL.
    /// </summary>
    public static string ApplyPipeHeaders(string url, StreamOption opt)
    {
        var pipe = url.IndexOf('|');
        if (pipe < 0) return url.Trim();
        var clean = url[..pipe].Trim();
        if (clean.EndsWith("?")) clean = clean[..^1];
        foreach (var seg in url[(pipe + 1)..].Split('|'))
        {
            foreach (var piece in AndSplit.Split(seg))
            {
                var part = piece.Trim();
                var eq = part.IndexOf('=');
                if (eq <= 0) continue;
                var key = part[..eq].Trim();
                var value = part[(eq + 1)..].Trim();
                if (value.Length == 0) continue;
                switch (key.ToLowerInvariant().Replace("-", "").Replace("_", ""))
                {
                    case "drmscheme": case "drmtype": case "scheme": case "licensetype":
                        opt.LicenseType = value.ToLowerInvariant(); break;
                    case "drmlicense": case "drmkey": case "key": case "license": case "licensekey": case "licenseurl":
                        opt.LicenseKey = value; break;
                    case "referer": case "referrer": opt.Headers["Referer"] = value; break;
                    case "useragent": case "ua": opt.Headers["User-Agent"] = value; break;
                    case "cookie": opt.Headers["Cookie"] = value; break;
                    case "origin": opt.Headers["Origin"] = value; break;
                    case "authorization": case "auth": opt.Headers["Authorization"] = value; break;
                    default: opt.Headers[key] = value; break;
                }
            }
        }
        if (opt.LicenseType == null && !string.IsNullOrEmpty(opt.LicenseKey))
            opt.LicenseType = opt.LicenseKey!.Contains(':') && !opt.LicenseKey.StartsWith("http", StringComparison.OrdinalIgnoreCase)
                ? "clearkey" : "widevine";
        return clean;
    }
}
