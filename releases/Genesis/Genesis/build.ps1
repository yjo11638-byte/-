param([string]$Jdk=$env:JAVA_HOME, [string]$Game="$env:APPDATA\.minecraft")
$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
if (!$Jdk) {throw 'Pass -Jdk path-to-jdk-25'}
$Jdk=(Resolve-Path -LiteralPath $Jdk).Path
$meta=Get-Content -Raw "$Game\versions\26.2\26.2.json" | ConvertFrom-Json
$libs=foreach ($lib in $meta.libraries) {
  $p=Join-Path "$Game\libraries" $lib.downloads.artifact.path
  if ((Test-Path -LiteralPath $p) -and ($p -notmatch 'natives-windows-(arm64|x86)')) {$p}
}
$cp=(@("$Game\versions\26.2\26.2.jar")+$libs) -join ';'
$cache=Join-Path ([System.IO.Path]::GetTempPath()) ("genesis-build-"+[guid]::NewGuid())
New-Item -ItemType Directory -Path $cache | Out-Null
$src=Get-ChildItem -Path src\genesis\*.java | ForEach-Object FullName
& "$Jdk\bin\javac.exe" --release 25 -encoding UTF-8 -d $cache -classpath "$cp" $src
if ($LASTEXITCODE) {throw "Compilation failed"}
"Premain-Class: genesis.Weave" | Set-Content "$cache\manifest.mf" -Encoding ascii
& "$Jdk\bin\jar.exe" --create --file Genesis-26.2.jar --manifest "$cache\manifest.mf" -C "$cache" genesis -C . assets
if ($LASTEXITCODE) {throw "Jar creation failed"}
Get-Item Genesis-26.2.jar | Select-Object Name,Length
