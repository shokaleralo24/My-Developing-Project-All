using System.Net;
using System.Text.RegularExpressions;
using RasVibe.Models;

namespace RasVibe.Services;

/// <summary>
/// Native replacement for the HTML page's &lt;Capture&gt; step: opens the watch page,
/// finds the real .m3u8/.mp4 (following iframes up to 2 levels) and returns it with
/// the Referer/Origin the server expects.
/// </summary>
public static class CaptureResolver
{
    private static readonly Regex MediaUrl = new(
        @"(https?:)?//[^\s""'<>\\]+?\.(m3u8|mp4|mkv|mpd)(\?[^\s""'<>\\]*)?", RegexOptions.IgnoreCase);
    private static readonly Regex Iframe = new(@"<iframe[^>]+src=[""']([^""']+)[""']", RegexOptions.IgnoreCase);
    private static readonly Regex Atob = new(@"atob\([""']([A-Za-z0-9+/=]{16,})[""']\)");

    public static async Task<StreamOption?> ResolveAsync(StreamOption src, CancellationToken ct = default)
    {
        try { return await ResolvePage(src.Url, src.Url, 0, ct); }
        catch (Exception ex) { Log.Write($"Capture failed {src.Url}: {ex.Message}"); return null; }
    }

    private static async Task<StreamOption?> ResolvePage(string url, string referer, int depth, CancellationToken ct)
    {
        var html = await Net.GetStringAsync(url, new Dictionary<string, string> { ["Referer"] = referer }, bustCache: false, ct: ct);
        html = WebUtility.HtmlDecode(html).Replace("\\/", "/");
        foreach (System.Text.RegularExpressions.Match b in Atob.Matches(html))
        {
            try { html += "\n" + System.Text.Encoding.UTF8.GetString(Convert.FromBase64String(b.Groups[1].Value)); } catch { }
        }
        var m = MediaUrl.Match(html);
        if (m.Success)
        {
            var media = m.Value.StartsWith("//") ? "https:" + m.Value : m.Value;
            var origin = new Uri(url).GetLeftPart(UriPartial.Authority);
            var opt = new StreamOption { Label = "Auto", Url = media };
            opt.Headers["Referer"] = origin + "/";
            opt.Headers["Origin"] = origin;
            return opt;
        }
        if (depth >= 2) return null;
        foreach (System.Text.RegularExpressions.Match f in Iframe.Matches(html))
        {
            if (!Uri.TryCreate(new Uri(url), f.Groups[1].Value, out var next)) continue;
            var r = await ResolvePage(next.ToString(), url, depth + 1, ct);
            if (r != null) return r;
        }
        return null;
    }
}
