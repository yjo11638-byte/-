#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Lightmap;

in vec3 at;
in vec3 spot;
in vec4 tint;
in float mist;
in vec2 seen;

out vec4 fragColor;

float speck(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

// The tone curve Timothy Lottes described: bright things bend towards white instead of being cut off
vec3 tone(vec3 c) {
    const float a = 1.5, d = 0.91, most = 8.0, mid = 0.26, out_ = 0.32;
    float ma = pow(most, a), mad = pow(most, a * d), ia = pow(mid, a), iad = pow(mid, a * d);
    float b = (ma * out_ - ia) / ((mad - iad) * out_), e = (mad * ia - ma * iad * out_) / ((mad - iad) * out_);
    return pow(c, vec3(a)) / (pow(c, vec3(a * d)) * b + e);
}

// What a shader pack would have made of these walls. TextureMat[1].xyz: way to sun or moon, [2].xyz: its colour, [2].w: how
// much of a night it is, [3].xyz: colour of the sky, [0].zw: how dark walls to the east and to the south were painted
vec3 shone() {
    vec3 n = normalize(cross(dFdx(at), dFdy(at)));
    n = dot(n, at) > 0.0 ? -n : n;
    vec3 a = abs(n);
    float painted = a.y > 0.6 ? 1.0 : a.x > a.z ? TextureMat[0].z : TextureMat[0].w;
    vec3 c = pow(tint.rgb / painted, vec3(3.0)) * 1.05;
    // single blocks are not known here, but no wall is one flat sheet
    float size = max(max(fwidth(spot.x), fwidth(spot.y)), fwidth(spot.z));
    c *= 1.0 + (speck(floor(spot - n * 0.02)) - 0.5) * 0.34 * (1.0 - smoothstep(0.35, 1.3, size));
    float sun = max(dot(n, TextureMat[1].xyz), 0.0) * seen.x;
    float sky = seen.y * (0.62 + 0.38 * n.y);
    vec3 light = TextureMat[2].xyz * sun + TextureMat[3].xyz * sky + TextureMat[2].xyz * 0.07 * seen.y * (1.0 - n.y);
    return pow(tone(c * light), vec3(1.0 / 2.2));
}

// a town whose blocks are not there: too far away and seen through the air in between, or still being loaded.
// ColorModulator.w: 1 where real blocks are missing. TextureMat[0].x: 1 when a shader pack has already painted sky and air
void main() {
    float far = length(at.xz);
    float weather = linear_fog_value(length(at), FogEnvironmentalStart, FogEnvironmentalEnd);
    if (TextureMat[0].x > 0.5) {
        // packs measure the end of sight as something between a circle and a square
        vec2 p = abs(at.xz);
        float reach = pow(p.x * p.x * p.x + p.y * p.y * p.y, 1.0 / 3.0) / FogRenderDistanceEnd;
        float alpha = max(smoothstep(0.76, 0.85, reach), ColorModulator.w) * (1.0 - smoothstep(1350.0, 1650.0, far)) * (1.0 - smoothstep(0.75, 1.0, weather));
        if (alpha <= 0.004) {
            discard;
        }
        float haze = mix(0.05, 0.88, smoothstep(140.0, 1450.0, far));
        haze = max(max(haze, mist * 0.8) * smoothstep(FogRenderDistanceEnd * 0.45, FogRenderDistanceEnd, far), weather);
        // lamps shine in the colour of what they hang on
        vec3 lamps = tint.a * (tint.rgb * tint.rgb * 0.75 + vec3(0.16, 0.08, 0.02)) * mix(0.30, 1.50, TextureMat[2].w);
        fragColor = vec4(shone() + lamps, alpha * (1.0 - haze));
        return;
    }
    float edge = smoothstep(FogRenderDistanceEnd * 0.80, FogRenderDistanceEnd * 1.04, far);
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
    fragColor = vec4(mix(c, FogColor.rgb, haze) + lamps * (1.0 - haze), alpha);
}
