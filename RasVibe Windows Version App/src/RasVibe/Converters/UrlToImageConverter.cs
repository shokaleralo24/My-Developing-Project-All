using System.Globalization;
using System.Windows.Data;
using System.Windows.Media.Imaging;

namespace RasVibe.Converters;

/// <summary>Loads remote images safely; a bad URL shows nothing instead of throwing.</summary>
public sealed class UrlToImageConverter : IValueConverter
{
    public object? Convert(object value, Type targetType, object parameter, CultureInfo culture)
    {
        if (value is not string s || !Uri.TryCreate(s, UriKind.Absolute, out var uri)) return null;
        if (uri.AbsolutePath.EndsWith(".svg", StringComparison.OrdinalIgnoreCase))
        {
            // WPF has no SVG decoder. flagcdn offers PNG for the same flag.
            if (uri.Host.Contains("flagcdn.com"))
                uri = new Uri($"https://flagcdn.com/w160/{System.IO.Path.GetFileNameWithoutExtension(uri.AbsolutePath)}.png");
            else return null;
        }
        try
        {
            var bmp = new BitmapImage();
            bmp.BeginInit();
            bmp.UriSource = uri;
            bmp.DecodePixelWidth = parameter is string w && int.TryParse(w, out var px) ? px : 320;
            bmp.CacheOption = BitmapCacheOption.OnLoad;
            bmp.CreateOptions = BitmapCreateOptions.IgnoreColorProfile;
            bmp.EndInit();
            return bmp;
        }
        catch { return null; }
    }

    public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture) =>
        throw new NotSupportedException();
}
