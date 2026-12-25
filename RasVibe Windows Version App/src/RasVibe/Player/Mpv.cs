using System.Runtime.InteropServices;
using System.Text;
using RasVibe.Services;

namespace RasVibe.Player;

/// <summary>
/// Thin libmpv wrapper (P/Invoke to libmpv-2.dll next to RasVibe.exe).
/// mpv uses FFmpeg for HLS, DASH, MP4/MKV/TS and does ClearKey (CENC) decryption itself,
/// with its own TLS and per-stream HTTP headers. Events arrive on a background thread.
/// </summary>
public sealed class Mpv : IDisposable
{
    private const string Lib = "libmpv-2.dll";

    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern IntPtr mpv_create();
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern int mpv_initialize(IntPtr h);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern void mpv_terminate_destroy(IntPtr h);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern int mpv_set_option_string(IntPtr h, byte[] name, byte[] data);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern int mpv_set_property_string(IntPtr h, byte[] name, byte[] data);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern IntPtr mpv_get_property_string(IntPtr h, byte[] name);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern void mpv_free(IntPtr p);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern int mpv_command(IntPtr h, IntPtr[] args);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern IntPtr mpv_wait_event(IntPtr h, double timeout);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern void mpv_wakeup(IntPtr h);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern int mpv_observe_property(IntPtr h, ulong id, byte[] name, int format);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern int mpv_request_log_messages(IntPtr h, byte[] level);
    [DllImport(Lib, CallingConvention = CallingConvention.Cdecl)] private static extern IntPtr mpv_error_string(int error);

    [StructLayout(LayoutKind.Sequential)]
    private struct MpvEvent { public int EventId; public int Error; public ulong ReplyUserdata; public IntPtr Data; }
    [StructLayout(LayoutKind.Sequential)]
    private struct MpvEventEndFile { public int Reason; public int Error; }
    [StructLayout(LayoutKind.Sequential)]
    private struct MpvEventProperty { public IntPtr Name; public int Format; public IntPtr Data; }
    [StructLayout(LayoutKind.Sequential)]
    private struct MpvEventLogMessage { public IntPtr Prefix; public IntPtr Level; public IntPtr Text; public int LogLevel; }

    private const int EvShutdown = 1, EvLog = 2, EvStartFile = 6, EvEndFile = 7, EvFileLoaded = 8, EvVideoReconfig = 17, EvPlaybackRestart = 21, EvPropertyChange = 22;
    private const int FmtFlag = 3, FmtDouble = 5;
    public const int EndEof = 0, EndStop = 2, EndQuit = 3, EndError = 4;

    private IntPtr _h;
    private readonly Thread _loop;
    private volatile bool _closing;

    /// <summary>File ended: (reason, error text).</summary>
    public event Action<int, string>? EndFile;
    public event Action? FileLoaded;
    /// <summary>Playback (re)started after loading or seeking: frames are coming.</summary>
    public event Action? PlaybackRestart;
    public event Action? VideoReconfig;
    public event Action<double>? TimeChanged;
    public event Action<bool>? BufferingChanged;

    /// <summary>true when libmpv-2.dll can be loaded.</summary>
    public static bool IsAvailable(out string error)
    {
        try { var h = mpv_create(); if (h != IntPtr.Zero) mpv_terminate_destroy(h); error = ""; return h != IntPtr.Zero; }
        catch (Exception ex) { error = ex.Message; return false; }
    }

    public Mpv(IntPtr windowHandle)
    {
        _h = mpv_create();
        if (_h == IntPtr.Zero) throw new InvalidOperationException("mpv_create failed");
        Opt("wid", ((long)windowHandle).ToString());
        Opt("config", "no");
        Opt("load-scripts", "no");
        Opt("ytdl", "no");
        Opt("osc", "no");
        Opt("osd-level", "1");
        Opt("idle", "yes");
        Opt("keep-open", "no");
        Opt("input-default-bindings", "no");
        Opt("input-vo-keyboard", "no");
        Opt("input-cursor", "no");
        Opt("cursor-autohide", "no");
        Opt("hwdec", "auto-safe");
        Opt("vd-lavc-dr", "yes");
        Opt("hls-bitrate", "max");
        Opt("cache", "yes");
        Opt("cache-secs", "30");
        Opt("demuxer-max-bytes", "150MiB");
        Opt("demuxer-max-back-bytes", "50MiB");
        Opt("demuxer-readahead-secs", "20");
        Opt("network-timeout", "25");
        Opt("tls-verify", "no");
        Opt("stream-lavf-o", "reconnect=1,reconnect_streamed=1,reconnect_on_network_error=1,reconnect_delay_max=6");
        Opt("user-agent", Net.BrowserUA);
        var r = mpv_initialize(_h);
        if (r < 0) throw new InvalidOperationException("mpv_initialize failed: " + ErrorText(r));
        mpv_request_log_messages(_h, Utf8("warn"));
        mpv_observe_property(_h, 1, Utf8("time-pos"), FmtDouble);
        mpv_observe_property(_h, 2, Utf8("paused-for-cache"), FmtFlag);
        _loop = new Thread(EventLoop) { IsBackground = true, Name = "mpv events" };
        _loop.Start();
    }

    // ---------------- control ----------------

    /// <summary>Load a link with its own headers and FFmpeg demuxer options (ClearKey...).</summary>
    public void Load(string url, IDictionary<string, string> headers, string lavfOptions)
    {
        if (_h == IntPtr.Zero) return;
        string? ua = null, referer = null;
        var extra = new List<string>();
        foreach (var kv in headers)
        {
            if (string.IsNullOrWhiteSpace(kv.Value)) continue;
            if (kv.Key.Equals("User-Agent", StringComparison.OrdinalIgnoreCase)) ua = kv.Value;
            else if (kv.Key.Equals("Referer", StringComparison.OrdinalIgnoreCase) || kv.Key.Equals("Referrer", StringComparison.OrdinalIgnoreCase)) referer = kv.Value;
            else extra.Add(kv.Key.Trim() + ": " + kv.Value.Trim());
        }
        Set("user-agent", ua ?? Net.BrowserUA);
        Set("referrer", referer ?? "");
        Set("http-header-fields", "");
        // "append" adds one item as it is, so commas inside a value are safe
        foreach (var h in extra) Command("change-list", "http-header-fields", "append", h);
        Set("demuxer-lavf-o", lavfOptions);
        Command("loadfile", url, "replace");
    }

    public void TogglePause() => Command("cycle", "pause");
    public void Stop() => Command("stop");

    public string? Get(string name)
    {
        if (_h == IntPtr.Zero) return null;
        var p = mpv_get_property_string(_h, Utf8(name));
        if (p == IntPtr.Zero) return null;
        try { return FromUtf8(p); } finally { mpv_free(p); }
    }

    public void Set(string name, string value)
    {
        if (_h == IntPtr.Zero) return;
        var r = mpv_set_property_string(_h, Utf8(name), Utf8(value));
        if (r < 0) Log.Write($"mpv set {name} failed: {ErrorText(r)}");
    }

    private void Opt(string name, string value)
    {
        var r = mpv_set_option_string(_h, Utf8(name), Utf8(value));
        if (r < 0) Log.Write($"mpv option {name} failed: {ErrorText(r)}");
    }

    public int Command(params string[] args)
    {
        if (_h == IntPtr.Zero) return -1;
        var ptrs = new IntPtr[args.Length + 1];
        try
        {
            for (int i = 0; i < args.Length; i++)
            {
                var b = Utf8(args[i]);
                ptrs[i] = Marshal.AllocHGlobal(b.Length);
                Marshal.Copy(b, 0, ptrs[i], b.Length);
            }
            var r = mpv_command(_h, ptrs);
            if (r < 0) Log.Write($"mpv command {args[0]} failed: {ErrorText(r)}");
            return r;
        }
        finally { foreach (var p in ptrs) if (p != IntPtr.Zero) Marshal.FreeHGlobal(p); }
    }

    // ---------------- events ----------------

    private void EventLoop()
    {
        while (!_closing)
        {
            IntPtr p;
            try { p = mpv_wait_event(_h, -1); } catch { return; }
            if (p == IntPtr.Zero) continue;
            var ev = Marshal.PtrToStructure<MpvEvent>(p);
            try
            {
                switch (ev.EventId)
                {
                    case EvShutdown: return;
                    case EvLog:
                        if (ev.Data != IntPtr.Zero)
                        {
                            var m = Marshal.PtrToStructure<MpvEventLogMessage>(ev.Data);
                            Log.Write($"mpv [{FromUtf8(m.Prefix)}] {FromUtf8(m.Text).TrimEnd()}");
                        }
                        break;
                    case EvEndFile:
                        if (ev.Data != IntPtr.Zero)
                        {
                            var e = Marshal.PtrToStructure<MpvEventEndFile>(ev.Data);
                            EndFile?.Invoke(e.Reason, e.Error < 0 ? ErrorText(e.Error) : "");
                        }
                        break;
                    case EvFileLoaded: FileLoaded?.Invoke(); break;
                    case EvPlaybackRestart: PlaybackRestart?.Invoke(); break;
                    case EvVideoReconfig: VideoReconfig?.Invoke(); break;
                    case EvPropertyChange:
                        if (ev.Data == IntPtr.Zero) break;
                        var prop = Marshal.PtrToStructure<MpvEventProperty>(ev.Data);
                        if (prop.Data == IntPtr.Zero) break;
                        if (ev.ReplyUserdata == 1 && prop.Format == FmtDouble)
                            TimeChanged?.Invoke(Marshal.PtrToStructure<double>(prop.Data));
                        else if (ev.ReplyUserdata == 2 && prop.Format == FmtFlag)
                            BufferingChanged?.Invoke(Marshal.ReadInt32(prop.Data) != 0);
                        break;
                }
            }
            catch (Exception ex) { Log.Write("mpv event error: " + ex.Message); }
        }
    }

    public void Dispose()
    {
        if (_h == IntPtr.Zero) return;
        _closing = true;
        var h = _h;
        try { mpv_wakeup(h); } catch { }
        _loop.Join(2000);
        _h = IntPtr.Zero;
        try { mpv_terminate_destroy(h); } catch (Exception ex) { Log.Write("mpv destroy: " + ex.Message); }
    }

    // ---------------- helpers ----------------

    private static byte[] Utf8(string s) => Encoding.UTF8.GetBytes(s + "\0");

    private static string FromUtf8(IntPtr p)
    {
        if (p == IntPtr.Zero) return "";
        int n = 0;
        while (Marshal.ReadByte(p, n) != 0) n++;
        var b = new byte[n];
        Marshal.Copy(p, b, 0, n);
        return Encoding.UTF8.GetString(b);
    }

    private static string ErrorText(int code)
    {
        try { return FromUtf8(mpv_error_string(code)); } catch { return code.ToString(); }
    }
}
