using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Threading;
using RasVibe.Controls;
using RasVibe.Models;
using RasVibe.Services;

namespace RasVibe.Views;

/// <summary>
/// Native copy of "RasVibe Home UI": My Live Events, Popular Live Events (Auto), Categories,
/// Live TV Channels and Popular Collection. Every list comes from Firebase, so adding or
/// removing items there changes the app without a new build.
/// </summary>
public partial class HomeView : UserControl
{
    private const int MoviePage = 60;
    private static readonly string[] LiveCats = { "All", "Live", "Upcoming", "Recent", "Hot Matches" };

    public static AppConfig? Config { get; private set; }
    /// <summary>Raised once the first content is on screen (closes the splash).</summary>
    public event EventHandler? FirstShown;

    private List<Movie> _movies = new();
    private List<Match> _matches = new();
    private List<LiveEventItem> _events = new();
    private List<SourceItem> _channels = new();
    private List<SourceItem> _categories = new();
    private int _shown;
    private bool _firstShownRaised;
    private string _liveCat = "All", _lfeCat = "All", _query = "";
    private readonly DispatcherTimer _tick = new() { Interval = TimeSpan.FromSeconds(1) };
    private int _tickCount;
    private int _loadId;

    public HomeView()
    {
        InitializeComponent();
        LiveHeader.Toggled += (_, _) => SetGrid(LiveHeader, LiveScroller, MatchesList);
        LfeHeader.Toggled += (_, _) => SetGrid(LfeHeader, LfeScroller, EventsList);
        CatHeader.Toggled += (_, _) => SetGrid(CatHeader, CatScroller, CategoriesList);
        LtvHeader.Toggled += (_, _) => SetGrid(LtvHeader, LtvScroller, ChannelsList);
        _tick.Tick += (_, _) => OnTick();
        SizeChanged += (_, _) => UpdateMovieColumns();
        Loaded += async (_, _) => { if (Config == null) await LoadAsync(); };
    }

    public async void Reload() => await LoadAsync(force: true);

    // ------------------------------------------------------------------ loading
    private async Task LoadAsync(bool force = false)
    {
        var id = ++_loadId;
        if (force) { Loading.Visibility = Visibility.Visible; LoadingText.Text = ""; }
        try
        {
            var cfg = await FirebaseService.LoadAsync();
            if (id != _loadId) return;
            Config = cfg;
            _categories = cfg.Categories;
            _channels = cfg.LiveTvChannels;
            CategoriesList.ItemsSource = _categories;
            ApplyChannelFilter();
            Loading.Visibility = Visibility.Collapsed;
            RaiseFirstShown();

            var matchesTask = ContentService.LoadMatchesAsync(cfg.MatchUrls);
            var moviesTask = ContentService.LoadMoviesAsync(cfg.MovieUrls);
            var eventsTask = LoadLiveEventsAsync(cfg.AutoLiveEvents);

            _matches = await matchesTask;
            if (id != _loadId) return;
            RenderLive();
            _tick.Start();

            _movies = await moviesTask;
            if (id != _loadId) return;
            MoviesLoading.Visibility = Visibility.Collapsed;
            _shown = 0;
            ShowMovies();

            _events = await eventsTask;
            if (id != _loadId) return;
            RenderLfe();
        }
        catch (Exception ex)
        {
            Log.Write("Home load failed: " + ex);
            Loading.Visibility = Visibility.Visible;
            LoadingText.Text = "লোড করা যায়নি। আবার চেষ্টা করতে F5 চাপুন।";
            RaiseFirstShown();
        }
    }

    private void RaiseFirstShown()
    {
        if (_firstShownRaised) return;
        _firstShownRaised = true;
        FirstShown?.Invoke(this, EventArgs.Empty);
    }

    /// <summary>Every "Auto Live Event" source playlist; its logo becomes the small corner icon.</summary>
    private static async Task<List<LiveEventItem>> LoadLiveEventsAsync(List<SourceItem> sources)
    {
        var tasks = sources.Select(async s =>
        {
            try
            {
                var list = await ContentService.LoadPlaylistAsync(s.Link);
                return list.Select(ch => new LiveEventItem
                {
                    Name = ch.Name, Logo = ch.Logo, Group = string.IsNullOrWhiteSpace(ch.Group) ? s.Name : ch.Group.Trim(),
                    Source = s.Name, SiteIcon = s.Logo, Stream = ch.Stream,
                }).ToList();
            }
            catch (Exception ex) { Log.Write($"Live event source failed {s.Name}: {ex.Message}"); return new List<LiveEventItem>(); }
        });
        return (await Task.WhenAll(tasks)).SelectMany(x => x).ToList();
    }

    // ------------------------------------------------------------ My Live Events
    private void RenderLive()
    {
        var now = DateTimeOffset.Now;
        var valid = _matches.Where(m => !m.IsExpiredAt(now)).ToList();
        foreach (var m in valid) m.Tick(now);

        var counts = LiveCats.ToDictionary(c => c, _ => 0);
        foreach (var m in valid)
        {
            counts["All"]++;
            var st = m.StateAt(now);
            counts[st == 0 ? "Live" : st == 1 ? "Upcoming" : "Recent"]++;
            if (m.IsHot) counts["Hot Matches"]++;
        }
        BuildChips(LiveChips, LiveCats.Select(c => (c, $"{c} ({counts[c]})")), _liveCat, k => { _liveCat = k; RenderLive(); });

        IEnumerable<Match> shown = _liveCat switch
        {
            "Live" => valid.Where(m => m.StateAt(now) == 0),
            "Upcoming" => valid.Where(m => m.StateAt(now) == 1),
            "Recent" => valid.Where(m => m.StateAt(now) == 2),
            "Hot Matches" => valid.Where(m => m.IsHot),
            _ => valid,
        };
        // Live first, then upcoming (soonest first), then finished (latest first)
        shown = shown.OrderBy(m => m.StateAt(now))
                     .ThenBy(m => m.StateAt(now) == 2 ? -(m.MatchTime?.ToUnixTimeSeconds() ?? 0) : m.MatchTime?.ToUnixTimeSeconds() ?? long.MaxValue);
        if (_query.Length > 0)
            shown = shown.Where(m => Has(m.Team1Title) || Has(m.Team2Title) || Has(m.EventTitle));
        var list = shown.ToList();
        MatchesList.ItemsSource = list;
        LiveStatus.Visibility = list.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
        LiveStatus.Text = _matches.Count == 0 ? "No live events right now." : "No matches in this filter.";
    }

    private void OnTick()
    {
        var now = DateTimeOffset.Now;
        if (MatchesList.ItemsSource is IEnumerable<Match> list)
            foreach (var m in list) m.Tick(now);
        // counts and finished/expired cards are refreshed once a minute
        if (++_tickCount % 60 == 0) RenderLive();
    }

    // ------------------------------------------------ Popular Live Events (Auto)
    private void RenderLfe()
    {
        // Cricket and Football first, the rest alphabetical (same as the Home UI)
        var order = new[] { "Cricket", "Football" };
        var groups = _events.Select(e => e.Group).Where(g => g.Length > 0).Distinct(StringComparer.OrdinalIgnoreCase).ToList();
        var sorted = order.Where(o => groups.Contains(o, StringComparer.OrdinalIgnoreCase))
                          .Concat(groups.Where(g => !order.Contains(g, StringComparer.OrdinalIgnoreCase)).OrderBy(g => g))
                          .ToList();
        var chips = new List<(string, string)> { ("All", $"All ({_events.Count})") };
        chips.AddRange(sorted.Select(g => (g, $"{g} ({_events.Count(e => e.Group.Equals(g, StringComparison.OrdinalIgnoreCase))})")));
        if (_lfeCat != "All" && !sorted.Contains(_lfeCat, StringComparer.OrdinalIgnoreCase)) _lfeCat = "All";
        BuildChips(LfeChips, chips, _lfeCat, k => { _lfeCat = k; RenderLfe(); });

        IEnumerable<LiveEventItem> shown = _lfeCat == "All" ? _events
            : _events.Where(e => e.Group.Equals(_lfeCat, StringComparison.OrdinalIgnoreCase));
        if (_query.Length > 0) shown = shown.Where(e => Has(e.Name) || Has(e.Source));
        var list = shown.ToList();
        EventsList.ItemsSource = list;
        LfeStatus.Visibility = list.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
        LfeStatus.Text = _events.Count == 0 ? "No live events right now." : "No events in this filter.";
    }

    // ------------------------------------------------------------- shared bits
    private static void BuildChips(Panel host, IEnumerable<(string key, string label)> chips, string active, Action<string> onPick)
    {
        host.Children.Clear();
        var group = host.Name;
        foreach (var (key, label) in chips)
        {
            var rb = new RadioButton
            {
                Content = label, Tag = key, GroupName = group, IsChecked = key == active,
                Style = (Style)Application.Current.FindResource("ChipButton"),
            };
            rb.Checked += (_, _) => onPick(key);
            host.Children.Add(rb);
        }
    }

    /// <summary>Slider (one row, scrolls sideways) ⇄ grid (wraps, everything visible).</summary>
    private static void SetGrid(SectionHeader header, ScrollViewer scroller, ItemsControl list)
    {
        var grid = header.IsGrid;
        list.ItemsPanel = (ItemsPanelTemplate)Application.Current.FindResource(grid ? "WrapPanelTpl" : "RowPanel");
        scroller.HorizontalScrollBarVisibility = grid ? ScrollBarVisibility.Disabled : ScrollBarVisibility.Auto;
        scroller.ScrollToHorizontalOffset(0);
    }

    private bool Has(string s) => s.Contains(_query, StringComparison.OrdinalIgnoreCase);

    private void ApplyChannelFilter()
    {
        ChannelsList.ItemsSource = _query.Length == 0 ? _channels : _channels.Where(c => Has(c.Name)).ToList();
        CategoriesList.ItemsSource = _query.Length == 0 ? _categories : _categories.Where(c => Has(c.Name)).ToList();
    }

    // ------------------------------------------------------------------ movies
    private IEnumerable<Movie> FilteredMovies() =>
        _query.Length == 0 ? _movies : _movies.Where(m => Has(m.Title));

    private void ShowMovies()
    {
        var all = FilteredMovies().ToList();
        _shown = Math.Min(all.Count, Math.Max(_shown, MoviePage));
        MoviesList.ItemsSource = all.Take(_shown).ToList();
        MovieCount.Text = all.Count.ToString();
        LoadMoreButton.Visibility = _shown < all.Count ? Visibility.Visible : Visibility.Collapsed;
        UpdateMovieColumns();
    }

    private void UpdateMovieColumns()
    {
        var w = Math.Max(0, PageRoot.ActualWidth);
        if (w <= 0) return;
        var list = ListBtn.IsChecked == true;
        var cols = list ? Math.Max(1, (int)(w / 420)) : Math.Max(3, (int)(w / 175));
        if (MoviesList.Tag is not int c || c != cols) MoviesList.Tag = cols;
    }

    private void MovieView_Changed(object sender, RoutedEventArgs e)
    {
        if (MoviesList == null) return;
        MoviesList.ItemTemplate = (DataTemplate)Resources[ListBtn.IsChecked == true ? "MovieListTemplate" : "MovieGridTemplate"];
        UpdateMovieColumns();
    }

    private void LoadMore_Click(object sender, RoutedEventArgs e)
    {
        _shown += MoviePage;
        ShowMovies();
    }

    // ------------------------------------------------------------------ search
    public void OpenSearch()
    {
        SearchBar.Visibility = Visibility.Visible;
        SearchBox.Focus();
        SearchBox.SelectAll();
    }

    public bool CloseSearch()
    {
        if (SearchBar.Visibility != Visibility.Visible) return false;
        SearchBar.Visibility = Visibility.Collapsed;
        SearchBox.Text = "";
        return true;
    }

    private void SearchBox_TextChanged(object sender, TextChangedEventArgs e)
    {
        _query = SearchBox.Text.Trim();
        _shown = 0;
        ApplyChannelFilter();
        if (_matches.Count > 0) RenderLive();
        if (_events.Count > 0) RenderLfe();
        if (_movies.Count > 0) ShowMovies();
    }

    private void SearchBox_KeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Escape) { CloseSearch(); e.Handled = true; }
    }

    private void Search_Click(object sender, RoutedEventArgs e) => OpenSearch();
    private void SearchClose_Click(object sender, RoutedEventArgs e) => CloseSearch();

    // -------------------------------------------------------------- navigation
    private void Menu_Click(object sender, RoutedEventArgs e) => MainWindow.Instance.OpenMenu();
    private void Nav_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.Tag is string key) MainWindow.Instance.Go(key);
    }

    private void Source_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.Tag is SourceItem s)
            MainWindow.Instance.Navigate(new PlaylistView(s.Name, s.Link));
    }

    private void Channel_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.Tag is SourceItem s)
            MainWindow.Instance.Navigate(new PlayerView(s.Name, new() { new StreamOption { Label = s.Name, Url = s.Link } }));
    }

    private void Event_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.Tag is not LiveEventItem ev) return;
        // same-name entries of the same source become backup links
        var streams = _events.Where(x => x.Source == ev.Source && x.Name.Equals(ev.Name, StringComparison.OrdinalIgnoreCase))
                             .Select(x => x.Stream).ToList();
        MainWindow.Instance.Navigate(new PlayerView(ev.Name, streams));
    }

    private void Match_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.Tag is Match m && m.Streams.Count > 0)
            MainWindow.Instance.Navigate(new PlayerView($"{m.Team1Title} vs {m.Team2Title}", m.Streams));
    }

    private void Movie_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.Tag is Movie mv && mv.Streams.Count > 0)
            MainWindow.Instance.Navigate(new PlayerView(mv.Title, mv.Streams));
    }
}
