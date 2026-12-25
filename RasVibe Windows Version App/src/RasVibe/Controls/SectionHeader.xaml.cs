using System.Windows;
using System.Windows.Controls;

namespace RasVibe.Controls;

/// <summary>Section title row of the Home UI with the slider/grid toggle.</summary>
public partial class SectionHeader : UserControl
{
    private bool _grid;
    public event EventHandler? Toggled;

    public SectionHeader() => InitializeComponent();

    public string Title
    {
        get => TitleText.Text;
        set => TitleText.Text = (value ?? "").ToUpperInvariant();
    }

    public bool ShowLive
    {
        get => Live.Visibility == Visibility.Visible;
        set => Live.Visibility = value ? Visibility.Visible : Visibility.Collapsed;
    }

    /// <summary>true = grid (all cards visible), false = one-row slider.</summary>
    public bool IsGrid
    {
        get => _grid;
        set
        {
            _grid = value;
            // slider shows the "list" icon (switch to grid); grid shows the slider icon
            ToggleBtn.Content = value ? "\uE8A9" : "\uE8FD";
        }
    }

    private void Toggle_Click(object sender, RoutedEventArgs e)
    {
        IsGrid = !IsGrid;
        Toggled?.Invoke(this, EventArgs.Empty);
    }
}
