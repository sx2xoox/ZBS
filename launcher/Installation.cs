using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Reflection;
using System.Security.Cryptography;
using System.Text;
using System.Threading;

namespace Zbs.Launcher
{
    /// <summary>
    /// %LOCALAPPDATA%\ZBS 아래에 휴대용 Prism Launcher와 ZBS 인스턴스를 둔다. 로그인과 게임 실행은 Prism이 맡는다.
    /// 플레이어가 따로 쓰는 Prism이나 공식 런처의 파일은 건드리지 않는다.
    /// </summary>
    internal sealed class Installation
    {
        private const string PrismVersion = "12.0.0";
        private const string PrismUrl = "https://github.com/PrismLauncher/PrismLauncher/releases/download/"
            + PrismVersion + "/PrismLauncher-Windows-MinGW-w64-Portable-" + PrismVersion + ".zip";
        private const string PrismSha256 = "5bbcca31731ec5e267e8492899f51f983b4ee2ba79e220d1ba467c651073e593";

        private const string TranslationSha1 = "48c6bf50f964cee443133fa51eda37719285aee9";
        private const string TranslationUrl = "https://i18n.prismlauncher.org/" + TranslationSha1 + ".class";

        private const string InstanceId = "ZBS";

        private readonly string home;
        private readonly string prism;
        private readonly string stamp;

        public Installation()
        {
            home = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "ZBS");
            prism = Path.Combine(home, "launcher");
            stamp = Path.Combine(home, "installed.txt");
        }

        private static string Version => PrismVersion + " " + Assembly.GetExecutingAssembly().GetName().Version;

        private string Executable => Path.Combine(prism, "prismlauncher.exe");

        public bool Ready =>
            File.Exists(Executable) && File.Exists(stamp) && File.ReadAllText(stamp) == Version;

        /// <param name="report">단계 이름과 0~1 사이 진행률</param>
        public void Install(Action<string, double> report)
        {
            Directory.CreateDirectory(home);
            // 중간에 끊기면 다음에 처음부터 다시 하도록 완료 표시를 먼저 지운다.
            File.Delete(stamp);

            string archive = Path.Combine(home, "download.tmp");
            Download(PrismUrl, archive, SHA256.Create(), PrismSha256, done => report("런처 받는 중 " + (int)(done * 100) + "%", done));

            report("설치하는 중", 1);
            Extract(File.OpenRead(archive), prism);
            File.Delete(archive);
            Extract(Assembly.GetExecutingAssembly().GetManifestResourceStream("instance.zip"),
                Path.Combine(prism, "instances", InstanceId));
            WriteSettings();
            TryInstallTranslation();
            TryCreateShortcut();
            File.WriteAllText(stamp, Version);
        }

        /// <summary>계정이 없으면 Prism이 마이크로소프트 로그인 화면을 먼저 띄우고, 있으면 게임이 바로 켜진다.</summary>
        public void Launch()
        {
            var process = Process.Start(new ProcessStartInfo(Executable, "--launch " + InstanceId)
            {
                WorkingDirectory = prism,
                UseShellExecute = false
            });
            // 창이 뜰 때까지 이쪽 창을 남겨 두어 눌렀는데 아무 일도 없는 것처럼 보이지 않게 한다.
            for (int i = 0; i < 100 && !process.HasExited && process.MainWindowHandle == IntPtr.Zero; i++)
            {
                Thread.Sleep(200);
                process.Refresh();
            }
        }

        private static void Download(string url, string target, HashAlgorithm hash, string expected,
            Action<double> progress)
        {
            var request = (HttpWebRequest)WebRequest.Create(url);
            request.UserAgent = "zbs-launcher";
            request.Timeout = 30000;
            request.ReadWriteTimeout = 30000;
            using (hash)
            using (var response = request.GetResponse())
            using (var input = response.GetResponseStream())
            {
                using (var output = File.Create(target))
                {
                    var buffer = new byte[81920];
                    long done = 0;
                    int read;
                    while ((read = Receive(input, buffer)) > 0)
                    {
                        output.Write(buffer, 0, read);
                        hash.TransformBlock(buffer, 0, read, null, 0);
                        done += read;
                        if (response.ContentLength > 0)
                        {
                            progress((double)done / response.ContentLength);
                        }
                    }
                }
                hash.TransformFinalBlock(new byte[0], 0, 0);
                string actual = BitConverter.ToString(hash.Hash).Replace("-", "");
                if (!actual.Equals(expected, StringComparison.OrdinalIgnoreCase))
                {
                    File.Delete(target);
                    throw new InvalidDataException("받은 파일이 손상됨.");
                }
            }
        }

        /// <summary>받다가 끊긴 것을 디스크 오류와 구분한다.</summary>
        private static int Receive(Stream input, byte[] buffer)
        {
            try
            {
                return input.Read(buffer, 0, buffer.Length);
            }
            catch (IOException e)
            {
                throw new WebException(e.Message, e);
            }
        }

        private static void Extract(Stream source, string target)
        {
            using (var archive = new ZipArchive(source, ZipArchiveMode.Read))
            {
                foreach (var entry in archive.Entries)
                {
                    string path = Path.Combine(target, entry.FullName.Replace('/', Path.DirectorySeparatorChar));
                    if (entry.FullName.EndsWith("/"))
                    {
                        continue;
                    }
                    Directory.CreateDirectory(Path.GetDirectoryName(path));
                    using (var input = entry.Open())
                    using (var output = File.Create(path))
                    {
                        input.CopyTo(output);
                    }
                }
            }
        }

        /// <summary>Prism의 첫 실행 질문(언어, 자바, 테마)을 미리 답해 로그인 화면만 남긴다.</summary>
        private void WriteSettings()
        {
            string config = Path.Combine(prism, "prismlauncher.cfg");
            if (!File.Exists(config))
            {
                File.WriteAllText(config, string.Join("\n",
                    "[General]",
                    "ConfigVersion=1.3",
                    "Language=ko",
                    "ApplicationTheme=dark",
                    "IconTheme=flat_white",
                    "AutomaticJavaDownload=true",
                    "AutomaticJavaSwitch=true",
                    "UserAskedAboutAutomaticJavaDownload=true",
                    "SelectedInstance=" + InstanceId,
                    ""));
            }
            // 버전은 이 실행기가 정한다.
            File.WriteAllText(Path.Combine(prism, "prismlauncher_update.cfg"), "[General]\nauto_check=false\n");
        }

        /// <summary>한국어 화면. 못 받아도 영어로 동작한다.</summary>
        private void TryInstallTranslation()
        {
            string folder = Path.Combine(prism, "translations");
            string file = Path.Combine(folder, "mmc_ko.qm");
            try
            {
                Directory.CreateDirectory(folder);
                Download(TranslationUrl, file, SHA1.Create(), TranslationSha1, done => { });
                // 목록이 없으면 Prism이 첫 실행에서 한국어를 모르는 언어로 보고 영어로 되돌린다.
                File.WriteAllText(Path.Combine(folder, "index_v2.json"),
                    "{\"file_type\":\"MMC-TRANSLATION-INDEX\",\"version\":2,\"languages\":{\"ko\":{\"file\":\"" + TranslationSha1
                    + ".class\",\"sha1\":\"" + TranslationSha1 + "\",\"size\":" + new FileInfo(file).Length + "}}}");
            }
            catch (Exception e) when (e is IOException || e is WebException || e is InvalidDataException)
            {
                File.Delete(file);
            }
        }

        /// <summary>실행기를 설치 폴더에 복사하고 바탕화면에 바로가기를 만든다. 실패해도 받은 파일로 계속 켤 수 있다.</summary>
        private void TryCreateShortcut()
        {
            try
            {
                string self = Assembly.GetExecutingAssembly().Location;
                string copy = Path.Combine(home, "ZBS.exe");
                if (!string.Equals(self, copy, StringComparison.OrdinalIgnoreCase))
                {
                    File.WriteAllBytes(copy, File.ReadAllBytes(self));
                }
                Shortcut.Create(Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "ZBS.lnk"), copy);
            }
            catch (Exception e)
            {
                File.WriteAllText(Path.Combine(home, "shortcut-error.txt"), e.ToString(), Encoding.UTF8);
            }
        }
    }
}
