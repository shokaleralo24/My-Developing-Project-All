using System.Net;
using System.Net.Http;

namespace RasVibe.Services;

/// <summary>Shared HttpClient. Normal TLS validation is kept on.</summary>
public static class Net
{
    public const string BrowserUA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";

    public static readonly HttpClient Http = Create();

    private static HttpClient Create()
    {
        var handler = new SocketsHttpHandler
        {
            AutomaticDecompression = DecompressionMethods.All,
            AllowAutoRedirect = true,
            PooledConnectionLifetime = TimeSpan.FromMinutes(5),
            ConnectTimeout = TimeSpan.FromSeconds(10),
        };
        ApplyTls(handler);
        var c = new HttpClient(handler) { Timeout = TimeSpan.FromSeconds(25) };
        c.DefaultRequestHeaders.UserAgent.ParseAdd(BrowserUA);
        return c;
    }

    /// <summary>Windows 7/8 only use TLS 1.0 unless TLS 1.2 is asked for by name.</summary>
    public static bool IsOldWindows => Environment.OSVersion.Version < new Version(10, 0);

    public static void ApplyTls(SocketsHttpHandler h)
    {
        if (IsOldWindows)
            h.SslOptions.EnabledSslProtocols =
#pragma warning disable SYSLIB0039
                System.Security.Authentication.SslProtocols.Tls12 | System.Security.Authentication.SslProtocols.Tls11 | System.Security.Authentication.SslProtocols.Tls;
#pragma warning restore SYSLIB0039
    }

    public static void EnableModernTls()
    {
        if (!IsOldWindows) return;
        try { ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12 | SecurityProtocolType.Tls11; } catch { }
        Log.Write($"Windows {Environment.OSVersion.Version}: TLS 1.2 enabled");
    }

    /// <summary>GET text, bypassing CDN caches with a cache-busting query.</summary>
    public static async Task<string> GetStringAsync(string url, IDictionary<string, string>? headers = null,
        bool bustCache = true, CancellationToken ct = default)
    {
        var u = url;
        if (bustCache && (u.Contains("githubusercontent.com") || u.Contains("firebaseio.com")))
            u += (u.Contains('?') ? "&" : "?") + "_t=" + DateTimeOffset.UtcNow.ToUnixTimeSeconds();
        using var req = new HttpRequestMessage(HttpMethod.Get, u);
        req.Headers.CacheControl = new System.Net.Http.Headers.CacheControlHeaderValue { NoCache = true };
        if (headers != null)
            foreach (var h in headers)
                req.Headers.TryAddWithoutValidation(h.Key, h.Value);
        using var resp = await Http.SendAsync(req, ct).ConfigureAwait(false);
        resp.EnsureSuccessStatusCode();
        return await resp.Content.ReadAsStringAsync(ct).ConfigureAwait(false);
    }
}
