# RasVibe Windows (Native)

Native Windows app (C# .NET 6 WPF + **mpv/libmpv** player). No HTML page: the design of the RasVibe Home UI is rebuilt in XAML.

Runs on **Windows 7 SP1, 8, 8.1, 10 and 11**, 32-bit and 64-bit. One Setup .exe picks the right build:

| PC | App | Video engine |
| --- | --- | --- |
| 64-bit Windows 10 (1607+) / 11 | x64 | current libmpv |
| 64-bit Windows 7 / 8 / 8.1 | x64 | Windows 7 libmpv (2023-09-17, last that runs there) |
| 32-bit Windows | x86 | Windows 7 libmpv (32-bit) |

Windows 7 needs SP1 with its normal updates (KB2533623). The hidden `<Capture>` browser needs the WebView2 Runtime
(on Windows 7 the last version is 109); without it the app falls back to reading the page text.

## Player (mpv)
- HLS (.m3u8), DASH (.mpd), MP4/MKV/TS/WEBM, live and VOD
- ClearKey DRM: `#KODIPROP:inputstream.adaptive.license_key=KID:KEY` (several `KID:KEY` with commas, or JSON keys)
  and `url|drmScheme=clearkey&drmLicense=KID:KEY` — mpv decrypts it itself. Widevine/PlayReady are not possible on Windows.
- Headers per stream: `#EXTVLCOPT` (user-agent, referrer, origin, cookie), `#EXTHTTP {json}`, `#KODIPROP ...stream_headers`,
  and `url|User-Agent=..&Referer=..|Cookie=..|Origin=..` (same rules as the mobile app)
- Order per server: mpv direct -> mpv through the local relay (HLS) -> next server; stall watchdog reconnects

## Data comes from Firebase
`https://rasvibe-76ab2-default-rtdb.firebaseio.com/`

| Firebase node | Used for |
| --- | --- |
| `App Data/Category/*` | Category cards (Link, Logo, Order) |
| `App Data/Auto Live Event/*` | Auto Live Event cards |
| `App Data/Live TV Channels/*` | Live TV slider |
| `App Data/My Live Event/Link N` | Match lists (all links merged, failing ones skipped) |
| `App Data/Movie List/Link N` | Movie lists (merged, duplicates removed) |
| `All App Version/RasVibe Windows Version` | Version + download link |
| `Social media/*` | Social links |

Add or remove categories, channels, events or `Link N` keys in Firebase — no new build needed.

## Build
GitHub Actions (`Build RasVibe Windows`, `.github/workflows/build-windows.yml`) builds x64 + x86, downloads libmpv and makes `RasVibe-Windows-Setup.exe`.

Local: `dotnet publish src/RasVibe/RasVibe.csproj -c Release -r win-x64 --self-contained true -o publish/x64`, then put `libmpv-2.dll` (from shinchiro mpv-dev) next to `RasVibe.exe`.

Log file: `%APPDATA%\RasVibe\rasvibe.log`
