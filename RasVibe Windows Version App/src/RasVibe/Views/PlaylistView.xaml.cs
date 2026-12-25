using System.Windows;
using System.Windows.Controls;
using RasVibe.Models;
using RasVibe.Services;

namespace RasVibe.Views;

public partial class PlaylistView : UserControl
{
    private List<Channel> _channels = new();

    public PlaylistView(string title, string url)
    {
        InitializeComponent();
        TitleText.Text = title;
        Loaded += async (_, _) =>
        {
            if (_channels.Count > 0) return;
            try
            {
                _channels = await ContentService.LoadPlaylistAsync(url);
                ChannelGrid.ItemsSource = _channels;
                CountText.Text = $"{_channels.Count} channels";
                StatusText.Visibility = _channels.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
                StatusText.Text = "No channels in this list right now.";
            }
            catch (Exception ex)
            {
                Log.Write($"Playlist failed {url}: {ex.Message}");
                StatusText.Text = "This list could not be opened right now.";
            }
        };
    }

    private void Channel_Click(object sender, RoutedEventArgs e)
    {
        if ((sender as FrameworkElement)?.Tag is not Channel c) return;
        // Same-name channels become backup links, so a failing stream can fall back.
        var streams = _channels.Where(x => x.Name.Equals(c.Name, StringComparison.OrdinalIgnoreCase))
                               .Select(x => x.Stream).ToList();
        MainWindow.Instance.Navigate(new PlayerView(c.Name, streams));
    }
}
