using System.Windows;

namespace NexusReceiver;

public partial class App : System.Windows.Application
{
    protected override void OnExit(ExitEventArgs e)
    {
        if (MainWindow is MainWindow mw)
        {
            mw.ForceSafeShutdown();
        }
        base.OnExit(e);
    }
}
