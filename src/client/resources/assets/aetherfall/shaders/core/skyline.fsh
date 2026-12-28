#version 330

#moj_import <minecraft:fog.glsl>

uniform sampler2D Lightmap;

in vec3 at;
in vec4 tint;
in float mist;

out vec4 fragColor;

// a town too far away for its blocks to be loaded, seen through the air in between
void main() {
    float far = length(at.xz);
    float edge = smoothstep(FogRenderDistanceEnd * 0.80, FogRenderDistanceEnd * 1.04, far);
    float weather = linear_fog_value(length(at), FogEnvironmentalStart, FogEnvironmentalEnd);
    float alpha = edge * (1.0 - smoothstep(1350.0, 1650.0, far)) * (1.0 - smoothstep(0.75, 1.0, weather));
    if (alpha <= 0.004) {
        discard;
    }
    vec3 day = texture(Lightmap, vec2(0.5, 15.5) / 16.0).rgb;
    float haze = mix(0.34, 0.90, smoothstep(120.0, 1400.0, far));
    haze = max(max(haze, weather), mist);
    vec3 c = mix(tint.rgb * tint.rgb * 0.35 + tint.rgb * 0.65, vec3(1.0), 0.03) * day;
    c = mix(c, FogColor.rgb, haze);
    float night = 1.0 - clamp(dot(day, vec3(0.34)), 0.0, 1.0);
    c += tint.a * vec3(1.0, 0.70, 0.34) * night * (1.0 - haze) * 2.4;
    fragColor = vec4(c, alpha);
}