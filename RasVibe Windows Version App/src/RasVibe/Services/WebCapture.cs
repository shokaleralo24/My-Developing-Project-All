using System.IO;
using System.Text.Json;
using System.Text.RegularExpressions;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.Wpf;
using RasVibe.Models;

namespace RasVibe.Services;

/// <summary>
/// Hidden capture browser for links ending with &lt;Capture&gt; (same rules as the Capture Link app):
/// the page opens muted in an invisible WebView2 window, every request (page, iframes, fetch/XHR,
/// media) is watched, and the first playable video link is returned with the headers it needs.
/// Nothing is shown, except a Cloudflare human check when a site asks for one.
/// </summary>
public static class WebCapture
{
    private const int NoLinkMs = 60000;
    private const int KeepOpenMs = 30000;
    private static readonly Regex Playable = new(@"\.(mp4|m4v|mkv|webm|mov|flv)$", RegexOptions.IgnoreCase);
    private static readonly string[] MediaExt = { ".mp4", ".m4v", ".mov", ".mkv", ".webm", ".avi", ".mpg", ".mpeg", ".3gp", ".flv", ".m3u8", ".mpd", ".m4s", ".mp3", ".m4a" };

    private static Window? _win;
    private static WebView2? _wv;
    private static Border? _banner;
    private static Task? _init;
    private static string _hookSrc = "", _challengeJs = "";
    private static string? _hookId;

    private static int _session;
    private static TaskCompletionSource<StreamOption?>? _tcs;
    private static bool _accept, _hasManifest, _verifying, _cleanCheck;
    private static string _pageUrl = "", _allowedSite = "";
    private static DateTime _deadline;
    private static DateTime _boxSeen = DateTime.MinValue;
    private static System.Windows.Threading.DispatcherTimer? _timer;
    private static readonly HashSet<string> Seen = new();

    public static bool HasCaptureMark(string? link) => link != null && Regex.IsMatch(link, @"<\s*capture\s*>", RegexOptions.IgnoreCase);
    public static string StripCaptureMark(string? link) => Regex.Replace(link ?? "", @"<\s*capture\s*>", "", RegexOptions.IgnoreCase).Trim();

    public static bool IsMediaUrl(string raw)
    {
        if (string.IsNullOrWhiteSpace(raw) || raw.StartsWith("blob:") || raw.StartsWith("data:")) return false;
        var v = raw.ToLowerInvariant().Split('#')[0].Split('|')[0];
        var path = v.Split('?')[0];
        if (path.EndsWith(".ts")) return false;
        return MediaExt.Any(path.EndsWith) || v.Contains(".m3u8?") || v.Contains(".mpd?") ||
               (v.Contains("/manifest") && (v.Contains("dash") || v.Contains("hls")));
    }

    /// <summary>Capture <paramref name="pageUrl"/>; null when nothing playable was found. Must run on the UI thread.</summary>
    public static async Task<StreamOption?> CaptureAsync(string pageUrl, CancellationToken ct)
    {
        var url = pageUrl.Trim();
        if (!url.StartsWith("http://", StringComparison.OrdinalIgnoreCase) && !url.StartsWith("https://", StringComparison.OrdinalIgnoreCase)) url = "https://" + url;
        if (!Uri.TryCreate(url, UriKind.Absolute, out var uri)) return null;
        try { await EnsureBrowser(); }
        catch (Exception ex) { Log.Write("WebView2 not available: " + ex.Message); return null; }
        if (_wv?.CoreWebView2 == null) return null;

        Cancel();
        var my = ++_session;
        var tcs = new TaskCompletionSource<StreamOption?>();
        _tcs = tcs;
        _accept = false; _hasManifest = false; _verifying = false; _boxSeen = DateTime.MinValue;
        lock (Seen) Seen.Clear();
        _pageUrl = url;
        _allowedSite = BaseDomain(uri.Host);
        _deadline = DateTime.UtcNow.AddMilliseconds(NoLinkMs);
        await RestoreHooks();
        _wv.CoreWebView2.Navigate(url);
        StartTimer();
        using var reg = ct.Register(() => Application.Current.Dispatcher.BeginInvoke(() => { if (my == _session) Cancel(); }));
        return await tcs.Task;
    }

    /// <summary>Stop the running capture (result = null) and blank the page.</summary>
    public static void Cancel()
    {
        _session++;
        _accept = false;
        HideVerify();
        var t = _tcs; _tcs = null;
        t?.TrySetResult(null);
        try { _wv?.CoreWebView2?.Navigate("about:blank"); } catch { }
    }

    // ================= browser =================

    private static Task EnsureBrowser() => _init ??= CreateBrowser();

    private static string Asset(string name)
    {
        var p = Path.Combine(AppContext.BaseDirectory, "Assets", name);
        return File.Exists(p) ? File.ReadAllText(p) : "";
    }

    private static async Task CreateBrowser()
    {
        _hookSrc = Asset("capture_hook.js");
        _challengeJs = Asset("capture_challenge.js");

        var root = new DockPanel { Background = new SolidColorBrush(Color.FromRgb(10, 12, 18)) };
        var text = new TextBlock
        {
            Text = "Click here to verify — the video will start automatically.\nএখানে ক্লিক করে ভেরিফিকেশন করুন — এরপর ভিডিও নিজে থেকেই চালু হবে।",
            Foreground = Brushes.White, FontSize = 14, TextAlignment = TextAlignment.Center,
            TextWrapping = TextWrapping.Wrap, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(12, 0, 12, 0)
        };
        var close = new Button { Content = "✕", Width = 36, Height = 32, Foreground = Brushes.White, Background = Brushes.Transparent, BorderThickness = new Thickness(0), FontSize = 16 };
        close.Click += (_, _) => Cancel();
        var bar = new DockPanel { Margin = new Thickness(8) };
        DockPanel.SetDock(close, Dock.Right);
        bar.Children.Add(close);
        bar.Children.Add(text);
        _banner = new Border { Child = bar, Background = new SolidColorBrush(Color.FromRgb(16, 35, 63)), Padding = new Thickness(4, 6, 4, 6) };
        DockPanel.SetDock(_banner, Dock.Top);
        root.Children.Add(_banner);
        _wv = new WebView2 { DefaultBackgroundColor = System.Drawing.Color.White };
        root.Children.Add(_wv);

        // Off-screen window: the page runs normally but is never seen.
        _win = new Window
        {
            Title = "RasVibe — Verify", Width = 1280, Height = 720, Left = -32000, Top = -32000,
            WindowStyle = WindowStyle.ToolWindow, ShowInTaskbar = false, ShowActivated = false,
            ResizeMode = ResizeMode.NoResize, Content = root
        };
        _win.Closing += (_, e) => { e.Cancel = true; Cancel(); };
        _win.Show();

        var data = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "RasVibe", "WebView2");
        Directory.CreateDirectory(data);
        var opts = new CoreWebView2EnvironmentOptions(
            "--autoplay-policy=no-user-gesture-required --disable-background-timer-throttling --disable-renderer-backgrounding --disable-features=CalculateNativeWinOcclusion");
        var env = await CoreWebView2Environment.CreateAsync(null, data, opts);
        await _wv.EnsureCoreWebView2Async(env);
        var core = _wv.CoreWebView2;
        core.IsMuted = true;
        core.Settings.AreDefaultContextMenusEnabled = false;
        core.Settings.IsStatusBarEnabled = false;
        core.Settings.AreDevToolsEnabled = false;
        core.Settings.IsGeneralAutofillEnabled = false;
        core.NewWindowRequested += (_, e) => e.Handled = true; // block pop-up ads
        core.NavigationStarting += OnNavigationStarting;
        core.NavigationCompleted += (_, _) => { if (_accept) _ = Probe(); };
        core.DocumentTitleChanged += (_, _) => { if (_accept) _ = Probe(); };
        core.WebMessageReceived += (_, e) => OnFrameMessage(SafeMessage(e));
        core.FrameCreated += (_, e) =>
        {
            try { e.Frame.WebMessageReceived += (_, m) => OnFrameMessage(SafeMessage(m)); } catch { }
        };
        try { core.AddWebResourceRequestedFilter("*", CoreWebView2WebResourceContext.All, CoreWebView2WebResourceRequestSourceKinds.All); }
        catch { core.AddWebResourceRequestedFilter("*", CoreWebView2WebResourceContext.All); }
        core.WebResourceRequested += OnRequest;
        core.WebResourceResponseReceived += OnResponse;
        _hookId = await core.AddScriptToExecuteOnDocumentCreatedAsync(_hookSrc);
    }

    private static string SafeMessage(CoreWebView2WebMessageReceivedEventArgs e)
    {
        try { return e.TryGetWebMessageAsString(); } catch { return e.WebMessageAsJson; }
    }

    private static void OnNavigationStarting(object? s, CoreWebView2NavigationStartingEventArgs e)
    {
        if (!Uri.TryCreate(e.Uri, UriKind.Absolute, out var u)) return;
        if (u.Scheme != "http" && u.Scheme != "https") { if (u.Scheme != "about") e.Cancel = true; return; }
        _accept = true;
        var target = BaseDomain(u.Host);
        if (e.IsRedirected && target.Length > 0) { _allowedSite = target; return; }
        // Keep the page on the opened site: ad redirects to other sites are blocked (not during a human check).
        if (!_verifying && _allowedSite.Length > 0 && target.Length > 0 && target != _allowedSite && !e.IsUserInitiated) e.Cancel = true;
        else _pageUrl = e.Uri;
    }

    private static void OnRequest(object? s, CoreWebView2WebResourceRequestedEventArgs e)
    {
        var url = e.Request.Uri;
        if (url.Contains("challenges.cloudflare.com") || (url.Contains("/cdn-cgi/challenge-platform/") && !url.Contains("/scripts/jsd/")))
            _ = Probe();
        if (!_accept || !IsMediaUrl(url)) return;
        string? referer = null;
        try { if (e.Request.Headers.Contains("Referer")) referer = e.Request.Headers.GetHeader("Referer"); } catch { }
        Add(_session, url, string.IsNullOrEmpty(referer) ? _pageUrl : referer!, "");
    }

    /// <summary>Links without a file extension: recognised by their content type.</summary>
    private static void OnResponse(object? s, CoreWebView2WebResourceResponseReceivedEventArgs e)
    {
        if (!_accept) return;
        try
        {
            var ct = e.Response.Headers.Contains("Content-Type") ? e.Response.Headers.GetHeader("Content-Type").ToLowerInvariant() : "";
            var kind = ct.Contains("mpegurl") ? "m3u8" : ct.Contains("dash+xml") ? "mpd" : (ct.StartsWith("video/") && !ct.Contains("mp2t")) ? "video" : "";
            if (kind.Length == 0) return;
            string? referer = null;
            try { if (e.Request.Headers.Contains("Referer")) referer = e.Request.Headers.GetHeader("Referer"); } catch { }
            Add(_session, e.Request.Uri, string.IsNullOrEmpty(referer) ? _pageUrl : referer!, kind);
        }
        catch { }
    }

    private static void OnFrameMessage(string json)
    {
        if (!_accept || string.IsNullOrEmpty(json)) return;
        try
        {
            using var doc = JsonDocument.Parse(json);
            var r = doc.RootElement;
            var u = r.TryGetProperty("u", out var a) ? a.GetString() ?? "" : "";
            var k = r.TryGetProperty("k", out var b) ? b.GetString() ?? "" : "";
            var f = r.TryGetProperty("r", out var c) ? c.GetString() ?? "" : "";
            if (k.Length == 0 && !IsMediaUrl(u)) return;
            if (u.Split('?')[0].EndsWith(".ts", StringComparison.OrdinalIgnoreCase)) return;
            Add(_session, u, f.StartsWith("http") ? f : _pageUrl, k);
        }
        catch { }
    }

    private static void Add(int session, string url, string referer, string kind)
    {
        if (session != _session || _tcs == null) return;
        if (!url.StartsWith("http://", StringComparison.OrdinalIgnoreCase) && !url.StartsWith("https://", StringComparison.OrdinalIgnoreCase)) return;
        var lower = url.ToLowerInvariant();
        var path = lower.Split('#')[0].Split('?')[0];
        var manifest = kind is "m3u8" or "mpd" || path.EndsWith(".m3u8") || path.EndsWith(".mpd") || lower.Contains(".m3u8?") || lower.Contains(".mpd?");
        if (path.EndsWith(".m4s") && _hasManifest) return;
        if (manifest) _hasManifest = true;
        lock (Seen) { if (!Seen.Add(url)) return; }
        var playable = manifest || kind == "video" || Playable.IsMatch(path);
        if (!playable) return;
        Application.Current.Dispatcher.BeginInvoke(async () =>
        {
            if (session != _session || _tcs == null) return;
            var tcs = _tcs; _tcs = null;
            HideVerify();
            var opt = new StreamOption { Label = "Auto", Url = url };
            try { opt.Headers["User-Agent"] = _wv!.CoreWebView2.Settings.UserAgent; } catch { }
            if (Uri.TryCreate(referer, UriKind.Absolute, out var r))
            {
                opt.Headers["Referer"] = referer;
                if (Uri.TryCreate(url, UriKind.Absolute, out var mu) && !mu.Host.Equals(r.Host, StringComparison.OrdinalIgnoreCase))
                    opt.Headers["Origin"] = r.GetLeftPart(UriPartial.Authority);
            }
            try
            {
                var cookies = await _wv!.CoreWebView2.CookieManager.GetCookiesAsync(url);
                if (cookies.Count > 0) opt.Headers["Cookie"] = string.Join("; ", cookies.Select(c => c.Name + "=" + c.Value));
            }
            catch { }
            Log.Write($"Captured {url}");
            tcs.TrySetResult(opt);
            // Keep the muted page a little longer (some streams need it alive), then blank it.
            var my = session;
            _ = Task.Delay(KeepOpenMs).ContinueWith(_ => Application.Current.Dispatcher.BeginInvoke(() =>
            {
                if (my != _session) return;
                _accept = false;
                try { _wv?.CoreWebView2?.Navigate("about:blank"); } catch { }
            }));
        });
    }

    // ================= timer / Cloudflare check =================

    private static void StartTimer()
    {
        if (_timer == null)
        {
            _timer = new System.Windows.Threading.DispatcherTimer { Interval = TimeSpan.FromMilliseconds(700) };
            _timer.Tick += async (_, _) => await Tick();
        }
        _timer.Start();
    }

    private static async Task Tick()
    {
        if (_tcs == null) { if (!_verifying) _timer?.Stop(); return; }
        if (!_verifying && DateTime.UtcNow > _deadline)
        {
            Log.Write("Capture: nothing found on " + _pageUrl);
            Cancel();
            return;
        }
        await Probe();
    }

    private static DateTime _lastProbe = DateTime.MinValue;

    /// <summary>"page" / "box" = a Cloudflare check is waiting; "no" / "done" = none (or passed).</summary>
    private static async Task Probe()
    {
        if (_wv?.CoreWebView2 == null || _tcs == null) return;
        if ((DateTime.UtcNow - _lastProbe).TotalMilliseconds < 500) return;
        _lastProbe = DateTime.UtcNow;
        string res;
        try { res = (await _wv.CoreWebView2.ExecuteScriptAsync(_challengeJs)).Trim('"'); } catch { return; }
        var title = (_wv.CoreWebView2.DocumentTitle ?? "").ToLowerInvariant();
        var titleCheck = title.Contains("just a moment") || title.Contains("attention required") || title.Contains("checking your browser") ||
                         title.Contains("verify you are human") || title.Contains("security check");
        if (!_verifying)
        {
            if (res == "page" || titleCheck) await ShowVerify(clean: true);
            else if (res == "box")
            {
                if (_boxSeen == DateTime.MinValue) _boxSeen = DateTime.UtcNow;
                else if ((DateTime.UtcNow - _boxSeen).TotalMilliseconds > 1200) await ShowVerify(clean: false);
            }
            else _boxSeen = DateTime.MinValue;
        }
        else if ((res == "no" || res == "done") && !titleCheck)
        {
            // Passed: hide the window, put the capture scripts back and give the page a fresh 45 s.
            _verifying = false;
            HideVerify();
            _deadline = DateTime.UtcNow.AddSeconds(45);
            if (await RestoreHooks()) _wv.CoreWebView2.Navigate(_pageUrl);
        }
    }

    private static async Task ShowVerify(bool clean)
    {
        if (_win == null || _wv?.CoreWebView2 == null) return;
        _verifying = true;
        if (clean && !_cleanCheck && _hookId != null)
        {
            // Cloudflare rejects pages changed by our scripts: open the check once more without them.
            _cleanCheck = true;
            try { _wv.CoreWebView2.RemoveScriptToExecuteOnDocumentCreated(_hookId); } catch { }
            _hookId = null;
            _wv.CoreWebView2.Reload();
        }
        var owner = Application.Current.MainWindow;
        _win.Width = 560; _win.Height = 680;
        if (owner != null && owner.WindowState != WindowState.Minimized)
        {
            _win.Left = owner.Left + Math.Max(0, (owner.ActualWidth - _win.Width) / 2);
            _win.Top = owner.Top + Math.Max(0, (owner.ActualHeight - _win.Height) / 2);
        }
        else { _win.Left = (SystemParameters.WorkArea.Width - _win.Width) / 2; _win.Top = (SystemParameters.WorkArea.Height - _win.Height) / 2; }
        _win.Topmost = true;
        _win.ShowInTaskbar = true;
        _win.Activate();
        _deadline = DateTime.UtcNow.AddMinutes(5);
        await Task.CompletedTask;
    }

    private static void HideVerify()
    {
        _verifying = false;
        if (_win == null) return;
        _win.Topmost = false;
        _win.ShowInTaskbar = false;
        _win.Width = 1280; _win.Height = 720;
        _win.Left = -32000; _win.Top = -32000;
    }

    private static async Task<bool> RestoreHooks()
    {
        if (!_cleanCheck || _wv?.CoreWebView2 == null) return false;
        _cleanCheck = false;
        try { _hookId = await _wv.CoreWebView2.AddScriptToExecuteOnDocumentCreatedAsync(_hookSrc); } catch { }
        return true;
    }

    private static string BaseDomain(string? host)
    {
        var h = (host ?? "").ToLowerInvariant().Trim('.');
        if (h.Length == 0 || Regex.IsMatch(h, @"^[0-9.]+$") || h.Contains(':')) return h;
        var p = h.Split('.');
        if (p.Length <= 2) return h;
        var second = p[^2];
        var shortSecond = second is "com" or "net" or "org" or "co" or "gov" or "edu" or "ac" or "info" or "biz";
        return string.Join(".", p.TakeLast(shortSecond && p[^1].Length == 2 ? 3 : 2));
    }
}
