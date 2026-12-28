# Packs the mod, Fabric and the launcher window into one Aetherfall.exe with the C# compiler that is part of Windows.
#   -Jar     the finished mod, e.g. build\libs\aetherfall-0.9.0+26.2.jar
#   -Fabric  a folder in maven layout with fabric-loader, fabric-api, sponge-mixin and the five asm jars
#   -Extra   a folder with the released files of Sodium, Iris, Photon and MakeUp Ultra Fast for 26.2, unchanged; photon.ps1 adjusts Photon
#   -Out     where the exe goes
param([Parameter(Mandatory=$true)][string]$Jar,[Parameter(Mandatory=$true)][string]$Fabric,[Parameter(Mandatory=$true)][string]$Extra,[Parameter(Mandatory=$true)][string]$Out)
$ErrorActionPreference='Stop'
$here=Split-Path $MyInvocation.MyCommand.Path; $u=New-Object Text.UTF8Encoding $false
Add-Type -AssemblyName System.IO.Compression.FileSystem
$work=Join-Path ([IO.Path]::GetTempPath()) ('aetherfall-pack-'+[Guid]::NewGuid().ToString('N')); New-Item -ItemType Directory $work | Out-Null
try {
 function Read-Entry($zip,$name){ $z=[IO.Compression.ZipFile]::OpenRead($zip); try { $e=$z.GetEntry($name); if(!$e){ throw "$name is missing in $zip" }; $r=New-Object IO.StreamReader $e.Open(),([Text.Encoding]::UTF8); try { $r.ReadToEnd() } finally { $r.Close() } } finally { $z.Dispose() } }
 function Get-Sum($file,$kind){ (Get-FileHash $file -Algorithm $kind).Hash.ToLowerInvariant() }
 function Get-Extra($like){ $f=@(Get-ChildItem $Extra -File -Filter $like); if($f.Count -ne 1){ throw "$($f.Count) files like $like in $Extra" }; $f[0] }
 $sodium=Get-Extra 'sodium-fabric-*.jar'; $iris=Get-Extra 'iris-fabric-*.jar'; $from=Get-Extra 'photon_v*.zip'; $light=Get-Extra 'MakeUp*.zip'
 $null=& "$here\photon.ps1" -From $from.FullName -To "$work\Aetherfall-Photon-$(($from.BaseName -split '_v')[1]).zip"; $rich=Get-Item "$work\Aetherfall-Photon-*.zip"
 $Fabric=(Resolve-Path $Fabric).Path; $Jar=(Resolve-Path $Jar).Path
 $mod=Read-Entry $Jar 'fabric.mod.json' | ConvertFrom-Json; $version=$mod.version; $id='Aetherfall-26.2'
 $loader=Get-ChildItem $Fabric -Recurse -Filter 'fabric-loader-*.jar' | Select-Object -First 1; $api=Get-ChildItem $Fabric -Recurse -Filter 'fabric-api-*.jar' | Select-Object -First 1
 $list=(Read-Entry $loader.FullName 'fabric-installer.json' | ConvertFrom-Json)
 $libs=@($list.libraries.common)+@($list.libraries.client)+@([pscustomobject]@{name="net.fabricmc:fabric-loader:$($loader.Directory.Name)";url='https://maven.fabricmc.net/';sha1=(Get-Sum $loader.FullName SHA1);sha256=(Get-Sum $loader.FullName SHA256);size=$loader.Length}) | Where-Object { $_ }
 $time=$loader.LastWriteTimeUtc.ToString('yyyy-MM-ddTHH:mm:sszzz',[Globalization.CultureInfo]::InvariantCulture)
 $run=[ordered]@{id=$id;inheritsFrom='26.2';releaseTime=$time;time=$time;type='release';mainClass=$list.mainClass.client;arguments=[ordered]@{game=@();jvm=@('-DFabricMcEmu= net.minecraft.client.main.Main ')};libraries=@($libs)}
 [IO.File]::WriteAllText("$work\run.json",(($run | ConvertTo-Json -Depth 8).Replace("`r`n","`n")),$u)

 $mixin=Get-ChildItem $Fabric -Recurse -Filter 'sponge-mixin-*.jar' | Select-Object -First 1; $rule="`n`n"+('=' * 78)+"`n"
 $text="Aetherfall $version`n$($mod.license) - $($mod.authors -join ', ')`n`n"+(Read-Entry $Jar 'META-INF/THIRD_PARTY_NOTICES.txt')
 $text+=$rule+"$($loader.Name) (https://github.com/FabricMC/fabric-loader)`n`n"+(Read-Entry $loader.FullName 'LICENSE_fabric-loader')
 $text+=$rule+"$($api.Name) (https://github.com/FabricMC/fabric)`n`n"+(Read-Entry $api.FullName 'LICENSE-fabric-api')
 $text+=$rule+"$($mixin.Name) (https://github.com/FabricMC/Mixin)`n`n"+(Read-Entry $mixin.FullName 'LICENSE.txt')
 $text+=$rule+"asm, asm-analysis, asm-commons, asm-tree, asm-util (https://asm.ow2.io)`n`n"+[IO.File]::ReadAllText("$here\asm-license.txt")
 $text+=$rule+"$($sodium.Name) (https://github.com/CaffeineMC/sodium)`n`n"+(Read-Entry $sodium.FullName 'LICENSE.md')
 $text+=$rule+"$($iris.Name) (source code: https://github.com/IrisShaders/Iris)`nGNU Lesser General Public License, version 3; the text follows below. Released file, unchanged; it carries its own copies of`nantlr4-runtime (https://github.com/antlr/antlr4), glsl-transformer (https://github.com/IrisShaders/glsl-transformer) and jcpp (https://github.com/shevek/jcpp).`n"
 $text+=$rule+"$($light.Name) by XavierFST (https://github.com/javiergcim/MakeUpUltraFast)`nGNU Lesser General Public License, version 3 or later; the text follows below. Released file, unchanged.`n"
 $text+=$rule+"$($rich.Name) by SixthSurge (https://github.com/sixthsurge/photon)`nChanged for this modpack: other defaults and a later fog at the edge of sight, listed in CHANGES_AETHERFALL.txt inside.`nNot to be handed out on Modrinth or CurseForge without the author's permission.`n`n"+(Read-Entry $rich.FullName 'LICENSE')
 $text+=$rule+[IO.File]::ReadAllText("$here\lgpl-3.0.txt")+$rule+[IO.File]::ReadAllText("$here\gpl-3.0.txt")
 [IO.File]::WriteAllText("$work\LICENSES.txt",$text.Replace("`r`n","`n").Replace("`n","`r`n"),$u)

 $parts=New-Object Collections.Generic.List[object]
 foreach($l in $libs){ $g,$a,$v=$l.name.Split(':'); $path="$($g.Replace('.','/'))/$a/$v/$a-$v.jar"; $file=Join-Path $Fabric $path.Replace('/','\')
  if(!(Test-Path -LiteralPath $file)){ throw "missing: $path" }; if((Get-Sum $file SHA1) -ne $l.sha1){ throw "damaged: $path" }; $parts.Add(@($file,"libraries/$path")) }
 $parts.Add(@($api.FullName,"Aetherfall/mods/$($api.Name)")); $parts.Add(@($Jar,"Aetherfall/mods/$(Split-Path $Jar -Leaf)")); $parts.Add(@($sodium.FullName,"Aetherfall/mods/$($sodium.Name)")); $parts.Add(@($iris.FullName,"Aetherfall/mods/$($iris.Name)")); $parts.Add(@($light.FullName,"Aetherfall/shaderpacks/$($light.Name)")); $parts.Add(@($rich.FullName,"Aetherfall/shaderpacks/$($rich.Name)"))
 $parts.Add(@("$work\LICENSES.txt",'Aetherfall/LICENSES.txt')); $parts.Add(@("$work\run.json","versions/$id/$id.json"))
 $lines=@($version,$id); $res=@(); $i=0
 foreach($p in $parts){ $lines+="p$i|$($p[1])|$((Get-Item -LiteralPath $p[0]).Length)|$(Get-Sum $p[0] SHA1)"; $res+="/resource:`"$($p[0])`",p$i"; $i++ }
 [IO.File]::WriteAllText("$work\parts.txt",(($lines -join "`n")+"`n"),$u)

 $fw="$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319"; $num=($version -split '\+')[0]
 [IO.File]::WriteAllText("$work\Number.cs","[assembly: System.Reflection.AssemblyVersion(`"$num.0`")]`n[assembly: System.Reflection.AssemblyFileVersion(`"$num.0`")]`n[assembly: System.Reflection.AssemblyInformationalVersion(`"$version`")]`n",$u)
 $lineup=@('/nologo','/target:winexe','/optimize+','/platform:anycpu','/codepage:65001','/warn:4','/warnaserror+',"/win32icon:`"$here\art\aetherfall.ico`"","/win32manifest:`"$here\app.manifest`"","/out:`"$work\Aetherfall.exe`"")
 $lineup+='PresentationFramework.dll','PresentationCore.dll','WindowsBase.dll' | ForEach-Object { "/reference:`"$fw\WPF\$_`"" }; $lineup+='System.dll','System.Core.dll','System.Xml.dll','System.Xaml.dll' | ForEach-Object { "/reference:`"$fw\$_`"" }
 $lineup+=$res; $lineup+="/resource:`"$work\parts.txt`",parts.txt","/resource:`"$here\Window.xaml`",Window.xaml"
 $lineup+='logo.png','entry.png','scene0.jpg','scene1.jpg','scene2.jpg' | ForEach-Object { "/resource:`"$here\art\$_`",$_" }
 $lineup+='Json.cs','Setup.cs','Shell.cs' | ForEach-Object { "`"$here\$_`"" }; $lineup+="`"$work\Number.cs`""
 [IO.File]::WriteAllLines("$work\pack.rsp",$lineup,$u)
 $said=& "$fw\csc.exe" "/noconfig" "@$work\pack.rsp"; if($LASTEXITCODE){ throw (($said | Select-Object -First 25) -join "`n") }
 New-Item -ItemType Directory $Out -Force | Out-Null; Copy-Item "$work\Aetherfall.exe" $Out -Force
 "Aetherfall.exe $version $([math]::Round((Get-Item "$Out\Aetherfall.exe").Length/1MB,1)) MB, $($parts.Count) files inside"
} finally { Remove-Item $work -Recurse -Force }
