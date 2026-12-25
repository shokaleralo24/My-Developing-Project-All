using System.Text.Json;
using RasVibe.Models;

namespace RasVibe.Services;

/// <summary>Loads matches and movies from every "Link N" URL; a failing source is skipped.</summary>
public static class ContentService
{
    public static async Task<List<Match>> LoadMatchesAsync(IEnumerable<string> urls, CancellationToken ct = default)
    {
        var all = new List<Match>();
        foreach (var url in urls)
        {
            try
            {
                using var doc = JsonDocument.Parse(await Net.GetStringAsync(url, ct: ct));
                if (doc.RootElement.ValueKind != JsonValueKind.Array) continue;
                foreach (var e in doc.RootElement.EnumerateArray())
                {
                    var m = new Match
                    {
                        EventTitle = S(e, "eventTitle"),
                        Team1Title = S(e, "team1Title"), Team2Title = S(e, "team2Title"),
                        Team1Logo = S(e, "team1Logo"), Team2Logo = S(e, "team2Logo"),
                        IsHot = e.TryGetProperty("isHot", out var h) && h.ValueKind == JsonValueKind.True,
                        Streams = StreamLinkParser.Parse(S(e, "streamLink")),
                    };
                    if (DateTimeOffset.TryParse(S(e, "matchTime"), out var t)) m.MatchTime = t;
                    all.Add(m);
                }
            }
            catch (Exception ex) { Log.Write($"Matches source failed {url}: {ex.Message}"); }
        }
        return all.OrderBy(m => m.MatchTime ?? DateTimeOffset.MaxValue).ToList();
    }

    public static async Task<List<Movie>> LoadMoviesAsync(IEnumerable<string> urls, CancellationToken ct = default)
    {
        var all = new List<Movie>();
        var seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        foreach (var url in urls)
        {
            try
            {
                using var doc = JsonDocument.Parse(await Net.GetStringAsync(url, ct: ct));
                if (doc.RootElement.ValueKind != JsonValueKind.Array) continue;
                foreach (var e in doc.RootElement.EnumerateArray())
                {
                    var mv = new Movie
                    {
                        Id = S(e, "id"), Title = S(e, "title"), Details = S(e, "details"),
                        Img = S(e, "img"), Date = S(e, "date"),
                        Streams = StreamLinkParser.Parse(S(e, "link")),
                    };
                    var key = mv.Id.Length > 0 ? mv.Id : mv.Title;
                    if (key.Length == 0 || !seen.Add(key)) continue;
                    all.Add(mv);
                }
            }
            catch (Exception ex) { Log.Write($"Movie source failed {url}: {ex.Message}"); }
        }
        return all;
    }

    public static async Task<List<Channel>> LoadPlaylistAsync(string url, CancellationToken ct = default)
    {
        var text = await Net.GetStringAsync(url, ct: ct);
        var t = text.TrimStart();
        if (t.StartsWith("#EXTM3U") || t.StartsWith("#EXTINF")) return M3uParser.Parse(text);
        // A direct stream (e.g. a single .m3u8 channel) is returned as one channel.
        return new() { new Channel { Name = "Live", Stream = new StreamOption { Label = "Live", Url = url } } };
    }

    private static string S(JsonElement e, string n) =>
        e.TryGetProperty(n, out var v) ? (v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : v.ToString()) : "";
}
