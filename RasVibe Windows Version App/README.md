# RasVibe Windows (Native)

Native Windows app (C# .NET 8 WPF + LibVLC). No HTML page: the design of the RasVibe Home UI is rebuilt in XAML.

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
GitHub Actions (`Build Windows EXE`) builds on every push; download the `RasVibe-Windows-x64` artifact and run `RasVibe.exe`.

Local: `dotnet publish src/RasVibe/RasVibe.csproj -c Release -r win-x64 --self-contained true -o publish`

Log file: `%APPDATA%\RasVibe\rasvibe.log`
