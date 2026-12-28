using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using Microsoft.Win32;

namespace Aetherfall.Launcher
{
    /// <summary>Something the player can put right; the message is shown as it is.</summary>
    sealed class Trouble : Exception
    {
        public readonly string Advice;
        public Trouble(string what, string advice) : base(what) { Advice = advice; }
    }

    enum Condition { Missing, Outdated, Ready }

    /// <summary>
    /// Puts the mod, Fabric and an entry for the official Minecraft launcher in place. Signing in, Java and the game
    /// itself stay with the official launcher: this program never sees an account.
    /// </summary>
    sealed class Setup
    {
        sealed class Part
        {
            public string Resource, Target, Sha1;
            public long Size;
        }

        const string Entry = "aetherfall";
        const string Store = "Microsoft.4297127D64EC6";
        const string StoreApp = "shell:AppsFolder\\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft";
        const string Flags = "-Xms2G -Xmx{0}G -XX:+UseCompactObjectHeaders -XX:+AlwaysPreTouch -XX:+UseStringDeduplication -XX:+UseZGC";
        static readonly string[] Lists = { "launcher_profiles.json", "launcher_profiles_microsoft_store.json" };

        public readonly string Root, Game, Version, VersionId;
        /// <summary>Set when another folder than the real one is used: the official launcher is then left alone.</summary>
        public readonly bool Trial;
        readonly List<Part> parts = new List<Part>();
        readonly Dictionary<string, string> notes = new Dictionary<string, string>();

        public Setup(string root)
        {
            Trial = root != null;
            Root = root ?? Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), ".minecraft");
            Game = Path.Combine(Root, "Aetherfall");
            string[] lines = Encoding.UTF8.GetString(Resource("parts.txt")).Split(new[] { '\n' }, StringSplitOptions.RemoveEmptyEntries);
            Version = lines[0].Trim();
            VersionId = lines[1].Trim();
            foreach (string line in lines.Skip(2))
            {
                string[] f = line.Trim().Split('|');
                parts.Add(new Part { Resource = f[0], Target = f[1], Size = long.Parse(f[2], CultureInfo.InvariantCulture), Sha1 = f[3] });
            }
            Recall();
        }

        // ---- what is in the exe

        static Stream Open(string name)
        {
            Stream s = Assembly.GetExecutingAssembly().GetManifestResourceStream(name);
            if (s == null) throw new Trouble("실행 파일이 온전하지 않습니다.", "파일을 다시 내려받아 주세요.");
            return s;
        }

        public static byte[] Resource(string name)
        {
            using (Stream s = Open(name))
            using (var m = new MemoryStream()) { s.CopyTo(m); return m.ToArray(); }
        }

        string Place(string target) { return Path.Combine(Root, target.Replace('/', Path.DirectorySeparatorChar)); }

        // ---- notes kept between runs

        string NotesFile { get { return Path.Combine(Game, "launcher.ini"); } }

        void Recall()
        {
            try
            {
                if (!File.Exists(NotesFile)) return;
                foreach (string line in File.ReadAllLines(NotesFile, Encoding.UTF8))
                {
                    int cut = line.IndexOf('=');
                    if (cut > 0) notes[line.Substring(0, cut)] = line.Substring(cut + 1);
                }
            }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
        }

        void Keep()
        {
            Directory.CreateDirectory(Game);
            File.WriteAllLines(NotesFile, notes.Select(n => n.Key + "=" + n.Value).ToArray(), new UTF8Encoding(false));
        }

        public void Log(string text)
        {
            try
            {
                Directory.CreateDirectory(Game);
                File.AppendAllText(Path.Combine(Game, "launcher.log"), DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss ", CultureInfo.InvariantCulture) + text + Environment.NewLine, new UTF8Encoding(false));
            }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
        }

        // ---- memory

        [StructLayout(LayoutKind.Sequential)]
        sealed class MemoryStatus
        {
            public uint Length = 64, Load;
            public ulong Total, Free, TotalPage, FreePage, TotalVirtual, FreeVirtual, Extended;
        }

        [DllImport("kernel32.dll", SetLastError = true)]
        static extern bool GlobalMemoryStatusEx([In, Out] MemoryStatus status);

        public static int Installed()
        {
            var m = new MemoryStatus();
            return GlobalMemoryStatusEx(m) ? (int)Math.Round(m.Total / 1073741824.0) : 8;
        }

        public const int LeastMemory = 3;
        public static int MostMemory { get { return Math.Max(4, Math.Min(16, Installed() - 4)); } }
        public static int UsualMemory { get { int ram = Installed(); return ram >= 24 ? 8 : ram >= 12 ? 6 : 4; } }

        public int Memory
        {
            get
            {
                string text;
                int gb;
                if (!notes.TryGetValue("memory", out text) || !int.TryParse(text, NumberStyles.None, CultureInfo.InvariantCulture, out gb)) gb = UsualMemory;
                return Math.Max(LeastMemory, Math.Min(MostMemory, gb));
            }
            set
            {
                notes["memory"] = Math.Max(LeastMemory, Math.Min(MostMemory, value)).ToString(CultureInfo.InvariantCulture);
                if (Directory.Exists(Game)) Keep();
            }
        }

        // ---- shaders

        public const int NoShader = 0, LightShader = 1, RichShader = 2, OwnShader = 3;

        string ShaderFile { get { return Path.Combine(Game, "config", "iris.properties"); } }

        string Pack(int which)
        {
            string start = which == RichShader ? "Aetherfall-Photon" : "MakeUp";
            return Path.GetFileName(parts.First(p => p.Target.Contains("/shaderpacks/") && Path.GetFileName(p.Target).StartsWith(start, StringComparison.OrdinalIgnoreCase)).Target);
        }

        /// <summary>Memory of the best graphics card, in GB; 0 when Windows does not say.</summary>
        static double GraphicsMemory()
        {
            double most = 0;
            try
            {
                using (RegistryKey cards = Registry.LocalMachine.OpenSubKey(@"SYSTEM\CurrentControlSet\Control\Class\{4d36e968-e325-11ce-bfc1-08002be10318}"))
                    if (cards != null)
                        foreach (string name in cards.GetSubKeyNames().Where(n => n.Length == 4))
                            try
                            {
                                using (RegistryKey card = cards.OpenSubKey(name))
                                {
                                    object size = card == null ? null : card.GetValue("HardwareInformation.qwMemorySize");
                                    if (size is long) most = Math.Max(most, (long)size / 1073741824.0);
                                }
                            }
                            catch (System.Security.SecurityException) { }
            }
            catch (System.Security.SecurityException) { }
            catch (UnauthorizedAccessException) { }
            catch (IOException) { }
            return most;
        }

        public static int UsualShader { get { return GraphicsMemory() >= 5 ? RichShader : LightShader; } }

        /// <summary>
        /// Shaders are on from the start. Versions before 0.11 left them off, so that is made up for once; from then on whoever
        /// switches them off or picks another pack is left alone. A pack of ours that has a new name is followed.
        /// </summary>
        void Shine(string before)
        {
            string name = ShaderName;
            bool ours = name.Length == 0 || name == Pack(LightShader) || name == Pack(RichShader) || (before ?? "").Split('|').Contains(name);
            if (ours)
            {
                if (Iris("enableShaders") == "true" && name.Length > 0) Shader = name.IndexOf("photon", StringComparison.OrdinalIgnoreCase) >= 0 ? RichShader : LightShader;
                else Shader = notes.ContainsKey("shaders") && File.Exists(ShaderFile) ? NoShader : UsualShader;
            }
            notes["shaders"] = "chosen";
        }

        /// <summary>What Iris will do at the next start. Its own file is asked, because shaders can be switched in the game too.</summary>
        string Iris(string key)
        {
            try
            {
                if (File.Exists(ShaderFile))
                    foreach (string line in File.ReadAllLines(ShaderFile, Encoding.UTF8))
                        if (line.StartsWith(key + "=", StringComparison.Ordinal)) return line.Substring(key.Length + 1).Trim();
            }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
            return null;
        }

        public string ShaderName { get { return Iris("shaderPack") ?? ""; } }

        public int Shader
        {
            get
            {
                string name = ShaderName;
                if (Iris("enableShaders") != "true" || name.Length == 0) return NoShader;
                return name == Pack(LightShader) ? LightShader : name == Pack(RichShader) ? RichShader : OwnShader;
            }
            set
            {
                var want = new Dictionary<string, string> { { "enableShaders", value == NoShader ? "false" : "true" } };
                // switched off, a pack stays chosen, so that the key in the game has something to switch on
                if (value != NoShader) want["shaderPack"] = Pack(value);
                else if (!File.Exists(Path.Combine(Game, "shaderpacks", ShaderName))) want["shaderPack"] = Pack(UsualShader);
                bool first = !File.Exists(ShaderFile);
                // a newer Iris would ask for a newer Sodium; both come with this launcher
                if (first) want["disableUpdateMessage"] = "true";
                var lines = first ? new List<string>() : File.ReadAllLines(ShaderFile, Encoding.UTF8).ToList();
                foreach (var w in want)
                {
                    int at = lines.FindIndex(x => x.StartsWith(w.Key + "=", StringComparison.Ordinal));
                    if (at < 0) lines.Add(w.Key + "=" + w.Value); else lines[at] = w.Key + "=" + w.Value;
                }
                Directory.CreateDirectory(Path.GetDirectoryName(ShaderFile));
                File.WriteAllLines(ShaderFile, lines.ToArray(), new UTF8Encoding(false));
            }
        }

        // ---- looking

        public Condition Look()
        {
            int there = parts.Count(p => { var f = new FileInfo(Place(p.Target)); return f.Exists && f.Length == p.Size; });
            string had;
            notes.TryGetValue("installed", out had);
            if (there == parts.Count && had == Version || Newer) return Condition.Ready;
            return had != null ? Condition.Outdated : Condition.Missing;
        }

        public string Had { get { string had; return notes.TryGetValue("installed", out had) ? had : null; } }

        /// <summary>A later launcher has been here: this one only opens the game and never puts the older mod back.</summary>
        public bool Newer
        {
            get
            {
                System.Version had, mine;
                return Had != null && System.Version.TryParse(Had.Split('+')[0], out had) && System.Version.TryParse(Version.Split('+')[0], out mine) && had > mine;
            }
        }

        /// <summary>True once the official launcher has been opened on this computer and has written its list.</summary>
        public bool HasList { get { return Lists.Any(n => File.Exists(Path.Combine(Root, n))); } }

        // ---- installing

        static string Hash(string file)
        {
            using (var sha = SHA1.Create())
            using (var s = new FileStream(file, FileMode.Open, FileAccess.Read, FileShare.Read, 1 << 20))
                return BitConverter.ToString(sha.ComputeHash(s)).Replace("-", "").ToLowerInvariant();
        }

        public void Install(Action<double, string> tell)
        {
            Log("install " + Version + " into " + Root);
            long all = parts.Sum(p => p.Size), done = 0;
            bool game = File.Exists(Path.Combine(Root, "versions", "26.2", "26.2.jar"));
            string drive = Path.GetPathRoot(Path.GetFullPath(Root));
            if (drive.Length <= 3)
            {
                long need = game ? 400L << 20 : 1500L << 20;
                if (new DriveInfo(drive).AvailableFreeSpace < need)
                    throw new Trouble("디스크 공간이 모자랍니다.", drive + " 드라이브에 " + (game ? "400MB" : "1.5GB") + " 이상을 비운 뒤 다시 눌러 주세요.");
            }
            var mods = new List<string>();
            var packs = new List<string>();
            foreach (Part p in parts)
            {
                string to = Place(p.Target), name = Path.GetFileName(to);
                string label = p.Target.StartsWith("libraries/", StringComparison.Ordinal) ? "Fabric 설치 중" : p.Target.Contains("/mods/") ? "모드 설치 중" : p.Target.Contains("/shaderpacks/") ? "셰이더 설치 중" : "실행 정보 만드는 중";
                tell((double)done / all, label);
                if (p.Target.Contains("/mods/")) mods.Add(name);
                if (p.Target.Contains("/shaderpacks/")) packs.Add(name);
                if (File.Exists(to) && new FileInfo(to).Length == p.Size && Hash(to) == p.Sha1) { done += p.Size; continue; }
                Unpack(p, to, moved => tell((double)(done + moved) / all, label));
                done += p.Size;
            }
            // Only files this launcher put there itself are ever taken away; the player's other mods stay.
            Sweep("mods", ".jar", mods);
            Sweep("shaderpacks", ".zip", packs);
            string before;
            notes.TryGetValue("shaderpacks", out before);
            Shine(before);
            string options = Path.Combine(Game, "options.txt");
            if (!File.Exists(options) && CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "ko")
                File.WriteAllText(options, "lang:ko_kr\n", new UTF8Encoding(false));
            notes["installed"] = Version;
            notes["mods"] = string.Join("|", mods.ToArray());
            notes["shaderpacks"] = string.Join("|", packs.ToArray());
            Keep();
            Renew();
            tell(1, "설치 완료");
            Log("installed");
        }

        /// <summary>The desktop icon opens a copy of this program; it must not stay behind when the mod moves on.</summary>
        void Renew()
        {
            string me = Assembly.GetExecutingAssembly().Location, copy = Path.Combine(Game, "Aetherfall.exe");
            if (!File.Exists(copy) || string.Equals(me, copy, StringComparison.OrdinalIgnoreCase)) return;
            try { File.Copy(me, copy, true); }
            catch (IOException e) { Log("the copy behind the icon stays old: " + e.Message); }
            catch (UnauthorizedAccessException e) { Log("the copy behind the icon stays old: " + e.Message); }
        }

        /// <summary>Takes away what an earlier version put into this folder and what is not needed any more.</summary>
        void Sweep(string folder, string kind, List<string> keep)
        {
            string old;
            if (!notes.TryGetValue(folder, out old)) return;
            foreach (string name in old.Split('|'))
                if (name.EndsWith(kind, StringComparison.OrdinalIgnoreCase) && name.IndexOfAny(Path.GetInvalidFileNameChars()) < 0 && !keep.Contains(name))
                    File.Delete(Path.Combine(Game, folder, name));
        }

        static void Unpack(Part p, string to, Action<long> moved)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(to));
            string half = to + ".part";
            string hash;
            using (var sha = SHA1.Create())
            {
                using (Stream from = Open(p.Resource))
                using (var file = new FileStream(half, FileMode.Create, FileAccess.Write, FileShare.None, 1 << 16))
                {
                    var buffer = new byte[1 << 18];
                    long sum = 0;
                    int n;
                    while ((n = from.Read(buffer, 0, buffer.Length)) > 0)
                    {
                        file.Write(buffer, 0, n);
                        sha.TransformBlock(buffer, 0, n, null, 0);
                        moved(sum += n);
                    }
                    sha.TransformFinalBlock(buffer, 0, 0);
                }
                hash = BitConverter.ToString(sha.Hash).Replace("-", "").ToLowerInvariant();
            }
            if (hash != p.Sha1)
            {
                File.Delete(half);
                throw new Trouble("실행 파일이 온전하지 않습니다.", "파일을 다시 내려받아 주세요.");
            }
            if (File.Exists(to)) File.Delete(to);
            File.Move(half, to);
        }

        // ---- the entry in the official launcher

        static string Now { get { return DateTime.UtcNow.ToString("yyyy-MM-dd'T'HH:mm:ss.fff'Z'", CultureInfo.InvariantCulture); } }

        /// <summary>Adds our entry, or brings it up to date, and makes it the one used last so that it is already chosen.</summary>
        public void Enlist()
        {
            foreach (string name in Lists) Change(Path.Combine(Root, name), profiles =>
            {
                object found;
                profiles.TryGetValue(Entry, out found);
                var mine = found as Dictionary<string, object> ?? new Dictionary<string, object> { { "created", Now } };
                mine["name"] = "AETHERFALL";
                mine["type"] = "custom";
                mine["icon"] = "data:image/png;base64," + Convert.ToBase64String(Resource("entry.png"));
                mine["lastVersionId"] = VersionId;
                mine["gameDir"] = Game;
                mine["lastUsed"] = Now;
                object args;
                string heap = "-Xmx" + Memory.ToString(CultureInfo.InvariantCulture) + "G";
                string had = mine.TryGetValue("javaArgs", out args) ? args as string : null;
                mine["javaArgs"] = string.IsNullOrWhiteSpace(had) ? string.Format(CultureInfo.InvariantCulture, Flags, Memory)
                    : Regex.IsMatch(had, @"-Xmx\S+") ? Regex.Replace(had, @"-Xmx\S+", heap) : heap + " " + had;
                profiles[Entry] = mine;
                return true;
            });
        }

        void Change(string file, Func<Dictionary<string, object>, bool> change)
        {
            if (!File.Exists(file)) return;
            Dictionary<string, object> all;
            string text = File.ReadAllText(file, Encoding.UTF8);
            try { all = Json.Parse(text) as Dictionary<string, object>; }
            catch (FormatException e) { Log("cannot read " + file + ": " + e.Message); all = null; }
            object value = null;
            if (all == null || all.TryGetValue("profiles", out value) && !(value is Dictionary<string, object>))
                throw new Trouble("공식 런처의 설치 목록을 읽을 수 없습니다.", "공식 런처를 한 번 열었다가 닫은 뒤 다시 눌러 주세요. 목록 파일은 바꾸지 않았습니다.");
            var profiles = value as Dictionary<string, object>;
            if (profiles == null) all["profiles"] = profiles = new Dictionary<string, object>();
            string copy = file + ".before-aetherfall";
            if (!File.Exists(copy)) File.WriteAllText(copy, text, new UTF8Encoding(false));
            if (!change(profiles)) return;
            string half = file + ".aetherfall-part";
            File.WriteAllText(half, Json.Write(all), new UTF8Encoding(false));
            File.Replace(half, file, null);
        }

        // ---- the official launcher itself

        static bool HasStore()
        {
            try
            {
                using (RegistryKey k = Registry.CurrentUser.OpenSubKey(@"Software\Classes\Local Settings\Software\Microsoft\Windows\CurrentVersion\AppModel\Repository\Packages"))
                    return k != null && k.GetSubKeyNames().Any(n => n.StartsWith(Store + "_", StringComparison.OrdinalIgnoreCase));
            }
            catch (System.Security.SecurityException) { return false; }
        }

        static string Classic()
        {
            var places = new List<string>();
            foreach (RegistryView view in new[] { RegistryView.Registry32, RegistryView.Registry64 })
                try
                {
                    using (RegistryKey b = RegistryKey.OpenBaseKey(RegistryHive.LocalMachine, view))
                    using (RegistryKey k = b.OpenSubKey(@"SOFTWARE\Mojang\InstalledProducts\Minecraft Launcher"))
                        if (k != null && k.GetValue("InstallLocation") is string) places.Add((string)k.GetValue("InstallLocation"));
                }
                catch (System.Security.SecurityException) { }
            places.Add(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Minecraft Launcher"));
            places.Add(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Minecraft Launcher"));
            return places.Select(p => Path.Combine(p, "MinecraftLauncher.exe")).FirstOrDefault(File.Exists);
        }

        public static string Official() { return HasStore() ? StoreApp : Classic(); }

        /// <summary>The official launcher's own processes. The game (java) and the Bedrock edition do not count.</summary>
        static List<Process> Running()
        {
            var found = new List<Process>();
            foreach (Process p in Process.GetProcesses())
            {
                bool ours = p.ProcessName == "MinecraftLauncher";
                if (p.ProcessName == "Minecraft")
                {
                    string path = null;
                    try { path = p.MainModule.FileName; }
                    catch (System.ComponentModel.Win32Exception) { }
                    catch (InvalidOperationException) { }
                    ours = path == null || path.IndexOf("Minecraft Launcher", StringComparison.OrdinalIgnoreCase) >= 0 || path.IndexOf(Store, StringComparison.OrdinalIgnoreCase) >= 0;
                }
                if (ours) found.Add(p); else p.Dispose();
            }
            return found;
        }

        public bool IsOpen { get { return !Trial && Running().Count > 0; } }

        /// <summary>Asks the official launcher to close, as its own X button does. It is never forced.</summary>
        public bool Close()
        {
            foreach (Process p in Running())
                try { if (p.MainWindowHandle != IntPtr.Zero) p.CloseMainWindow(); }
                catch (InvalidOperationException) { }
            for (int i = 0; i < 32; i++)
            {
                if (Running().Count == 0) return true;
                Thread.Sleep(250);
            }
            return false;
        }

        public void Launch()
        {
            if (Trial) { Log("trial: the official launcher is not opened"); return; }
            string which = Official();
            Log("open " + which);
            if (which == StoreApp) Process.Start("explorer.exe", StoreApp);
            else Process.Start(new ProcessStartInfo(which) { WorkingDirectory = Path.GetDirectoryName(which), UseShellExecute = true });
        }

        // ---- extras

        static string ShortcutFile { get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "Aetherfall.lnk"); } }

        /// <summary>Keeps a copy of this program in the game folder and points a desktop icon at it.</summary>
        public void Shortcut()
        {
            Directory.CreateDirectory(Game);
            string me = Assembly.GetExecutingAssembly().Location, copy = Path.Combine(Game, "Aetherfall.exe");
            if (!string.Equals(me, copy, StringComparison.OrdinalIgnoreCase)) File.Copy(me, copy, true);
            if (Trial) return;
            Type type = Type.GetTypeFromProgID("WScript.Shell");
            object shell = Activator.CreateInstance(type);
            object link = type.InvokeMember("CreateShortcut", BindingFlags.InvokeMethod, null, shell, new object[] { ShortcutFile });
            Type t = link.GetType();
            t.InvokeMember("TargetPath", BindingFlags.SetProperty, null, link, new object[] { copy });
            t.InvokeMember("WorkingDirectory", BindingFlags.SetProperty, null, link, new object[] { Game });
            t.InvokeMember("Description", BindingFlags.SetProperty, null, link, new object[] { "Aetherfall" });
            t.InvokeMember("Save", BindingFlags.InvokeMethod, null, link, null);
            Marshal.FinalReleaseComObject(link);
            Marshal.FinalReleaseComObject(shell);
        }

        /// <summary>Takes the mod out again. Worlds, settings and mods the player added stay in the game folder.</summary>
        public void Remove()
        {
            Log("remove");
            foreach (string name in Lists) Change(Path.Combine(Root, name), profiles => profiles.Remove(Entry));
            Sweep("mods", ".jar", new List<string>());
            Sweep("shaderpacks", ".zip", new List<string>());
            foreach (Part p in parts.Where(p => p.Target.StartsWith("versions/", StringComparison.Ordinal))) File.Delete(Place(p.Target));
            string version = Path.Combine(Root, "versions", VersionId);
            // The official launcher keeps its own copy of the game next to our file.
            File.Delete(Path.Combine(version, VersionId + ".jar"));
            if (Directory.Exists(version) && !Directory.EnumerateFileSystemEntries(version).Any()) Directory.Delete(version);
            if (!Trial && File.Exists(ShortcutFile)) File.Delete(ShortcutFile);
            notes.Remove("installed");
            notes.Remove("mods");
            notes.Remove("shaderpacks");
            Keep();
        }
    }
}
