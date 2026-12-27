# Builds SwordMaster-26.2.jar from Source/ and Assets/.
# powershell -ExecutionPolicy Bypass -File build.ps1 -Jdk <JDK 25 folder> [-Game <.minecraft folder>] [-Lib <folder with extra jars>]
param([string]$Jdk = $env:JAVA_HOME, [string]$Game = "$env:APPDATA\.minecraft", [string]$Only = '')
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
if (!$Jdk -or !(Test-Path "$Jdk\bin\javac.exe")) { throw 'Pass -Jdk with the path of a JDK 25.' }
$meta = Get-Content -Raw "$Game\versions\26.2\26.2.json" | ConvertFrom-Json
$libs = foreach ($l in $meta.libraries) { $p = Join-Path "$Game\libraries" $l.downloads.artifact.path; if ((Test-Path -LiteralPath $p) -and $p -notmatch 'natives-') { $p } }
$cp = (@("$Game\versions\26.2\26.2.jar") + $libs) -join ';'
$tmp = Join-Path ([IO.Path]::GetTempPath()) ('swordmaster-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
$cls = New-Item -ItemType Directory "$tmp\c" -Force; $res = New-Item -ItemType Directory "$tmp\r\assets\swordmaster" -Force
$src = @(Get-ChildItem "$root\Source\Java\swordmaster\*.java") + @(Get-ChildItem "$root\Source\Network\swordmaster\*.java") | ForEach-Object FullName
if ($Only) { $src = $src | Where-Object { $Only.Split(',') -contains [IO.Path]::GetFileNameWithoutExtension($_) } }
# argument file: the class path is longer than a command line may be
$enc = New-Object Text.UTF8Encoding $false
[IO.File]::WriteAllLines("$tmp\args.txt", [string[]](@('--release', '25', '-encoding', 'UTF-8', '-XDsuppressNotes', '-d', ('"' + $cls.FullName.Replace('\', '/') + '"'), '-cp', ('"' + $cp.Replace('\', '/') + '"')) + ($src | ForEach-Object { '"' + $_.Replace('\', '/') + '"' })), $enc)
try {
    & "$Jdk\bin\javac.exe" "@$tmp\args.txt"
    if ($LASTEXITCODE) { throw 'Compilation failed' }
    if ($Only) { Write-Output "Compiled: $Only"; return }
    Copy-Item "$root\Assets\Models\models.bin", "$root\Assets\Animations\anim.bin", "$root\Assets\Textures\noise64.bin", "$root\Assets\Textures\detail.png" $res
    foreach ($d in 'shaders', 'sounds', 'items', 'models\item', 'textures\item', 'lang') { New-Item -ItemType Directory "$res\$d" -Force | Out-Null }
    Copy-Item "$root\Source\Shaders\*" "$res\shaders"; Copy-Item "$root\Assets\Sounds\*.wav" "$res\sounds"; Copy-Item "$root\Assets\Textures\sword_*.png" "$res\textures\item"; Copy-Item "$root\Assets\Lang\*.json" "$res\lang"
    foreach ($i in 1..3) {
        [IO.File]::WriteAllText("$res\items\sword_$i.json", "{`"model`":{`"type`":`"minecraft:model`",`"model`":`"swordmaster:item/sword_$i`"}}", $enc)
        [IO.File]::WriteAllText("$res\models\item\sword_$i.json", "{`"parent`":`"minecraft:item/handheld`",`"textures`":{`"layer0`":`"swordmaster:item/sword_$i`"}}", $enc)
    }
    [IO.File]::WriteAllText("$tmp\m.mf", "Premain-Class: swordmaster.Weave`nImplementation-Title: Aetherfall Sword Master`nImplementation-Version: 1.0.0-26.2`n", $enc)
    & "$Jdk\bin\jar.exe" --create --file "$root\SwordMaster-26.2.jar" --manifest "$tmp\m.mf" -C "$cls" . -C "$tmp\r" .
    if ($LASTEXITCODE) { throw 'Jar creation failed' }
    Get-Item "$root\SwordMaster-26.2.jar" | ForEach-Object { '{0}  {1:N1} MB' -f $_.Name, ($_.Length / 1MB) }
} finally { Remove-Item -LiteralPath $tmp -Recurse -Force }
