# Makes the shader pack that comes with the launcher out of the author's own file (photon_v1.4.zip by SixthSurge).
# The licence allows changed copies as part of a modpack, but not on Modrinth or CurseForge; it travels along inside.
param([Parameter(Mandatory)][string]$From,[Parameter(Mandatory)][string]$To,[string[]]$Also=@())
$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.IO.Compression,System.IO.Compression.FileSystem
$u=New-Object Text.UTF8Encoding $false
# name=value for numbers and words, name=on or name=off for switches
$want=@(
 'COLORED_LIGHTS=on','WATER_CAUSTICS=on','BLOCK_ENTITY_SHADOWS=on','AIR_FOG_COLORED_LIGHT_SHAFTS=on','NORMAL_MAPPING=on','DIRECTIONAL_LIGHTMAPS=on',
 'shadowMapResolution=3072','shadowDistance=128.0','GALAXY=on','LPV_VL_STEPS=12','LPV_VL_INTENSITY_OVERWORLD=0.45',
 'GRADE_CONTRAST=1.05','GRADE_SATURATION=1.10','GRADE_ORANGE_SAT_BOOST=0.05','BLOOM_INTENSITY=1.15',
 'WATER_WAVE_ITERATIONS=5','SSR_INTERSECTION_STEPS_SMOOTH=24','AIR_FOG_MIE_DENSITY_MORNING=0.0018','AIR_FOG_MIE_DENSITY_EVENING=0.0025',
 'BLOCKLIGHT_I=1.30','MOON_I=2.80','SKYLIGHT_I=1.20','CAVE_LIGHTING_I=1.60','GRADE_BRIGHTNESS=1.06')+$Also
$in=[IO.Compression.ZipFile]::OpenRead($From); if(Test-Path $To){ Remove-Item $To -Force }; $out=[IO.Compression.ZipFile]::Open($To,'Create')
$missing=@()
try {
 foreach($e in $in.Entries){
  if($e.FullName.EndsWith('/')){ continue }
  $r=$e.Open(); $m=New-Object IO.MemoryStream; $r.CopyTo($m); $r.Dispose(); $bytes=$m.ToArray()
  if($e.FullName -eq 'shaders/settings.glsl'){
   $t=$u.GetString($bytes)
   foreach($w in $want){
    $n,$v=$w.Split('='); $x=[regex]::Escape($n)
    if($v -eq 'on'){ $p="(?m)^(\s*)(//\s*)?#define $x\b(?=\s*(//.*)?$)"; $y="`${1}#define $n" }
    elseif($v -eq 'off'){ $p="(?m)^(\s*)(//\s*)?#define $x\b(?=\s*(//.*)?$)"; $y="`${1}//#define $n" }
    else { $p="(?m)^(\s*(?:#define|const (?:int|float))\s+$x\s*(?:=\s*)?)[^\s;/]+"; $y="`${1}$v" }
    $q=[regex]$p; if($q.Matches($t).Count -lt 1){ $missing+=$n } else { $t=$q.Replace($t,$y,1) }
   }
   $bytes=$u.GetBytes($t)
  }
  if($e.FullName -eq 'shaders/include/fog/simple_fog.glsl'){
   # the far view of the towns takes over where sight ends, so this fog can stay close to the edge
   $t=$u.GetString($bytes); $a='fog = exp2(-8.0 * pow8(fog));'; if(!$t.Contains($a)){ $missing+='border fog' }; $bytes=$u.GetBytes($t.Replace($a,'fog = exp2(-8.0 * sqr(pow8(fog)));'))
  }
  if($e.FullName -eq 'shaders/shaders.properties'){
   # the fields of the giants carry this rainfall; nothing else does
   $t=$u.GetString($bytes); $q=[regex]'(?m)^uniform\.float\.biome_humidity[^\r\n]*'; if(!$q.IsMatch($t)){ $missing+='mood' }
   $bytes=$u.GetBytes($q.Replace($t,"`$0`nuniform.float.aether_mood = if(rainfall > 0.4320 && rainfall < 0.4322, 1.0, 0.0)",1))
  }
  if($e.FullName -eq 'shaders/include/sky/sky.glsl'){
   $t=$u.GetString($bytes).Replace("`r`n","`n")
   $mood=@"
uniform float aether_mood;
uniform vec3 skyColor;
uniform vec3 fogColor;

// The fields of the giants have a sky of their own: its colours come from the biome, the light and the clouds from here.
vec3 aether_sky(vec3 radiance, vec3 ray_dir, float own) {
    if (aether_mood < 0.5) return radiance;
    vec3 edge = srgb_eotf_inv(fogColor) * rec709_to_working_color;
    vec3 top = srgb_eotf_inv(skyColor) * rec709_to_working_color;
    vec3 hue = mix(edge, top, sqrt(clamp01(ray_dir.y * 1.15)));
    float light = dot(radiance, luminance_weights);
    vec3 want = hue * (0.9 * light / max(dot(hue, luminance_weights), 0.012) + own);
    return mix(radiance, want, 0.82);
}

vec3 draw_sun(vec3 ray_dir) {
    float nu = dot(ray_dir, sun_dir);

    // Limb darkening model from
"@
   foreach($p in @(@("vec3 draw_sun(vec3 ray_dir) {`n    float nu = dot(ray_dir, sun_dir);`n`n    // Limb darkening model from`n",$mood.Replace("`r`n","`n")+"`n"),@("    sky += atmosphere;`n","    sky *= 1.0 - 0.5 * aether_mood;`n    sky += aether_sky(atmosphere, ray_dir, 0.75);`n"),@('    sky += clouds_and_aurora.rgb; // Scattering','    sky += aether_sky(clouds_and_aurora.rgb, ray_dir, 0.0); // Scattering'))){ if(!$t.Contains($p[0])){ $missing+='sky' }; $t=$t.Replace($p[0],$p[1]) }
   $bytes=$u.GetBytes($t)
  }
  $k=$out.CreateEntry($e.FullName,'Optimal'); $k.LastWriteTime=$e.LastWriteTime; $h=$k.Open(); $h.Write($bytes,0,$bytes.Length); $h.Dispose()
 }
 $k=$out.CreateEntry('CHANGES_AETHERFALL.txt'); $k.LastWriteTime=[DateTimeOffset]'2026-12-28T00:00:00Z'; $h=$k.Open()
 $bytes=$u.GetBytes("Photon Shaders 1.4 by SixthSurge, changed for the Aetherfall modpack. See LICENSE.`nNot allowed on Modrinth or CurseForge without the author's permission.`nThe original: https://github.com/sixthsurge/photon`n`nOther defaults:`n"+(($want | ForEach-Object { "  $_" }) -join "`n")+"`nThe fog at the edge of sight begins later (shaders/include/fog/simple_fog.glsl).`nIn the boss fields the sky follows the colours of the biome (shaders/include/sky/sky.glsl, shaders/shaders.properties).`n"); $h.Write($bytes,0,$bytes.Length); $h.Dispose()
} finally { $out.Dispose(); $in.Dispose() }
if($missing){ throw "not found in the pack: $($missing -join ', ')" }
"made $(Split-Path $To -Leaf) $([math]::Round((Get-Item $To).Length/1MB,2)) MB"