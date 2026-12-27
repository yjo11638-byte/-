#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <aetherfall:foe.glsl>

uniform sampler2D Dusk;

in vec3 place;
in vec2 reach;
in float spherical;

out vec4 fragColor;

void main() {
    vec4 q = Shade * vec4(place, 1.0);
    vec2 c = q.xy * 0.5 + 0.5;
    float turn = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) * 6.2832, dark = 0.0;
    vec2 a = vec2(cos(turn), sin(turn)) * Size.y;
    float far = length(reach);
    for (int i = 0; i < 12; i++) {
        float r = sqrt((float(i) + 0.5) / 12.0) * (3.0 + 7.0 * far);
        float t = float(i) * 2.39996;
        vec2 o = vec2(cos(t), sin(t)) * r;
        dark += texture(Dusk, c + vec2(o.x * a.x - o.y * a.y, o.x * a.y + o.y * a.x)).r > q.z + 0.0015 ? 1.0 : 0.0;
    }
    dark /= 12.0;
    // the dark right under a body, whatever the lamp does
    float under = exp(-far * far * 14.0) * 0.45;
    float alpha = max(dark * 0.62 * smoothstep(1.0, 0.55, far), under) * Lamp.w;
    alpha *= 1.0 - linear_fog_value(spherical, FogEnvironmentalStart, FogEnvironmentalEnd) * FogColor.a;
    fragColor = vec4(0.012, 0.012, 0.02, alpha);
}