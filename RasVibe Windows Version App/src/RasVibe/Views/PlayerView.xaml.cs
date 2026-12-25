using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using RasVibe.Models;
using RasVibe.Player;
using RasVibe.Services;

namespace RasVibe.Views;

/// <summary>
/// mpv player (FFmpeg): HLS, DASH, MP4/MKV/TS, ClearKey DRM and per-stream headers
/// (User-Agent, Referer, Origin, Cookie, custom). Order for each server: mpv direct →
/// mpv through the local relay (HLS) → next server. A stall watchdog reconnects instead of a frozen picture.
/// </summary>
public partial class PlayerView : UserControl, IDisposable
{
    private Mpv? _mpv;
    private readonly List<StreamOption> _streams;
    private readonly System.Windows.Threading.DispatcherTimer _watchdog;
    private int _index = -1;
    private double _lastTime = -1, _curTime;
    private int _stallTicks, _bufferTicks;
    private bool _buffering, _full, _disposed, _started;
    private CancellationTokenSource _cts = new();
    private bool _relayTried, _usingRelay, _reconnected;
    private StreamOption? _captured;
    private int _capturedFor = -1;
    private int _loadGen;

    public PlayerView(string title, List<StreamOption> streams)
    {
        InitializeComponent();
        _streams = streams;
        foreach (var st in _streams)
        {
            // Any link ending with <Capture> (also from playlists / single channels) goes to the hidden browser
            if (WebCapture.HasCaptureMark(st.Url)) { st.Url = WebCapture.StripCaptureMark(st.Url); st.NeedsCapture = true; }
            // "url|Referer=..&drmLicense=.." written directly in Firebase
            if (st.Url.Contains('|')) st.Url = StreamLinkParser.ApplyPipeHeaders(st.Url, st);
        }
        TitleText.Text = title;

        _watchdog = new System.Windows.Threading.DispatcherTimer { Interval = TimeSpan.FromSeconds(2) };
        _watchdog.Tick += (_, _) => CheckStall();

        ServerList.ItemsSource = _streams;
        if (_streams.Count <= 1) SideCol.Width = new GridLength(0);
        Loaded += OnLoaded;
        KeyDown += OnKey;
    }

    private void OnLoaded(object sender, RoutedEventArgs e)
    {
        Focusable = true; Focus();
        if (_mpv == null && !_disposed)
        {
            try
            {
                _mpv = new Mpv(Video.VideoHandle);
                _mpv.PlaybackRestart += () => Ui(OnPlaying);
                _mpv.VideoReconfig += () => Ui(OnPlaying);
                _mpv.EndFile += (reason, err) => Ui(() => OnEndFile(reason, err));
                _mpv.TimeChanged += t => _curTime = t;
                _mpv.BufferingChanged += b => _buffering = b;
            }
            catch (Exception ex)
            {
                Log.Write("mpv could not start: " + ex);
                StatusText.Text = "Video player could not start. Please reinstall RasVibe.";
                return;
            }
        }
        if (_streams.Count > 0 && ServerList.SelectedIndex < 0) ServerList.SelectedIndex = 0;
    }

    private void Ui(Action a)
    {
        if (_disposed) return;
        try { Dispatcher.BeginInvoke(a); } catch { }
    }

    private async Task PlayAsync(int index, bool keepMode = false)
    {
        if (_mpv == null || _disposed) return;
        _cts.Cancel(); _cts = new CancellationTokenSource();
        var ct = _cts.Token;
        if (index != _index || !keepMode) { _relayTried = false; _usingRelay = false; _reconnected = false; }
        if (index != _index) { _captured = null; _capturedFor = -1; }
        _index = index; _lastTime = -1; _stallTicks = 0; _bufferTicks = 0; _started = false;
        var gen = ++_loadGen;
        var s = _streams[index];
        Video.Visibility = Visibility.Hidden;
        CaptureCard.Visibility = Visibility.Collapsed;
        StatusText.Text = $"Loading {s.Label}...";

        var target = s;
        if (s.NeedsCapture)
        {
            if (_captured != null && _capturedFor == index) target = _captured;
            else
            {
                // Hidden browser finds the real video; only the "Please wait, finding link..." card is shown
                StatusText.Text = "";
                CaptureCard.Visibility = Visibility.Visible;
                _mpv.Stop();
                var found = await WebCapture.CaptureAsync(s.Url, ct);
                if (ct.IsCancellationRequested || _disposed) return;
                found ??= await CaptureResolver.ResolveAsync(s, ct); // old page-text search as a fallback
                if (ct.IsCancellationRequested || _disposed) return;
                if (found == null || found.NeedsCapture || found.Url == s.Url)
                {
                    CaptureCard.Visibility = Visibility.Collapsed;
                    NextServer("Capture found nothing");
                    return;
                }
                foreach (var h in s.Headers) if (!found.Headers.ContainsKey(h.Key)) found.Headers[h.Key] = h.Value;
                found.LicenseType ??= s.LicenseType;
                found.LicenseKey ??= s.LicenseKey;
                _captured = found; _capturedFor = index;
                target = found;
                CaptureCard.Visibility = Visibility.Collapsed;
                StatusText.Text = $"Loading {s.Label}...";
            }
        }
        if (gen != _loadGen) return;

        var headers = new Dictionary<string, string>(target.Headers, StringComparer.OrdinalIgnoreCase);
        if (!headers.ContainsKey("User-Agent")) headers["User-Agent"] = Net.BrowserUA;
        var lavf = ClearKey.LavfOptions(target);
        if (target.LicenseType != null && lavf.Length == 0)
            Log.Write($"DRM {target.LicenseType} on {target.Url}: no ClearKey keys, trying without decryption");

        // Relay (2nd try): every request goes out with Windows TLS and the full header set
        var url = _usingRelay ? StreamProxy.Wrap(target.Url, headers) : target.Url;
        Log.Write($"Play [{s.Label}] {(_usingRelay ? "relay" : "direct")} {target.Url}");
        _mpv.Load(url, headers, lavf);
        _watchdog.Start();
    }

    private void OnPlaying()
    {
        if (_disposed) return;
        _started = true;
        StatusText.Text = "";
        CaptureCard.Visibility = Visibility.Collapsed;
        Video.Visibility = Visibility.Visible;
    }

    private void OnEndFile(int reason, string error)
    {
        if (_disposed || _index < 0) return;
        if (reason == Mpv.EndStop || reason == Mpv.EndQuit) return; // replaced by us
        if (reason == Mpv.EndError) { OnStreamError("Stream error " + error); return; }
        // EOF: a live stream that ends at once is broken; a movie that played through is finished
        if (!_started || _curTime < 5) OnStreamError("Stream ended");
        else { _watchdog.Stop(); Video.Visibility = Visibility.Hidden; StatusText.Text = "Finished."; }
    }

    /// <summary>Error: first try the same server through the relay, then the next server.</summary>
    private void OnStreamError(string why)
    {
        if (_disposed) return;
        var s = _capturedFor == _index && _captured != null ? _captured : _streams.ElementAtOrDefault(_index);
        if (s != null && !_relayTried && StreamProxy.CanRelay(s.Url) && ClearKey.LavfOptions(s).Length == 0)
        {
            Log.Write($"{why} direct, trying relay");
            _relayTried = true; _usingRelay = true;
            _ = PlayAsync(_index, keepMode: true);
            return;
        }
        NextServer(why);
    }

    /// <summary>Picture not moving for ~14 s (or buffering for ~30 s): reconnect once, then next server.</summary>
    private void CheckStall()
    {
        if (_mpv == null || !_started) return;
        var paused = _mpv.Get("pause") == "yes";
        if (paused) { _stallTicks = 0; _bufferTicks = 0; return; }
        if (_buffering) _bufferTicks++; else _bufferTicks = 0;
        var t = _curTime;
        if (Math.Abs(t - _lastTime) < 0.01) _stallTicks++; else _stallTicks = 0;
        _lastTime = t;
        if (_stallTicks >= 7 || _bufferTicks >= 15)
        {
            _stallTicks = 0; _bufferTicks = 0;
            if (!_reconnected) { Log.Write("Stall, reconnecting"); _reconnected = true; _ = PlayAsync(_index, keepMode: true); }
            else OnStreamError("Stalled");
        }
    }

    private void NextServer(string why)
    {
        Log.Write($"{why}: {_streams.ElementAtOrDefault(_index)?.Url}");
        CaptureCard.Visibility = Visibility.Collapsed;
        Video.Visibility = Visibility.Hidden;
        if (_index + 1 < _streams.Count) ServerList.SelectedIndex = _index + 1;
        else { _watchdog.Stop(); _mpv?.Stop(); StatusText.Text = "This stream is not working right now. Try another server."; }
    }

    private async void Server_Changed(object sender, SelectionChangedEventArgs e)
    {
        if (ServerList.SelectedIndex >= 0) await PlayAsync(ServerList.SelectedIndex);
    }

    private void OnKey(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Space) { _mpv?.TogglePause(); e.Handled = true; }
        else if (e.Key == Key.F) { Full_Click(this, new RoutedEventArgs()); e.Handled = true; }
        else if (e.Key == Key.Escape && _full) { Full_Click(this, new RoutedEventArgs()); e.Handled = true; }
    }

    private void Video_MouseDown(object sender, MouseButtonEventArgs e)
    {
        Focus();
        if (e.ClickCount == 2) Full_Click(this, new RoutedEventArgs());
    }

    private void PlayPause_Click(object sender, RoutedEventArgs e) { _mpv?.TogglePause(); Focus(); }
    private async void Retry_Click(object sender, RoutedEventArgs e) { if (_streams.Count > 0) await PlayAsync(Math.Max(0, _index)); }
    private void Full_Click(object sender, RoutedEventArgs e)
    {
        _full = !_full;
        SideCol.Width = _full || _streams.Count <= 1 ? new GridLength(0) : new GridLength(260);
        MainWindow.Instance.SetFullScreen(_full);
        Focus();
    }

    public void Dispose()
    {
        if (_disposed) return;
        _disposed = true;
        _cts.Cancel();
        _watchdog.Stop();
        if (_full) MainWindow.Instance.SetFullScreen(false);
        var m = _mpv; _mpv = null;
        if (m != null) Task.Run(() => { try { m.Stop(); } catch { } m.Dispose(); });
    }
}
