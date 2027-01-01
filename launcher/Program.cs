using System;
using System.Net;
using System.Threading;
using System.Windows.Forms;

namespace Zbs.Launcher
{
    /// <summary>처음 켜면 설치하고, 그다음부터는 바로 게임을 켠다.</summary>
    internal static class Program
    {
        [STAThread]
        private static void Main()
        {
            using (var single = new Mutex(true, "ZBS.Launcher", out bool first))
            {
                if (!first)
                {
                    return;
                }
                ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);
                Application.Run(new MainWindow(new Installation()));
            }
        }
    }
}
