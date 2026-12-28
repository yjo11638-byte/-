#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Lightmap;

in vec3 at;
in vec4 tint;
in float mist;

out vec4 fragColor;

// a town whose blocks are not there: too far away and seen through the air in between, or still being loaded.
// ColorModulator.w: 1 where real blocks are missing. TextureMat[0].x: 1 when a shader pack has already painted sky and air
void main() {
    float far = length(at.xz);
    float edge = smoothstep(FogRenderDistanceEnd * 0.80, FogRenderDistanceEnd * 1.04, far);
    float weather = linear_fog_value(length(at), FogEnvironmentalStart, FogEnvironmentalEnd);
    float alpha = max(edge, ColorModulator.w) * (1.0 - smoothstep(1350.0, 1650.0, far)) * (1.0 - smoothstep(0.75, 1.0, weather));
    if (alpha <= 0.004) {
        discard;
    }
    vec3 day = texture(Lightmap, vec2(0.5, 15.5) / 16.0).rgb;
    float haze = mix(0.34, 0.90, smoothstep(120.0, 1400.0, far));
    // inside the loaded circle the air is as clear as around real blocks
    haze = max(max(haze, mist) * smoothstep(FogRenderDistanceEnd * 0.45, FogRenderDistanceEnd, far), weather);
    vec3 c = mix(tint.rgb * tint.rgb * 0.35 + tint.rgb * 0.65, vec3(1.0), 0.03) * day;
    float night = 1.0 - clamp(dot(day, vec3(0.34)), 0.0, 1.0);
    vec3 lamps = tint.a * vec3(1.0, 0.70, 0.34) * night * 2.4;
    if (TextureMat[0].x > 0.5) {
        fragColor = vec4(c + lamps, alpha * (1.0 - haze));
    } else {
        fragColor = vec4(mix(c, FogColor.rgb, haze) + lamps * (1.0 - haze), alpha);
    }
}