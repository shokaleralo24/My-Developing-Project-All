using System.Reflection;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;

namespace RasVibe.Views;

/// <summary>Native side-menu pages (header + body).</summary>
public partial class InfoPage : UserControl
{
    public InfoPage(string title, UIElement body)
    {
        InitializeComponent();
        TitleText.Text = title;
        Body.Content = body;
    }

    private void Back_Click(object sender, RoutedEventArgs e) => MainWindow.Instance.GoBack();

    public static string Version =>
        Assembly.GetExecutingAssembly().GetName().Version is { } v ? $"{v.Major}.{v.Minor}.{v.Build}" : "";

    /// <summary>Empty page for a menu item that comes in a later step.</summary>
    public static InfoPage Placeholder(string title, string text) =>
        new(title, new TextBlock
        {
            Text = text, Foreground = (Brush)Application.Current.FindResource("Muted"), FontSize = 15,
            HorizontalAlignment = HorizontalAlignment.Center, Margin = new Thickness(0, 60, 0, 0), TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Center,
        });

    /// <summary>Copyright &amp; Disclaimer, same text as the previous Windows app.</summary>
    public static InfoPage About()
    {
        var card = new Border
        {
            Background = (Brush)Application.Current.FindResource("MenuCard"),
            BorderBrush = (Brush)Application.Current.FindResource("MenuLine"),
            BorderThickness = new Thickness(1), CornerRadius = new CornerRadius(16), Padding = new Thickness(22),
        };
        var sp = new StackPanel();
        sp.Children.Add(new Border
        {
            Width = 92, Height = 92, CornerRadius = new CornerRadius(22), HorizontalAlignment = HorizontalAlignment.Center,
            Background = new ImageBrush(new BitmapImage(new Uri("pack://application:,,,/Assets/icon.png"))),
        });
        sp.Children.Add(P("RasVibe", 22, true, center: true));
        sp.Children.Add(P("Version " + Version, 13, false, muted: true, center: true));
        sp.Children.Add(P("RasVibe is a video player. It does not host, upload or own any of the videos, channels or links shown in the app. All content is provided by third-party sources on the internet, and every copyright belongs to its owner.", 14, false));
        sp.Children.Add(P("If you own any content and want it removed, please contact the source website. RasVibe only plays links the way a web browser does.", 14, false));
        sp.Children.Add(P("Thank you for choosing RasVibe", 13, false, muted: true, center: true));
        card.Child = sp;
        return new InfoPage("Copyright & Disclaimer", card);
    }

    private static TextBlock P(string t, double size, bool bold, bool muted = false, bool center = false) => new()
    {
        Text = t, FontSize = size, FontWeight = bold ? FontWeights.ExtraBold : FontWeights.Normal, TextWrapping = TextWrapping.Wrap,
        LineHeight = size * 1.6, Margin = new Thickness(0, 10, 0, 0),
        TextAlignment = center ? TextAlignment.Center : TextAlignment.Left,
        Foreground = (Brush)Application.Current.FindResource(muted ? "Muted" : "Text"),
    };
}
