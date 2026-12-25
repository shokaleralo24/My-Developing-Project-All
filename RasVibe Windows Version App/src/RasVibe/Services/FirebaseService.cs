using System.IO;
using System.Text.Json;
using System.Text.RegularExpressions;
using RasVibe.Models;

namespace RasVibe.Services;

/// <summary>
/// Reads everything from Firebase Realtime Database (public read, REST).
/// Every list is enumerated dynamically: categories, events, channels and "Link N"
/// keys can be added or removed in Firebase without a new build.
/// </summary>
public static class FirebaseService
{
    public const string DbUrl = "https://rasvibe-76ab2-default-rtdb.firebaseio.com/";
    private static readonly string CacheFile = Path.Combine(Log.Dir, "firebase-cache.json");

    public static async Task<AppConfig> LoadAsync(CancellationToken ct = default)
    {
        string json;
        try
        {
            json = await Net.GetStringAsync(DbUrl + ".json", ct: ct).ConfigureAwait(false);
            try { Directory.CreateDirectory(Log.Dir); File.WriteAllText(CacheFile, json); } catch { }
        }
        catch (Exception ex)
        {
            Log.Write("Firebase online load failed, using cache: " + ex.Message);
            json = File.Exists(CacheFile) ? File.ReadAllText(CacheFile) : "{}";
        }
        return Parse(json);
    }

    public static AppConfig Parse(string json)
    {
        var cfg = new AppConfig();
        using var doc = JsonDocument.Parse(json);
        var root = doc.RootElement;

        if (root.TryGetProperty("App Data", out var data) && data.ValueKind == JsonValueKind.Object)
        {
            cfg.Categories = ReadSources(data, "Category");
            cfg.AutoLiveEvents = ReadSources(data, "Auto Live Event");
            cfg.LiveTvChannels = ReadSources(data, "Live TV Channels");
            cfg.MatchUrls = ReadLinks(data, "My Live Event");
            cfg.MovieUrls = ReadLinks(data, "Movie List");
        }
        if (root.TryGetProperty("All App Version", out var ver) &&
            ver.TryGetProperty("RasVibe Windows Version", out var win))
        {
            cfg.Windows = new PlatformVersion { Version = Str(win, "Version"), Link = Str(win, "Link") };
        }
        if (root.TryGetProperty("Social media", out var soc) && soc.ValueKind == JsonValueKind.Object)
            foreach (var p in soc.EnumerateObject())
                if (p.Value.ValueKind == JsonValueKind.String) cfg.Social[p.Name] = p.Value.GetString()!;
        return cfg;
    }

    /// <summary>Children with Link + Logo + Order; missing link is skipped, sorted by Order then name.</summary>
    private static List<SourceItem> ReadSources(JsonElement parent, string key)
    {
        var list = new List<SourceItem>();
        if (!parent.TryGetProperty(key, out var node) || node.ValueKind != JsonValueKind.Object) return list;
        foreach (var p in node.EnumerateObject())
        {
            if (p.Value.ValueKind != JsonValueKind.Object) continue;
            var link = Str(p.Value, "Link").Trim();
            if (link.Length == 0) continue;
            var item = new SourceItem { Name = p.Name, Link = link, Logo = Str(p.Value, "Logo").Trim() };
            if (p.Value.TryGetProperty("Order", out var o))
            {
                if (o.ValueKind == JsonValueKind.Number) item.Order = o.GetDouble();
                else if (o.ValueKind == JsonValueKind.String && double.TryParse(o.GetString(), out var d)) item.Order = d;
            }
            list.Add(item);
        }
        return list.OrderBy(i => i.Order).ThenBy(i => i.Name, StringComparer.OrdinalIgnoreCase).ToList();
    }

    /// <summary>"Link 1", "Link 2", ... sorted by number, duplicates and blanks removed.</summary>
    private static List<string> ReadLinks(JsonElement parent, string key)
    {
        if (!parent.TryGetProperty(key, out var node)) return new();
        if (node.ValueKind == JsonValueKind.String) return new() { node.GetString()! };
        if (node.ValueKind != JsonValueKind.Object) return new();
        var rx = new Regex(@"(\d+)");
        return node.EnumerateObject()
            .Where(p => p.Value.ValueKind == JsonValueKind.String && !string.IsNullOrWhiteSpace(p.Value.GetString()))
            .Select(p => (n: rx.Match(p.Name) is { Success: true } m ? int.Parse(m.Value) : int.MaxValue, url: p.Value.GetString()!.Trim()))
            .OrderBy(x => x.n)
            .Select(x => x.url)
            .Distinct(StringComparer.OrdinalIgnoreCase)
            .ToList();
    }

    private static string Str(JsonElement e, string name) =>
        e.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";
}
