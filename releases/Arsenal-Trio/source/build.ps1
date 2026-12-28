param([string]$Jdk = $env:JAVA_HOME, [string]$Game = "$env:APPDATA\.minecraft", [string]$FabricVersion = "fabric-loader-0.20.1-26.2")
$ErrorActionPreference = 'Stop'
if (!$Jdk -or !(Test-Path "$Jdk\bin\javac.exe")) { throw 'Pass -Jdk with the path of a JDK 25.' }
$meta = Get-Content -Raw "$Game\versions\26.2\26.2.json" | ConvertFrom-Json
$libs = foreach ($l in $meta.libraries) { $p = Join-Path "$Game\libraries" $l.downloads.artifact.path; if ((Test-Path -LiteralPath $p) -and $p -notmatch 'natives-') { $p } }
$fm=Get-Content "$Game/versions/$FabricVersion/$FabricVersion.json" -Raw | ConvertFrom-Json
$fl=@(foreach($lib in $fm.libraries){
    $g,$a,$v=$lib.name.Split(':')
    if ($g -in 'org.ow2.asm','net.fabricmc') {
        (Resolve-Path "$Game/libraries/$($g.Replace('.','/'))/$a/$v/$a-$v.jar").Path
    }
})
$cp = ($fl + @("$Game\versions\26.2\26.2.jar") + $libs) -join ';'
$tmp = Join-Path ([IO.Path]::GetTempPath()) ('lancer-' + [guid]::NewGuid().ToString('N').Substring(0, 8))
$cls = New-Item -ItemType Directory "$tmp\c" -Force; $res = New-Item -ItemType Directory "$tmp\r\assets\lancer" -Force
$src = (Get-ChildItem "$PSScriptRoot/lancer/*.java","$PSScriptRoot/swordmaster/*.java").FullName
# argument file: the class path is longer than a command line may be
$enc = New-Object Text.UTF8Encoding $false
[IO.File]::WriteAllLines("$tmp\args.txt", [string[]](@('-proc:none','--release', '25', '-encoding', 'UTF-8', '-XDsuppressNotes', '-d', ('"' + $cls.FullName.Replace('\', '/') + '"'), '-cp', ('"' + $cp.Replace('\', '/') + '"')) + ($src | ForEach-Object { '"' + $_.Replace('\', '/') + '"' })), $enc)
try {
    & "$Jdk\bin\javac.exe" "@$tmp\args.txt"
    if ($LASTEXITCODE) { throw 'Compilation failed' }
    & "$Jdk/bin/jar.exe" --create --file "$PSScriptRoot/Arsenal-26.2.jar" -C $PSScriptRoot fabric.mod.json -C $PSScriptRoot trio.json -C $cls.FullName . -C "$PSScriptRoot/unpack" assets
    if ($LASTEXITCODE) {throw "pack failed"}
} finally { Write-Output $tmp }
