using System.Diagnostics;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using RasVibe.Services;
using RasVibe.Views;

namespace RasVibe;

public partial class MainWindow : Window
{
    public static MainWindow Instance { get; private set; } = null!;
    private readonly Stack<UserControl> _back = new();
    private readonly HomeView _home;

    public MainWindow()
    {
        InitializeComponent();
        Instance = this;
        SplashSpinner.ArcBrush = (Brush)FindResource("Sky");
        SplashVersion.Text = "Version " + InfoPage.Version;
        MenuVersion.Text = "Version " + InfoPage.Version;
        _home = new HomeView();
        _home.FirstShown += (_, _) => HideSplash();
        Host.Content = _home;
        KeyDown += OnKeyDown;
        // never keep the splash forever (slow or no internet)
        var t = new System.Windows.Threading.DispatcherTimer { Interval = TimeSpan.FromSeconds(12) };
        t.Tick += (_, _) => { t.Stop(); HideSplash(); };
        t.Start();
    }

    private void HideSplash()
    {
        if (Splash.Visibility != Visibility.Visible) return;
        var fade = new DoubleAnimation(1, 0, TimeSpan.FromMilliseconds(400));
        fade.Completed += (_, _) => Splash.Visibility = Visibility.Collapsed;
        Splash.IsHitTestVisible = false;
        Splash.BeginAnimation(OpacityProperty, fade);
    }

    // ------------------------------------------------------------ page stack
    /// <summary>Open a page; the current one is kept so Back returns to it unchanged.</summary>
    public void Navigate(UserControl page)
    {
        CloseMenu();
        if (Host.Content is UserControl cur) _back.Push(cur);
        Host.Content = page;
        BackButton.Visibility = Visibility.Visible;
    }

    public void GoBack()
    {
        if (_back.Count == 0) return;
        if (Host.Content is IDisposable d) d.Dispose();
        Host.Content = _back.Pop();
        BackButton.Visibility = _back.Count > 0 ? Visibility.Visible : Visibility.Collapsed;
    }

    public void GoHome()
    {
        CloseMenu();
        while (_back.Count > 0) GoBack();
    }

    /// <summary>Menu / nav bar destinations.</summary>
    public void Go(string key)
    {
        switch (key)
        {
            case "home": GoHome(); break;
            case "reload": GoHome(); _home.Reload(); break;
            case "about": GoHome(); Navigate(InfoPage.About()); break;
            case "favs": GoHome(); Navigate(InfoPage.Placeholder("Favorites", "No favorite videos yet")); break;
            case "history": GoHome(); Navigate(InfoPage.Placeholder("Watch Video History", "No movie videos watched yet")); break;
            case "downloads": GoHome(); Navigate(InfoPage.Placeholder("Downloads", "No downloads yet")); break;
            case "network": GoHome(); Navigate(InfoPage.Placeholder("Network Stream (Video) Player", "এই অংশটি পরের ধাপে যুক্ত হবে।")); break;
            case "openfile": GoHome(); Navigate(InfoPage.Placeholder("Open video file", "এই অংশটি পরের ধাপে যুক্ত হবে।")); break;
            case "settings": GoHome(); Navigate(InfoPage.Placeholder("Settings", "এই অংশটি পরের ধাপে যুক্ত হবে।")); break;
        }
    }

    // -------------------------------------------------------------- side menu
    public void OpenMenu()
    {
        SideOverlay.Visibility = Visibility.Visible;
        SideShift.BeginAnimation(TranslateTransform.XProperty,
            new DoubleAnimation(-320, 0, TimeSpan.FromMilliseconds(180)) { EasingFunction = new QuadraticEase { EasingMode = EasingMode.EaseOut } });
    }

    public bool CloseMenu()
    {
        if (SideOverlay.Visibility != Visibility.Visible) return false;
        SideOverlay.Visibility = Visibility.Collapsed;
        return true;
    }

    private void SideOverlay_MouseDown(object sender, MouseButtonEventArgs e) => CloseMenu();
    private void SideMenu_MouseDown(object sender, MouseButtonEventArgs e) => e.Handled = true;
    private void CloseMenu_Click(object sender, RoutedEventArgs e) => CloseMenu();
    private void MenuItem_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.Tag is string key) { CloseMenu(); Go(key); }
    }

    private void Social_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.Tag is not string name) return;
        var social = HomeView.Config?.Social;
        var url = social?.FirstOrDefault(p => p.Key.Equals(name, StringComparison.OrdinalIgnoreCase)).Value;
        if (string.IsNullOrWhiteSpace(url)) return;
        try { Process.Start(new ProcessStartInfo(url) { UseShellExecute = true }); }
        catch (Exception ex) { Log.Write("Open social failed: " + ex.Message); }
    }

    // ------------------------------------------------------------------ keys
    private void OnKeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.F5) { Reload_Click(this, new RoutedEventArgs()); e.Handled = true; }
        else if (e.Key == Key.F && Keyboard.Modifiers == ModifierKeys.Control && Host.Content == _home) { _home.OpenSearch(); e.Handled = true; }
        else if (e.Key == Key.Escape || e.Key == Key.BrowserBack)
        {
            if (CloseMenu()) e.Handled = true;
            else if (Host.Content == _home && _home.CloseSearch()) e.Handled = true;
            else if (_back.Count > 0) { GoBack(); e.Handled = true; }
        }
    }

    private void Back_Click(object sender, RoutedEventArgs e) => GoBack();
    private void Reload_Click(object sender, RoutedEventArgs e) => Go("reload");
    private void Min_Click(object sender, RoutedEventArgs e) => WindowState = WindowState.Minimized;
    private void Max_Click(object sender, RoutedEventArgs e) =>
        WindowState = WindowState == WindowState.Maximized ? WindowState.Normal : WindowState.Maximized;
    private void Close_Click(object sender, RoutedEventArgs e) => Close();

    /// <summary>Full-screen player mode hides the title bar.</summary>
    public void SetFullScreen(bool on)
    {
        TitleBar.Visibility = on ? Visibility.Collapsed : Visibility.Visible;
        WindowState = on ? WindowState.Maximized : WindowState.Normal;
    }
}
