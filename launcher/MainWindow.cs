using System;
using System.ComponentModel;
using System.Drawing;
using System.IO;
using System.Net;
using System.Reflection;
using System.Threading.Tasks;
using System.Windows.Forms;

namespace Zbs.Launcher
{
    internal sealed class MainWindow : Form
    {
        private static readonly Color Concrete = ColorTranslator.FromHtml("#2E302F");
        private static readonly Color Olive = ColorTranslator.FromHtml("#4B5343");
        private static readonly Color Paper = ColorTranslator.FromHtml("#D8D5CB");
        private static readonly Color Warning = ColorTranslator.FromHtml("#C76D2A");

        private readonly Installation installation;
        private readonly Label status;
        private readonly Panel bar;
        private readonly Button retry;
        private double progress;

        public MainWindow(Installation installation)
        {
            this.installation = installation;
            AutoScaleDimensions = new SizeF(96, 96);
            AutoScaleMode = AutoScaleMode.Dpi;
            Text = "ZBS";
            Icon = Icon.ExtractAssociatedIcon(Assembly.GetExecutingAssembly().Location);
            FormBorderStyle = FormBorderStyle.FixedSingle;
            MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            ClientSize = new Size(420, 170);
            BackColor = Concrete;
            ForeColor = Paper;
            Font = new Font("Malgun Gothic", 10);

            var title = new Label
            {
                Text = "ZBS", Font = new Font("Malgun Gothic", 20, FontStyle.Bold),
                Location = new Point(20, 16), AutoSize = true
            };
            status = new Label { Location = new Point(24, 66), Size = new Size(372, 44) };
            bar = new Panel { Location = new Point(24, 124), Size = new Size(372, 8), BackColor = Color.FromArgb(32, 34, 33) };
            bar.Paint += (sender, e) =>
            {
                using (var fill = new SolidBrush(Olive))
                {
                    e.Graphics.FillRectangle(fill, 0, 0, (int)(bar.Width * progress), bar.Height);
                }
            };
            retry = new Button
            {
                Text = "다시 시도", Location = new Point(296, 118), Size = new Size(100, 32),
                FlatStyle = FlatStyle.Flat, BackColor = Olive, Visible = false
            };
            retry.FlatAppearance.BorderSize = 0;
            retry.Click += (sender, e) => Start();
            Controls.AddRange(new Control[] { title, status, bar, retry });
            Shown += (sender, e) => Start();
        }

        private async void Start()
        {
            retry.Visible = false;
            bar.Visible = true;
            status.ForeColor = Paper;
            try
            {
                if (!installation.Ready)
                {
                    var report = new Progress<Tuple<string, double>>(
                        step => Show(step.Item1, step.Item2));
                    await Task.Run(() => installation.Install(
                        (step, done) => ((IProgress<Tuple<string, double>>)report).Report(Tuple.Create(step, done))));
                }
                Show("게임 켜는 중", 1);
                await Task.Run(() => installation.Launch());
                Close();
            }
            catch (Exception e)
            {
                bar.Visible = false;
                retry.Visible = true;
                status.ForeColor = Warning;
                status.Text = Explain(e);
            }
        }

        private void Show(string text, double value)
        {
            status.Text = text;
            progress = value;
            bar.Invalidate();
        }

        private static string Explain(Exception e)
        {
            switch (e)
            {
                case WebException _:
                    return "인터넷 연결 실패. 연결을 확인하고 다시 시도.";
                case InvalidDataException _:
                    return "받은 파일이 손상됨. 다시 시도.";
                case UnauthorizedAccessException _:
                case IOException _:
                    return "파일을 쓰지 못함. 켜져 있는 ZBS 게임과 런처를 끄고 다시 시도.";
                case Win32Exception _:
                    return "런처 실행이 막힘. 백신이 막았는지 확인.";
                default:
                    return e.Message;
            }
        }
    }
}
