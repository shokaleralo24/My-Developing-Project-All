namespace RasVibe.Models;

/// <summary>One Firebase entry with Link/Logo/Order (Category, Auto Live Event, Live TV Channel).</summary>
public sealed class SourceItem
{
    public string Name { get; set; } = "";
    public string Link { get; set; } = "";
    public string Logo { get; set; } = "";
    public double Order { get; set; } = double.MaxValue;
}

/// <summary>A selectable stream: "Label,,URL" pieces inside matches/movies link strings.</summary>
public sealed class StreamOption
{
    public string Label { get; set; } = "";
    public string Url { get; set; } = "";
    /// <summary>URL ended with &lt;Capture&gt;: the page must be resolved to a real stream first.</summary>
    public bool NeedsCapture { get; set; }
    public Dictionary<string, string> Headers { get; } = new(StringComparer.OrdinalIgnoreCase);
    public List<string> VlcOptions { get; } = new();
    /// <summary>DRM info from #KODIPROP (e.g. clearkey). LibVLC cannot decrypt these.</summary>
    public string? LicenseType { get; set; }
    public string? LicenseKey { get; set; }
}

public sealed class Match : System.ComponentModel.INotifyPropertyChanged
{
    public string EventTitle { get; set; } = "";
    public DateTimeOffset? MatchTime { get; set; }
    public string Team1Title { get; set; } = "";
    public string Team2Title { get; set; } = "";
    public string Team1Logo { get; set; } = "";
    public string Team2Logo { get; set; } = "";
    public bool IsHot { get; set; }
    public List<StreamOption> Streams { get; set; } = new();

    public event System.ComponentModel.PropertyChangedEventHandler? PropertyChanged;

    private static readonly TimeSpan TwoHours = TimeSpan.FromHours(2);

    /// <summary>Same rule as the Home UI: 3 h default, ODI 10 h, TEST 5 days.</summary>
    public TimeSpan MaxDuration
    {
        get
        {
            var l = EventTitle.ToUpperInvariant();
            if (l.Contains("ODI")) return TimeSpan.FromHours(10);
            if (l.Contains("TEST")) return TimeSpan.FromDays(5);
            return TimeSpan.FromHours(3);
        }
    }
    private bool IsTest => EventTitle.ToUpperInvariant().Contains("TEST");

    /// <summary>0 = Live, 1 = Upcoming, 2 = Finished (Recent).</summary>
    public int StateAt(DateTimeOffset now)
    {
        if (MatchTime is not { } start) return 1;
        if (start <= now) return now - start <= MaxDuration ? 0 : 2;
        return 1;
    }

    public bool IsExpiredAt(DateTimeOffset now) =>
        MatchTime is { } start && now - (start + MaxDuration) > TwoHours;

    public string StartTimeText => MatchTime?.ToLocalTime().ToString("hh:mm tt") ?? "";
    public string StartDateText => MatchTime?.ToLocalTime().ToString("dd/MM/yyyy") ?? "";

    public string TimerText { get; private set; } = "--:--:--";
    /// <summary>"red", "orange", "green" or "" (white) like the .timer classes.</summary>
    public string TimerColor { get; private set; } = "";
    public bool TimerDot { get; private set; }

    /// <summary>Recomputes the countdown text; called once a second by the Home view.</summary>
    public void Tick(DateTimeOffset now)
    {
        string text, color = ""; bool dot = false;
        if (MatchTime is not { } start) { text = "--:--:--"; }
        else
        {
            var diff = start - now;
            var elapsed = diff.Duration();
            if (diff < TimeSpan.Zero)
            {
                if (IsTest)
                {
                    var day = (int)(elapsed.TotalMilliseconds / 86400000) + 1;
                    var mod = elapsed.TotalMilliseconds % 86400000;
                    if (day <= 5 && mod <= 21600000) { color = "red"; dot = true; text = $"Day {day} | Live Session"; }
                    else if (day <= 5) { color = "orange"; text = $"Day {Math.Min(day, 5)} | Stumps / Break"; }
                    else text = "Finished";
                }
                else if (elapsed <= MaxDuration)
                {
                    color = "red"; dot = true;
                    text = $"Live | Playing {(int)elapsed.TotalHours}h {elapsed.Minutes}m {elapsed.Seconds}s";
                }
                else text = "Finished";
            }
            else
            {
                var h = (int)diff.TotalHours;
                if (h > 24) { color = "orange"; text = $"Start in: {h / 24}d {h % 24}h"; }
                else if (h >= 1) { color = "orange"; text = $"Start in: {h}h {diff.Minutes}m"; }
                else { color = "green"; text = $"Start in: {h}h {diff.Minutes}m {diff.Seconds}s"; }
            }
        }
        if (text != TimerText) { TimerText = text; Raise(nameof(TimerText)); }
        if (color != TimerColor) { TimerColor = color; Raise(nameof(TimerColor)); }
        if (dot != TimerDot) { TimerDot = dot; Raise(nameof(TimerDot)); }
    }

    private void Raise(string n) => PropertyChanged?.Invoke(this, new System.ComponentModel.PropertyChangedEventArgs(n));
}

/// <summary>One event card of "Popular Live Events (Auto)": a channel from a source playlist.</summary>
public sealed class LiveEventItem
{
    public string Name { get; set; } = "";
    public string Logo { get; set; } = "";
    /// <summary>Small round source logo in the top-left corner (FanCode, Willow...).</summary>
    public string SiteIcon { get; set; } = "";
    public string Group { get; set; } = "";
    public string Source { get; set; } = "";
    public StreamOption Stream { get; set; } = new();
}

public sealed class Movie
{
    public string Id { get; set; } = "";
    public string Title { get; set; } = "";
    public string Details { get; set; } = "";
    public string Img { get; set; } = "";
    public string Date { get; set; } = "";
    public List<StreamOption> Streams { get; set; } = new();
}

/// <summary>A channel inside an M3U playlist.</summary>
public sealed class Channel
{
    public string Name { get; set; } = "";
    public string Logo { get; set; } = "";
    public string Group { get; set; } = "";
    public StreamOption Stream { get; set; } = new();
}

public sealed class PlatformVersion
{
    public string Version { get; set; } = "";
    public string Link { get; set; } = "";
}

public sealed class AppConfig
{
    public List<SourceItem> Categories { get; set; } = new();
    public List<SourceItem> AutoLiveEvents { get; set; } = new();
    public List<SourceItem> LiveTvChannels { get; set; } = new();
    public List<string> MatchUrls { get; set; } = new();
    public List<string> MovieUrls { get; set; } = new();
    public PlatformVersion? Windows { get; set; }
    public Dictionary<string, string> Social { get; set; } = new();
}
