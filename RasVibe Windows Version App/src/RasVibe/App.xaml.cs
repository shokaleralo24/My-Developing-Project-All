using System.Windows;

namespace RasVibe;

public partial class App : Application
{
    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        Services.Net.EnableModernTls();
        if (!Player.Mpv.IsAvailable(out var mpvError)) Services.Log.Write("libmpv-2.dll could not be loaded: " + mpvError);
        DispatcherUnhandledException += (_, ex) =>
        {
            Services.Log.Write("UI error: " + ex.Exception);
            ex.Handled = true;
        };
    }
}
