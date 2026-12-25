using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using LibVLCSharp.Shared;
using RasVibe.Models;
using RasVibe.Services;

namespace RasVibe.Views;

/// <summary>
/// LibVLC player: per-stream headers, larger network buffer, automatic fallback to the
/// next server on error, and a stall watchdog that reconnects instead of a black screen.
/// </summary>
public partial class PlayerView : UserControl, IDisposable
{
    private static LibVLC? _vlc;
    private readonly MediaPlayer _player;
    private readonly List<StreamOption> _streams;
    private readonly System.Windows.Threading.DispatcherTimer _watchdog;
    private int _index;
    private long _lastTime = -1;
    private int _stallTicks;
    private bool _full, _disposed;
    private CancellationTokenSource _cts = new();

    public PlayerView(string title, List<StreamOption> streams)
    {
        InitializeComponent();
        _streams = streams;
        TitleText.Text = title;
        _vlc ??= new LibVLC("--no-video-title-show", "--network-caching=3000", "--adaptive-logic=highest");
        _player = new MediaPlayer(_vlc) { EnableHardwareDecoding = true };
        Video.MediaPlayer = _player;
        _player.EncounteredError += (_, _) => Dispatcher.BeginInvoke(() => NextServer("Stream error"));
        _player.EndReached += (_, _) => Dispatcher.BeginInvoke(() => { if (_player.Length <= 0) NextServer("Stream ended"); });
        _player.Playing += (_, _) => Dispatcher.BeginInvoke(() => StatusText.Text = "");

        _watchdog = new System.Windows.Threading.DispatcherTimer { Interval = TimeSpan.FromSeconds(2) };
        _watchdog.Tick += (_, _) => CheckStall();

        ServerList.ItemsSource = _streams;
        if (_streams.Count <= 1) SideCol.Width = new GridLength(0);
        Loaded += (_, _) => { Focusable = true; Focus(); if (_streams.Count > 0) ServerList.SelectedIndex = 0; };
        KeyDown += OnKey;
    }

    private async Task PlayAsync(int index)
    {
        _cts.Cancel(); _cts = new CancellationTokenSource();
        var ct = _cts.Token;
        _index = index; _lastTime = -1; _stallTicks = 0;
        var s = _streams[index];
        StatusText.Text = $"Loading {s.Label}...";

        if (s.LicenseType != null)
            Log.Write($"DRM stream ({s.LicenseType}) on {s.Url}: LibVLC cannot decrypt this; needs a DRM-capable player.");

        var target = s;
        if (s.NeedsCapture)
        {
            StatusText.Text = "Finding stream...";
            target = await CaptureResolver.ResolveAsync(s, ct) ?? s;
            if (ct.IsCancellationRequested) return;
        }

        var media = new Media(_vlc!, new Uri(target.Url));
        if (target.Headers.TryGetValue("User-Agent", out var ua)) media.AddOption(":http-user-agent=" + ua);
        else media.AddOption(":http-user-agent=" + Net.BrowserUA);
        if (target.Headers.TryGetValue("Referer", out var re)) media.AddOption(":http-referrer=" + re);
        foreach (var o in target.VlcOptions) media.AddOption(o);
        media.AddOption(":network-caching=3000");
        _player.Play(media);
        media.Dispose();
        _watchdog.Start();
    }

    /// <summary>Video time not moving for ~12s while "playing" = stalled: reconnect once, then next server.</summary>
    private void CheckStall()
    {
        if (!_player.IsPlaying) return;
        var t = _player.Time;
        if (t == _lastTime) _stallTicks++; else _stallTicks = 0;
        _lastTime = t;
        if (_stallTicks == 6) { Log.Write("Stall, reconnecting"); _ = PlayAsync(_index); }
    }

    private void NextServer(string why)
    {
        Log.Write($"{why}: {_streams.ElementAtOrDefault(_index)?.Url}");
        if (_index + 1 < _streams.Count) ServerList.SelectedIndex = _index + 1;
        else { _watchdog.Stop(); StatusText.Text = "This stream is not working right now. Try another server."; }
    }

    private async void Server_Changed(object sender, SelectionChangedEventArgs e)
    {
        if (ServerList.SelectedIndex >= 0) await PlayAsync(ServerList.SelectedIndex);
    }

    private void OnKey(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Space) { _player.Pause(); e.Handled = true; }
        else if (e.Key == Key.F) { Full_Click(this, new RoutedEventArgs()); e.Handled = true; }
        else if (e.Key == Key.Escape && _full) { Full_Click(this, new RoutedEventArgs()); e.Handled = true; }
    }

    private void PlayPause_Click(object sender, RoutedEventArgs e) => _player.Pause();
    private async void Retry_Click(object sender, RoutedEventArgs e) { if (_streams.Count > 0) await PlayAsync(_index); }
    private void Full_Click(object sender, RoutedEventArgs e)
    {
        _full = !_full;
        SideCol.Width = _full || _streams.Count <= 1 ? new GridLength(0) : new GridLength(260);
        MainWindow.Instance.SetFullScreen(_full);
    }

    public void Dispose()
    {
        if (_disposed) return;
        _disposed = true;
        _cts.Cancel();
        _watchdog.Stop();
        if (_full) MainWindow.Instance.SetFullScreen(false);
        var p = _player;
        Video.MediaPlayer = null;
        Task.Run(() => { p.Stop(); p.Dispose(); });
    }
}
