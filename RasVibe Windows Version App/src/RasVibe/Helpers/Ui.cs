using System.Globalization;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Data;
using System.Windows.Input;
using System.Windows.Media;

namespace RasVibe.Helpers;

/// <summary>Small attached properties used by the theme.</summary>
public static class Ui
{
    // Corner radius for card buttons (the template reads it).
    public static readonly DependencyProperty CornerRadiusProperty = DependencyProperty.RegisterAttached(
        "CornerRadius", typeof(CornerRadius), typeof(Ui),
        new FrameworkPropertyMetadata(new CornerRadius(14), FrameworkPropertyMetadataOptions.Inherits));
    public static CornerRadius GetCornerRadius(DependencyObject o) => (CornerRadius)o.GetValue(CornerRadiusProperty);
    public static void SetCornerRadius(DependencyObject o, CornerRadius v) => o.SetValue(CornerRadiusProperty, v);

    // Horizontal rows: plain wheel scrolls the page, Shift+wheel scrolls the row.
    public static readonly DependencyProperty ForwardWheelProperty = DependencyProperty.RegisterAttached(
        "ForwardWheel", typeof(bool), typeof(Ui), new PropertyMetadata(false, OnForwardWheel));
    public static bool GetForwardWheel(DependencyObject o) => (bool)o.GetValue(ForwardWheelProperty);
    public static void SetForwardWheel(DependencyObject o, bool v) => o.SetValue(ForwardWheelProperty, v);

    private static void OnForwardWheel(DependencyObject d, DependencyPropertyChangedEventArgs e)
    {
        if (d is not ScrollViewer sv) return;
        sv.PreviewMouseWheel -= Sv_PreviewMouseWheel;
        if ((bool)e.NewValue) sv.PreviewMouseWheel += Sv_PreviewMouseWheel;
    }

    private static void Sv_PreviewMouseWheel(object sender, MouseWheelEventArgs e)
    {
        var sv = (ScrollViewer)sender;
        e.Handled = true;
        if (Keyboard.Modifiers.HasFlag(ModifierKeys.Shift) && sv.ScrollableWidth > 0)
        {
            sv.ScrollToHorizontalOffset(sv.HorizontalOffset - e.Delta);
            return;
        }
        if (VisualTreeHelper.GetParent(sv) is UIElement parent)
            parent.RaiseEvent(new MouseWheelEventArgs(e.MouseDevice, e.Timestamp, e.Delta)
            { RoutedEvent = UIElement.MouseWheelEvent, Source = sv });
    }
}

/// <summary>value * parameter (used for the 2:3 movie poster height).</summary>
public sealed class MulConverter : IValueConverter
{
    public object Convert(object value, Type t, object p, CultureInfo c)
    {
        var v = value is double d ? d : 0;
        var k = double.TryParse(p?.ToString(), NumberStyles.Any, CultureInfo.InvariantCulture, out var x) ? x : 1;
        return double.IsNaN(v) || v <= 0 ? 0.0 : v * k;
    }
    public object ConvertBack(object value, Type t, object p, CultureInfo c) => Binding.DoNothing;
}

/// <summary>Empty string -> Collapsed.</summary>
public sealed class EmptyToCollapsedConverter : IValueConverter
{
    public object Convert(object value, Type t, object p, CultureInfo c) =>
        string.IsNullOrWhiteSpace(value as string) ? Visibility.Collapsed : Visibility.Visible;
    public object ConvertBack(object value, Type t, object p, CultureInfo c) => Binding.DoNothing;
}
