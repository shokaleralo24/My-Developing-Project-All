using System.Windows;

namespace RasVibe;

public partial class App : Application
{
    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        LibVLCSharp.Shared.Core.Initialize();
        DispatcherUnhandledException += (_, ex) =>
        {
            Services.Log.Write("UI error: " + ex.Exception);
            ex.Handled = true;
        };
    }
}
