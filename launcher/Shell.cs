using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Automation;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Interop;
using System.Windows.Markup;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Media.Imaging;
using System.Windows.Shapes;
using System.Windows.Shell;
using System.Windows.Threading;

[assembly: System.Reflection.AssemblyTitle("Aetherfall")]
[assembly: System.Reflection.AssemblyProduct("Aetherfall")]
[assembly: System.Reflection.AssemblyCompany("YJ")]
[assembly: System.Reflection.AssemblyCopyright("Aetherfall © YJ. All Rights Reserved")]

namespace Aetherfall.Launcher
{
    /// <summary>The window: one large button that always does the next right thing.</summary>
    sealed class Shell
    {
        const string GetOfficial = "https://www.minecraft.net/download";

        static readonly string[][] Views =
        {
            new[] { "scene0.jpg", "시작의 항구, 루미나르", "640칸 넓이의 항구도시에서 여정이 시작됩니다. 멀리 떨어진 여섯 마을은 직접 찾아가 소환석을 저장하면 단숨에 오갈 수 있습니다." },
            new[] { "scene1.jpg", "열아홉 군주", "보스마다 다른 기술을 씁니다. 체력이 절반 아래로 내려가면 숨겨 둔 기술을 꺼냅니다." },
            new[] { "scene2.jpg", "서로 다른 일곱 마을", "설원 요새, 거목 숲, 오아시스, 하늘섬, 용암 대장간, 벚꽃 온천이 저마다 다른 땅에서 기다립니다." }
        };

        readonly Setup setup;
        readonly Window window;
        readonly TextBlock status, detail, heap;
        readonly Button first, second, options;
        readonly FrameworkElement track, panel;
        readonly ScaleTransform progress;
        readonly List<Image> scenes = new List<Image>();
        readonly List<Button> dots = new List<Button>();
        readonly DispatcherTimer turn = new DispatcherTimer { Interval = TimeSpan.FromSeconds(9) };
        readonly DispatcherTimer watch = new DispatcherTimer { Interval = TimeSpan.FromSeconds(2) };
        readonly bool moving = SystemParameters.ClientAreaAnimation;
        Action onFirst, onSecond;
        int scene = -1;
        bool showing;

        T Get<T>(string name) where T : class { return (T)window.FindName(name); }

        static BitmapSource Picture(string name)
        {
            var b = new BitmapImage();
            b.BeginInit();
            b.CacheOption = BitmapCacheOption.OnLoad;
            b.StreamSource = new MemoryStream(Setup.Resource(name));
            b.EndInit();
            b.Freeze();
            return b;
        }

        [DllImport("dwmapi.dll")]
        static extern int DwmSetWindowAttribute(IntPtr window, int attribute, ref int value, int size);

        Shell(Setup setup)
        {
            this.setup = setup;
            window = (Window)XamlReader.Load(new MemoryStream(Setup.Resource("Window.xaml")));
            window.Icon = Picture("entry.png");
            status = Get<TextBlock>("Status");
            detail = Get<TextBlock>("Detail");
            heap = Get<TextBlock>("Heap");
            first = Get<Button>("First");
            second = Get<Button>("Second");
            options = Get<Button>("Options");
            track = Get<FrameworkElement>("Track");
            panel = Get<FrameworkElement>("Panel");
            progress = Get<ScaleTransform>("Progress");
            Get<Image>("Logo").Source = Picture("logo.png");
            window.TaskbarItemInfo = new TaskbarItemInfo();

            // Our own frame, but still a real window: Windows moves it, snaps it and draws its shadow.
            WindowChrome.SetWindowChrome(window, new WindowChrome { CaptionHeight = 50, ResizeBorderThickness = new Thickness(0), GlassFrameThickness = new Thickness(0, 0, 0, 1), CornerRadius = new CornerRadius(0) });
            WindowChrome.SetIsHitTestVisibleInChrome(Get<UIElement>("Top"), true);
            WindowChrome.SetIsHitTestVisibleInChrome(panel, true);
            window.SourceInitialized += (s, e) =>
            {
                int round = 2;
                try { DwmSetWindowAttribute(new WindowInteropHelper(window).Handle, 33, ref round, 4); }
                catch (DllNotFoundException) { }
                catch (EntryPointNotFoundException) { }
            };

            first.Click += (s, e) => { if (onFirst != null) onFirst(); };
            second.Click += (s, e) => { if (onSecond != null) onSecond(); };
            Get<Button>("Quit").Click += (s, e) => window.Close();
            Get<Button>("Down").Click += (s, e) => window.WindowState = WindowState.Minimized;
            options.Click += (s, e) => Settings(true);
            Get<Button>("Back").Click += (s, e) => Settings(false);
            Get<Rectangle>("Shade").MouseLeftButtonDown += (s, e) => Settings(false);
            window.PreviewKeyDown += (s, e) => { if (e.Key == Key.Escape && panel.IsVisible) { Settings(false); e.Handled = true; } };
            Get<Button>("Less").Click += (s, e) => { setup.Memory--; Heap(); };
            Get<Button>("More").Click += (s, e) => { setup.Memory++; Heap(); };
            for (int i = 0; i < 3; i++)
            {
                int mine = i;
                Get<RadioButton>("Shader" + i).Checked += (s, e) => { if (!showing) Guard(() => { setup.Shader = mine; Shaders(); }); };
            }
            Get<Button>("Mods").Click += (s, e) => Guard(() => Folder(System.IO.Path.Combine(setup.Game, "mods")));
            Get<Button>("Folder").Click += (s, e) => Guard(() => Folder(setup.Game));
            Get<Button>("Link").Click += (s, e) => { Settings(false); Guard(() => { setup.Shortcut(); Show("바탕화면에 바로가기를 만들었습니다.", "다음부터는 바탕화면의 Aetherfall 아이콘으로 열 수 있습니다.", "확인", Refresh, null, null); }); };
            Get<Button>("Repair").Click += (s, e) => { Settings(false); Fix(); };
            Get<Button>("Remove").Click += (s, e) => { Settings(false); AskRemove(); };
            Write(Get<TextBlock>("About"), "Aetherfall " + setup.Version + "  ·  Minecraft 26.2\n로그인은 마인크래프트 공식 런처에서만 합니다. 이 프로그램은 계정 정보를 읽지 않습니다. Mojang이나 Microsoft의 공식 제품이 아닙니다.\nFabric Loader, Fabric API, Mixin, ASM, Sodium, Iris와 셰이더팩 MakeUp Ultra Fast, Photon이 함께 들어 있으며, 라이선스 전문은 게임 폴더의 LICENSES.txt에 있습니다.");

            Stage();
            Heap();
            watch.Tick += (s, e) => { if (setup.HasList) { watch.Stop(); Play(); } };
            // shaders may have been switched in the game meanwhile
            window.Activated += (s, e) => { if (panel.IsVisible) Shaders(); };
            window.Closed += (s, e) => { turn.Stop(); watch.Stop(); };
            Refresh();
        }

        /// <summary>Korean would otherwise break in the middle of a word; joiners leave only the spaces to break at.</summary>
        static void Write(TextBlock block, string text)
        {
            var b = new System.Text.StringBuilder();
            for (int i = 0; i < text.Length; i++)
            {
                b.Append(text[i]);
                if (i + 1 < text.Length && text[i] >= '\uAC00' && text[i] <= '\uD7A3' && !char.IsWhiteSpace(text[i + 1])) b.Append('\u2060');
            }
            block.Text = b.ToString();
            AutomationProperties.SetName(block, text);
        }

        // ---- pictures
        void Stage()
        {
            var place = Get<Grid>("Scenes");
            var row = Get<StackPanel>("Dots");
            for (int i = 0; i < Views.Length; i++)
            {
                var scale = new ScaleTransform(1, 1);
                var image = new Image { Source = Picture(Views[i][0]), Stretch = Stretch.UniformToFill, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center, Opacity = 0, RenderTransformOrigin = new Point(0.7, 0.45), RenderTransform = scale };
                RenderOptions.SetBitmapScalingMode(image, BitmapScalingMode.HighQuality);
                scenes.Add(image);
                place.Children.Add(image);
                int mine = i;
                var dot = new Button { Style = (Style)window.FindResource("Bar"), MinWidth = 0, Width = 24, Height = 24, Content = new Rectangle { Width = 9, Height = 9, Margin = new Thickness(-12, 0, -12, 0), RenderTransformOrigin = new Point(0.5, 0.5), RenderTransform = new RotateTransform(45) } };
                AutomationProperties.SetName(dot, Views[i][1]);
                dot.Click += (s, e) => { Turn(mine); turn.Stop(); if (moving) turn.Start(); };
                dots.Add(dot);
                row.Children.Add(dot);
            }
            Turn(0);
            turn.Tick += (s, e) => Turn((scene + 1) % Views.Length);
            if (!moving) return;
            turn.Start();
            var sky = Get<Canvas>("Sky");
            var random = new Random(7);
            for (int i = 0; i < 26; i++)
            {
                double size = 1.2 + random.NextDouble() * 2.2, x = 420 + random.NextDouble() * 700, y = 180 + random.NextDouble() * 460;
                var mote = new Ellipse { Width = size, Height = size, Fill = new SolidColorBrush(i % 3 == 0 ? Color.FromRgb(0xA9, 0xD8, 0xFF) : Color.FromRgb(0xFF, 0xDE, 0x9E)), Opacity = 0 };
                var move = new TranslateTransform();
                mote.RenderTransform = move;
                Canvas.SetLeft(mote, x);
                Canvas.SetTop(mote, y);
                sky.Children.Add(mote);
                var time = new Duration(TimeSpan.FromSeconds(7 + random.NextDouble() * 9));
                var late = TimeSpan.FromSeconds(random.NextDouble() * 9);
                move.BeginAnimation(TranslateTransform.YProperty, new DoubleAnimation(0, -90 - random.NextDouble() * 120, time) { RepeatBehavior = RepeatBehavior.Forever, BeginTime = late });
                move.BeginAnimation(TranslateTransform.XProperty, new DoubleAnimation(0, -30 + random.NextDouble() * 60, time) { RepeatBehavior = RepeatBehavior.Forever, BeginTime = late });
                var glow = new DoubleAnimationUsingKeyFrames { Duration = time, RepeatBehavior = RepeatBehavior.Forever, BeginTime = late };
                glow.KeyFrames.Add(new LinearDoubleKeyFrame(0, KeyTime.FromPercent(0)));
                glow.KeyFrames.Add(new LinearDoubleKeyFrame(0.75, KeyTime.FromPercent(0.35)));
                glow.KeyFrames.Add(new LinearDoubleKeyFrame(0, KeyTime.FromPercent(1)));
                mote.BeginAnimation(UIElement.OpacityProperty, glow);
            }
        }

        void Turn(int next)
        {
            if (next == scene) return;
            for (int i = 0; i < scenes.Count; i++)
            {
                double to = i == next ? 1 : 0;
                if (moving && scene >= 0) scenes[i].BeginAnimation(UIElement.OpacityProperty, new DoubleAnimation(to, TimeSpan.FromSeconds(1.2)));
                else scenes[i].Opacity = to;
                ((Rectangle)dots[i].Content).Fill = new SolidColorBrush(i == next ? Color.FromRgb(0xF3, 0xCC, 0x7F) : Color.FromArgb(0x70, 0xD5, 0xDC, 0xEE));
            }
            if (moving)
            {
                var grow = new DoubleAnimation(1.0, 1.07, TimeSpan.FromSeconds(11));
                var scale = (ScaleTransform)scenes[next].RenderTransform;
                scale.BeginAnimation(ScaleTransform.ScaleXProperty, grow);
                scale.BeginAnimation(ScaleTransform.ScaleYProperty, grow);
            }
            scene = next;
            Write(Get<TextBlock>("SceneTitle"), Views[next][1]);
            Write(Get<TextBlock>("SceneText"), Views[next][2]);
        }

        // ---- the one line that says what is happening, and the buttons that go with it

        void Show(string title, string text, string main, Action onMain, string side, Action onSide)
        {
            track.Visibility = Visibility.Collapsed;
            window.TaskbarItemInfo.ProgressState = TaskbarItemProgressState.None;
            Write(status, title);
            Write(detail, text);
            first.Content = main;
            first.IsEnabled = true;
            onFirst = onMain;
            second.Visibility = side == null ? Visibility.Collapsed : Visibility.Visible;
            second.Content = side;
            onSecond = onSide;
            options.IsEnabled = true;
        }

        void Busy(string title, string text, double part)
        {
            Write(status, title);
            Write(detail, text);
            first.Content = part < 0 ? "확인하는 중" : (part * 100).ToString("0", CultureInfo.InvariantCulture) + "%";
            first.IsEnabled = false;
            second.Visibility = Visibility.Collapsed;
            options.IsEnabled = false;
            track.Visibility = part < 0 ? Visibility.Collapsed : Visibility.Visible;
            progress.ScaleX = Math.Max(0, part);
            window.TaskbarItemInfo.ProgressState = part < 0 ? TaskbarItemProgressState.Indeterminate : TaskbarItemProgressState.Normal;
            window.TaskbarItemInfo.ProgressValue = Math.Max(0, part);
        }

        void Refresh()
        {
            watch.Stop();
            Condition c = setup.Look();
            string number = (setup.Newer ? setup.Had : setup.Version).Split('+')[0];
            if (c == Condition.Ready) Show("모험을 떠날 준비가 됐습니다.", "버전 " + number + "  ·  누르면 공식 런처가 열립니다.", "게임 시작", Play, null, null);
            else if (c == Condition.Missing) Show("설치할 준비가 됐습니다.", "모드와 Fabric이 이 파일에 모두 들어 있습니다. 설치가 끝나면 공식 런처가 열립니다.", "설치하고 시작", Play, null, null);
            else if (setup.Had == setup.Version) Show("설치 파일 일부가 빠졌거나 바뀌었습니다.", "빠진 파일만 다시 넣습니다. 저장한 세계는 그대로 남습니다.", "고치고 시작", Play, null, null);
            else Show("새 버전이 들어 있습니다.", "버전 " + setup.Had.Split('+')[0] + " → " + number + "  ·  저장한 세계는 그대로 남습니다.", "업데이트하고 시작", Play, null, null);
        }

        // ---- what the buttons do

        void Tell(double part, string what)
        {
            window.Dispatcher.BeginInvoke(new Action(() => Busy(what, "잠시만 기다려 주세요.", part)));
        }

        async Task Put()
        {
            Busy("설치를 시작합니다.", "잠시만 기다려 주세요.", 0);
            await Task.Run(() => setup.Install(Tell));
            await window.Dispatcher.InvokeAsync(() => { }, DispatcherPriority.Background);
        }

        async void Play()
        {
            watch.Stop();
            await Try(async () =>
            {
                Busy("확인하는 중입니다.", "", -1);
                if (!setup.Trial && Setup.Official() == null)
                {
                    Show("마인크래프트 공식 런처가 없습니다.", "공식 런처를 설치하고 마인크래프트를 구매한 계정으로 로그인한 뒤, 다시 확인을 눌러 주세요.", "공식 런처 받기", () => Guard(() => Process.Start(GetOfficial)), "다시 확인", Play);
                    return;
                }
                if (setup.Look() != Condition.Ready) await Put();
                if (!setup.HasList)
                {
                    setup.Launch();
                    Show("공식 런처에 한 번 로그인해 주세요.", "공식 런처를 처음 쓰는 컴퓨터입니다. 방금 연 공식 런처에서 로그인하면 여기서 이어집니다.", "공식 런처 다시 열기", () => Guard(setup.Launch), "취소", Refresh);
                    watch.Start();
                    return;
                }
                if (setup.IsOpen)
                {
                    Show("공식 런처가 켜져 있습니다.", "목록에 Aetherfall을 넣으려면 잠시 닫아야 합니다. 로그인이나 내려받기가 끝난 뒤 눌러 주세요. 닫고 나면 다시 열어 드립니다.", "닫고 계속", CloseFirst, "취소", Refresh);
                    return;
                }
                await Go();
            });
        }

        async void CloseFirst()
        {
            await Try(async () =>
            {
                Busy("공식 런처를 닫는 중입니다.", "", -1);
                if (!await Task.Run(() => setup.Close()))
                {
                    Show("공식 런처가 아직 켜져 있습니다.", "공식 런처 창의 X를 눌러 직접 닫은 뒤 계속을 눌러 주세요.", "계속", Play, "취소", Refresh);
                    return;
                }
                await Go();
            });
        }

        async Task Go()
        {
            Busy("공식 런처를 여는 중입니다.", "", -1);
            await Task.Run(() => { setup.Enlist(); setup.Launch(); });
            Show("공식 런처를 열었습니다.", "왼쪽 아래에 AETHERFALL이 골라져 있는지 보고 플레이를 누르세요. 첫 실행은 게임 파일을 받느라 몇 분 걸릴 수 있습니다.", "다시 열기", () => Guard(setup.Launch), "처음으로", Refresh);
        }

        async void Fix()
        {
            await Try(async () =>
            {
                await Put();
                Show("설치 파일을 모두 확인했습니다.", "잘못된 파일이 있었다면 바로잡았습니다.", "게임 시작", Play, null, null);
            });
        }

        void AskRemove()
        {
            Show("Aetherfall을 제거할까요?", "모드와 공식 런처의 항목을 지웁니다. 저장한 세계, 설정, 직접 넣은 모드는 남겨 둡니다.", "제거", async () =>
            {
                await Try(async () =>
                {
                    Busy("제거하는 중입니다.", "", -1);
                    if (setup.IsOpen && !await Task.Run(() => setup.Close()))
                    {
                        Show("공식 런처가 아직 켜져 있습니다.", "공식 런처를 닫은 뒤 다시 제거를 눌러 주세요.", "확인", Refresh, null, null);
                        return;
                    }
                    await Task.Run(() => setup.Remove());
                    Show("제거했습니다.", "저장한 세계는 " + setup.Game + " 폴더에 남아 있습니다.", "다시 설치", Play, null, null);
                });
            }, "취소", Refresh);
        }

        async Task Try(Func<Task> work)
        {
            Exception wrong = null;
            try { await work(); }
            catch (Exception e) { wrong = e; }
            if (wrong != null) Explain(wrong);
        }

        void Guard(Action work)
        {
            try { work(); }
            catch (Exception e) { Explain(e); }
        }

        void Explain(Exception e)
        {
            setup.Log(e.ToString());
            var known = e as Trouble;
            if (known != null) Show(known.Message, known.Advice, "다시 시도", Play, "취소", Refresh);
            else if (e is IOException || e is UnauthorizedAccessException)
                Show("파일을 바꿀 수 없습니다.", "게임이 켜져 있으면 끈 뒤 다시 시도해 주세요. 백신이 막았다면 이 프로그램을 허용해 주세요.", "다시 시도", Play, "취소", Refresh);
            else Show("예상하지 못한 문제가 생겼습니다.", e.Message.Trim() + "  자세한 내용은 게임 폴더의 launcher.log에 적어 두었습니다.", "다시 시도", Play, "취소", Refresh);
        }

        void Settings(bool open)
        {
            panel.Visibility = open ? Visibility.Visible : Visibility.Collapsed;
            if (open) { Shaders(); Get<Button>("Back").Focus(); } else options.Focus();
        }

        void Shaders()
        {
            int now = setup.Shader;
            showing = true;
            for (int i = 0; i < 3; i++) Get<RadioButton>("Shader" + i).IsChecked = i == now;
            showing = false;
            Write(Get<TextBlock>("ShaderNote"), (now == Setup.OwnShader ? "직접 고른 " + setup.ShaderName + "을(를) 쓰고 있습니다."
                : now == Setup.LightShader ? "그림자와 부드러운 빛을 가볍게 더합니다. (MakeUp Ultra Fast)"
                : now == Setup.RichShader ? "빛과 물, 벽돌의 요철까지 모두 살립니다. (Photon)"
                : "셰이더 없이 가장 빠르게 실행합니다.") + (now == Setup.UsualShader || now == Setup.OwnShader ? " 게임 안에서는 K로 켜고 끕니다." : " 이 컴퓨터에는 " + (Setup.UsualShader == Setup.RichShader ? "고화질을" : "가볍게를") + " 권합니다."));
        }

        void Heap()
        {
            heap.Text = setup.Memory + " GB";
            Write(Get<TextBlock>("HeapNote"), "이 컴퓨터의 메모리는 " + Setup.Installed() + "GB이고, " + Setup.UsualMemory + "GB를 권합니다. 다음에 게임 시작을 누를 때 적용됩니다.");
            Get<Button>("Less").IsEnabled = setup.Memory > Setup.LeastMemory;
            Get<Button>("More").IsEnabled = setup.Memory < Setup.MostMemory;
        }

        static void Folder(string path)
        {
            Directory.CreateDirectory(path);
            Process.Start("explorer.exe", "\"" + path + "\"");
        }

        // ---- start

        void Save(string file)
        {
            var root = (FrameworkElement)window.Content;
            var picture = new RenderTargetBitmap((int)root.ActualWidth, (int)root.ActualHeight, 96, 96, PixelFormats.Pbgra32);
            picture.Render(root);
            var png = new PngBitmapEncoder();
            png.Frames.Add(BitmapFrame.Create(picture));
            using (var s = File.Create(file)) png.Save(s);
        }

        /// <summary>For checks only: another folder instead of the real one, and no window or a picture of it.</summary>
        static string Option(string[] args, string name)
        {
            int at = Array.IndexOf(args, name);
            return at >= 0 && at + 1 < args.Length ? args[at + 1] : null;
        }

        [STAThread]
        static int Main(string[] args)
        {
            string root = Option(args, "--root"), quiet = Option(args, "--quiet"), shot = Option(args, "--shot");
            if (root != null) root = System.IO.Path.GetFullPath(root);
            bool only;
            using (var one = new Mutex(true, "Local\\AetherfallLauncher" + (root ?? "").Replace('\\', '/').ToLowerInvariant(), out only))
            {
                if (!only) return 0;
                Setup setup = null;
                try
                {
                    setup = new Setup(root);
                    if (quiet != null && root != null)
                    {
                        if (quiet == "install") { setup.Install((a, b) => { }); setup.Enlist(); }
                        else if (quiet == "remove") setup.Remove();
                        return (int)setup.Look();
                    }
                    var app = new Application();
                    var shell = new Shell(setup);
                    if (shot != null)
                    {
                        int view;
                        if (int.TryParse(Option(args, "--view"), out view)) { shell.Turn(view); shell.scenes[view].BeginAnimation(UIElement.OpacityProperty, null); shell.scenes[view].Opacity = 1; }
                        if (Array.IndexOf(args, "--panel") >= 0) shell.Settings(true);
                        var wait = new DispatcherTimer { Interval = TimeSpan.FromSeconds(1.6) };
                        wait.Tick += (s, e) => { wait.Stop(); shell.Save(shot); shell.window.Close(); };
                        wait.Start();
                    }
                    return app.Run(shell.window);
                }
                catch (Exception e)
                {
                    if (setup != null) setup.Log(e.ToString());
                    if (quiet == null) MessageBox.Show(e.Message, "Aetherfall", MessageBoxButton.OK, MessageBoxImage.Error);
                    return 9;
                }
            }
        }
    }
}
