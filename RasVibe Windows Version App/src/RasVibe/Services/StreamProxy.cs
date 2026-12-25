using System.Collections.Concurrent;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Net.Sockets;
using System.Text;

namespace RasVibe.Services;

/// <summary>
/// Small local HTTP relay (127.0.0.1 only) between mpv and the stream server, used as a second try
/// when a server rejects mpv's own requests.
/// Through this relay every request (playlist, key, segment) goes out with Windows TLS and the
/// full header set the stream needs (User-Agent, Referer, Origin, Cookie, custom headers).
/// HLS playlists are rewritten so their segment / key / sub-playlist links also use the relay.
/// </summary>
public static class StreamProxy
{
    private static TcpListener? _listener;
    private static int _port;
    private static readonly object Gate = new();
    private static readonly ConcurrentDictionary<string, Dictionary<string, string>> Sessions = new();
    private static readonly HttpClient Http = CreateClient();

    private static HttpClient CreateClient()
    {
        var h = new SocketsHttpHandler
        {
            AutomaticDecompression = DecompressionMethods.All,
            AllowAutoRedirect = true,
            MaxAutomaticRedirections = 10,
            UseCookies = false,
            PooledConnectionLifetime = TimeSpan.FromMinutes(3),
            ConnectTimeout = TimeSpan.FromSeconds(12),
            MaxConnectionsPerServer = 16,
        };
        Net.ApplyTls(h);
        return new HttpClient(h) { Timeout = Timeout.InfiniteTimeSpan };
    }

    /// <summary>true for links the relay can carry (http/https, not DASH .mpd).</summary>
    public static bool CanRelay(string url)
    {
        if (!url.StartsWith("http://", StringComparison.OrdinalIgnoreCase) &&
            !url.StartsWith("https://", StringComparison.OrdinalIgnoreCase)) return false;
        var path = url.Split('?', '#')[0].ToLowerInvariant();
        return !path.EndsWith(".mpd");
    }

    /// <summary>Local address that plays <paramref name="url"/> with these headers.</summary>
    public static string Wrap(string url, IDictionary<string, string> headers)
    {
        Start();
        var copy = new Dictionary<string, string>(headers, StringComparer.OrdinalIgnoreCase);
        if (!copy.ContainsKey("User-Agent")) copy["User-Agent"] = Net.BrowserUA;
        var id = Guid.NewGuid().ToString("N")[..12];
        Sessions[id] = copy;
        return Link(id, url);
    }

    private static string Link(string id, string url)
    {
        var b64 = Convert.ToBase64String(Encoding.UTF8.GetBytes(url)).TrimEnd('=').Replace('+', '-').Replace('/', '_');
        // Keep the original file extension at the end so the player picks the right demuxer.
        var path = url.Split('?', '#')[0];
        var name = path[(path.LastIndexOf('/') + 1)..];
        var dot = name.LastIndexOf('.');
        var ext = dot >= 0 ? name[dot..].ToLowerInvariant() : "";
        if (ext.Length > 6 || ext.Any(c => !char.IsLetterOrDigit(c) && c != '.')) ext = "";
        return $"http://127.0.0.1:{_port}/s/{id}/{b64}/v{ext}";
    }

    private static string Decode(string b64)
    {
        var s = b64.Replace('-', '+').Replace('_', '/');
        s = s.PadRight(s.Length + (4 - s.Length % 4) % 4, '=');
        return Encoding.UTF8.GetString(Convert.FromBase64String(s));
    }

    private static void Start()
    {
        lock (Gate)
        {
            if (_listener != null) return;
            var l = new TcpListener(IPAddress.Loopback, 0);
            l.Start(256);
            _port = ((IPEndPoint)l.LocalEndpoint).Port;
            _listener = l;
            Log.Write($"Stream relay on 127.0.0.1:{_port}");
            _ = Task.Run(AcceptLoop);
        }
    }

    private static async Task AcceptLoop()
    {
        while (true)
        {
            TcpClient c;
            try { c = await _listener!.AcceptTcpClientAsync().ConfigureAwait(false); }
            catch (Exception ex) { Log.Write("Relay stopped: " + ex.Message); return; }
            _ = Task.Run(() => Serve(c));
        }
    }

    private static async Task Serve(TcpClient client)
    {
        using var _ = client;
        client.NoDelay = true;
        var net = client.GetStream();
        try
        {
            // ---- read request head ----
            var head = new StringBuilder();
            var buf = new byte[1];
            while (head.Length < 16384)
            {
                var n = await net.ReadAsync(buf.AsMemory(0, 1)).ConfigureAwait(false);
                if (n <= 0) return;
                head.Append((char)buf[0]);
                if (head.Length >= 4 && head[^1] == '\n' && head.ToString().EndsWith("\r\n\r\n")) break;
            }
            var lines = head.ToString().Split("\r\n");
            var first = lines[0].Split(' ');
            if (first.Length < 2) return;
            var method = first[0].ToUpperInvariant();
            string? range = null;
            foreach (var ln in lines.Skip(1))
                if (ln.StartsWith("Range:", StringComparison.OrdinalIgnoreCase)) range = ln[6..].Trim();

            var parts = first[1].Split('/', StringSplitOptions.RemoveEmptyEntries);
            if (parts.Length < 3 || parts[0] != "s" || !Sessions.TryGetValue(parts[1], out var headers))
            {
                await WriteHead(net, 404, "Not Found", "text/plain", 0, null).ConfigureAwait(false);
                return;
            }
            var target = Decode(parts[2]);

            using var req = new HttpRequestMessage(method == "HEAD" ? HttpMethod.Head : HttpMethod.Get, target);
            foreach (var h in headers) req.Headers.TryAddWithoutValidation(h.Key, h.Value);
            if (range != null) req.Headers.TryAddWithoutValidation("Range", range);
            using var cts = new CancellationTokenSource(TimeSpan.FromSeconds(30));
            using var resp = await Http.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, cts.Token).ConfigureAwait(false);
            var finalUri = resp.RequestMessage?.RequestUri ?? new Uri(target);
            var ctype = resp.Content.Headers.ContentType?.ToString() ?? "";
            var lowerPath = finalUri.AbsolutePath.ToLowerInvariant();
            var looksPlaylist = ctype.Contains("mpegurl", StringComparison.OrdinalIgnoreCase) || lowerPath.EndsWith(".m3u8") || lowerPath.EndsWith(".m3u");
            var len = resp.Content.Headers.ContentLength;

            // Unknown small text bodies may still be a playlist (#EXTM3U)
            if (!looksPlaylist && resp.IsSuccessStatusCode && len is > 0 and < 2_000_000 &&
                (ctype.StartsWith("text/", StringComparison.OrdinalIgnoreCase) || ctype.Length == 0 ||
                 ctype.Contains("octet-stream", StringComparison.OrdinalIgnoreCase)) && !lowerPath.EndsWith(".ts") && !lowerPath.EndsWith(".mp4"))
            {
                var bytes = await resp.Content.ReadAsByteArrayAsync().ConfigureAwait(false);
                var text = Encoding.UTF8.GetString(bytes);
                if (text.TrimStart('\uFEFF', ' ', '\r', '\n').StartsWith("#EXTM3U"))
                    await WritePlaylist(net, parts[1], finalUri, text, method).ConfigureAwait(false);
                else
                {
                    await WriteHead(net, (int)resp.StatusCode, resp.ReasonPhrase, ctype, bytes.Length, null).ConfigureAwait(false);
                    if (method != "HEAD") await net.WriteAsync(bytes).ConfigureAwait(false);
                }
                return;
            }

            if (looksPlaylist && resp.IsSuccessStatusCode)
            {
                var text = await resp.Content.ReadAsStringAsync().ConfigureAwait(false);
                await WritePlaylist(net, parts[1], finalUri, text, method).ConfigureAwait(false);
                return;
            }

            var extra = new StringBuilder();
            if (resp.Content.Headers.ContentRange != null) extra.Append("Content-Range: ").Append(resp.Content.Headers.ContentRange).Append("\r\n");
            if (resp.Headers.AcceptRanges.Count > 0) extra.Append("Accept-Ranges: ").Append(string.Join(",", resp.Headers.AcceptRanges)).Append("\r\n");
            await WriteHead(net, (int)resp.StatusCode, resp.ReasonPhrase, ctype, len, extra.ToString()).ConfigureAwait(false);
            if (method != "HEAD")
            {
                await using var body = await resp.Content.ReadAsStreamAsync().ConfigureAwait(false);
                await body.CopyToAsync(net, 64 * 1024).ConfigureAwait(false);
            }
        }
        catch (IOException) { }
        catch (OperationCanceledException) { }
        catch (Exception ex)
        {
            Log.Write("Relay error: " + ex.Message);
            try { await WriteHead(net, 502, "Bad Gateway", "text/plain", 0, null).ConfigureAwait(false); } catch { }
        }
    }

    private static async Task WritePlaylist(NetworkStream net, string id, Uri baseUri, string text, string method)
    {
        var sb = new StringBuilder(text.Length + 1024);
        foreach (var raw in text.Replace("\r\n", "\n").Split('\n'))
        {
            var line = raw.TrimEnd('\r');
            var t = line.Trim();
            if (t.Length == 0) { sb.Append('\n'); continue; }
            if (t.StartsWith('#'))
            {
                sb.Append(RewriteUriAttrs(id, baseUri, line)).Append('\n');
                continue;
            }
            sb.Append(Abs(id, baseUri, t)).Append('\n');
        }
        var bytes = Encoding.UTF8.GetBytes(sb.ToString());
        await WriteHead(net, 200, "OK", "application/vnd.apple.mpegurl", bytes.Length, null).ConfigureAwait(false);
        if (method != "HEAD") await net.WriteAsync(bytes).ConfigureAwait(false);
    }

    private static string RewriteUriAttrs(string id, Uri baseUri, string line)
    {
        const string key = "URI=\"";
        var i = line.IndexOf(key, StringComparison.OrdinalIgnoreCase);
        if (i < 0) return line;
        var sb = new StringBuilder();
        var pos = 0;
        while (i >= 0)
        {
            var start = i + key.Length;
            var end = line.IndexOf('"', start);
            if (end < 0) break;
            sb.Append(line, pos, start - pos);
            var uri = line[start..end];
            sb.Append(uri.StartsWith("data:", StringComparison.OrdinalIgnoreCase) || uri.StartsWith("skd:", StringComparison.OrdinalIgnoreCase) ? uri : Abs(id, baseUri, uri));
            pos = end;
            i = line.IndexOf(key, end, StringComparison.OrdinalIgnoreCase);
        }
        sb.Append(line, pos, line.Length - pos);
        return sb.ToString();
    }

    private static string Abs(string id, Uri baseUri, string reference)
    {
        if (!Uri.TryCreate(baseUri, reference, out var u)) return reference;
        if (u.Scheme != Uri.UriSchemeHttp && u.Scheme != Uri.UriSchemeHttps) return u.ToString();
        return Link(id, u.ToString());
    }

    private static async Task WriteHead(NetworkStream net, int code, string? reason, string ctype, long? len, string? extra)
    {
        var sb = new StringBuilder();
        sb.Append("HTTP/1.1 ").Append(code).Append(' ').Append(string.IsNullOrEmpty(reason) ? "OK" : reason).Append("\r\n");
        if (ctype.Length > 0) sb.Append("Content-Type: ").Append(ctype).Append("\r\n");
        if (len.HasValue) sb.Append("Content-Length: ").Append(len.Value).Append("\r\n");
        if (extra != null) sb.Append(extra);
        sb.Append("Cache-Control: no-cache\r\nConnection: close\r\n\r\n");
        var b = Encoding.ASCII.GetBytes(sb.ToString());
        await net.WriteAsync(b).ConfigureAwait(false);
    }
}
