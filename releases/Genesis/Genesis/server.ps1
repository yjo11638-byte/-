param(
    [Parameter(Mandatory=$true)][string]$ServerJar,
    [string]$ServerDir,
    [string]$Jdk=$env:JAVA_HOME,
    [ValidateRange(1,128)][int]$MemoryGB=4,
    [switch]$PrepareOnly
)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$agent=(Resolve-Path -LiteralPath (Join-Path $PSScriptRoot 'Genesis-26.2.jar')).ProviderPath
$bundle=(Resolve-Path -LiteralPath $ServerJar).ProviderPath
if (!$ServerDir) { $ServerDir=Split-Path -LiteralPath $bundle }
$ServerDir=(Resolve-Path -LiteralPath $ServerDir).ProviderPath
if (!(Test-Path -LiteralPath $ServerDir -PathType Container)) { throw 'Expected a server directory.' }

# Pin the exact vanilla distribution. Never execute or unpack an unknown bundle.
$expected='CDACDFB25898DE5E4B4B0E5DDCC2722F77067E46605709C2D886C000EBB63EC5'
if ((Get-FileHash -LiteralPath $bundle -Algorithm SHA256).Hash -ne $expected) {
    throw 'Use the official Minecraft Java 26.2 server.jar. Distribution SHA-256 mismatch.'
}
$cacheName='.genesis-26.2'
$cache=Join-Path $ServerDir $cacheName
if (!(Test-Path -LiteralPath $cache)) { [void][IO.Directory]::CreateDirectory($cache) }
if ((Get-Item -LiteralPath $cache -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) {
    throw 'Use an ordinary cache directory.'
}

# The vanilla bundler normally isolates Minecraft in a child classloader.
# Use the identical library order in one system classloader with our Java agent.
$archive=[IO.Compression.ZipFile]::OpenRead($bundle)
$jars=[System.Collections.Generic.List[string]]::new()
try {
    foreach ($group in @('libraries','versions')) {
        $reader=[IO.StreamReader]::new($archive.GetEntry("META-INF/$group.list").Open())
        try { $lines=$reader.ReadToEnd().Trim() -split "\r?\n" } finally { $reader.Dispose() }
        foreach ($line in $lines) {
            $fields=$line -split "\t"
            $leaf=[IO.Path]::GetFileName($fields[2])
            if ($leaf -notmatch '^[a-zA-Z0-9._+-]+\.jar$') { throw 'Unexpected archive entry.' }
            $name='{0:D2}-{1}' -f $jars.Count,$leaf
            $file=Join-Path $cache $name
            if (!(Test-Path -LiteralPath $file)) {
                $entry=$archive.GetEntry("META-INF/$group/" + $fields[2])
                [IO.Compression.ZipFileExtensions]::ExtractToFile($entry,$file,$false)
            }
            if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $fields[0]) {
                throw "Local jar failed verification: $file"
            }
            $jars.Add("$cacheName/$name")
        }
    }
} finally { $archive.Dispose() }
if ($jars.Count -ne 40) { throw 'Incomplete 26.2 server classpath.' }

# Relative ASCII args also work when the user's directories contain spaces or Hangul.
$argsFile=Join-Path $cache 'server.args'
$body=@('-cp',($jars -join ';'),'net.minecraft.server.Main','nogui') -join [Environment]::NewLine
if (!(Test-Path -LiteralPath $argsFile)) {
    [IO.File]::WriteAllText($argsFile,$body,[Text.Encoding]::ASCII)
} elseif ([IO.File]::ReadAllText($argsFile) -cne $body) {
    throw "Unexpected Java arguments at $argsFile"
}
Write-Host "GENESIS 26.2: verified $($jars.Count) server jars under $cache"
if ($PrepareOnly) { return }
if (!$Jdk) { throw 'Pass -Jdk path-to-jdk-25 or set JAVA_HOME.' }
$java=(Resolve-Path -LiteralPath (Join-Path $Jdk 'bin\java.exe')).ProviderPath
Push-Location -LiteralPath $ServerDir
try {
    & $java "-Xmx$($MemoryGB)G" --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED "-javaagent:$agent" "@$cacheName/server.args"
    if ($LASTEXITCODE) { throw "Server exited with code $LASTEXITCODE" }
} finally { Pop-Location }
