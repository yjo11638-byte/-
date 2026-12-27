#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <aetherfall:foe.glsl>

uniform sampler2D Paint;
uniform sampler2D Relief;
uniform sampler2D Ember;
uniform sampler2D Dusk;
uniform sampler2D Lightmap;

in vec2 uv;
in vec3 place;
in vec3 local;
in vec3 normal;
in vec4 tangent;
in vec2 stuff;
in float spherical;
in float cylindrical;

out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float cloud(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

// a dim hall as polished steel sees it: cold light from high windows, warm fire near the ground
vec3 hall(vec3 d, float rough, vec3 lamp, vec3 tone) {
    float up = d.y * 0.5 + 0.5;
    vec3 c = mix(vec3(0.10, 0.075, 0.055), vec3(0.22, 0.27, 0.36), smoothstep(0.25, 0.95, up));
    float wide = mix(0.10, 0.75, rough);
    c += vec3(1.5, 1.7, 2.1) * smoothstep(wide, 0.0, distance(d, normalize(vec3(-0.45, 0.80, 0.40)))) * (1.0 - 0.6 * rough);
    c += vec3(1.5, 0.95, 0.50) * smoothstep(wide, 0.0, abs(d.y + 0.05)) * 0.20;
    return c * lamp + tone * 0.05 * smoothstep(0.7, 0.0, up);
}

float shadow(vec3 n) {
    vec4 q = Shade * vec4(place + n * Size.x * 0.006, 1.0);
    vec2 c = q.xy * 0.5 + 0.5;
    if (c.x < 0.0 || c.y < 0.0 || c.x > 1.0 || c.y > 1.0) {
        return 1.0;
    }
    float turn = hash(vec3(gl_FragCoord.xy, 7.0)) * 6.2832, lit = 0.0;
    vec2 a = vec2(cos(turn), sin(turn)) * Size.y;
    for (int i = 0; i < 8; i++) {
        float r = sqrt((float(i) + 0.5) / 8.0) * 2.6;
        float t = float(i) * 2.39996;
        vec2 o = vec2(cos(t), sin(t)) * r;
        lit += texture(Dusk, c + vec2(o.x * a.x - o.y * a.y, o.x * a.y + o.y * a.x)).r <= q.z + 0.0022 ? 1.0 : 0.0;
    }
    return lit / 8.0;
}

void main() {
    float burn = 0.0;
#ifdef DISSOLVE
    float grain = cloud(local * 9.0) * 0.6 + cloud(local * 27.0) * 0.4;
    float left = grain * 0.86 + 0.14 * clamp(1.0 - local.y * 0.4, 0.0, 1.0) - (1.0 - Lamp.w) * 1.05;
    if (left < 0.0) {
        discard;
    }
    burn = smoothstep(0.10, 0.0, left) * step(Lamp.w, 0.995);
#endif
    vec3 base = pow(texture(Paint, uv).rgb, vec3(2.2));
    vec3 relief = texture(Relief, uv).rgb;
    // plates that overlap were painted black between them, the real shadow does the rest
    float ao = 0.36 + 0.64 * relief.b;
    vec3 N = normalize(normal) * (gl_FrontFacing ? 1.0 : -1.0);
    vec3 T = normalize(tangent.xyz - N * dot(tangent.xyz, N));
    vec3 B = cross(N, T) * tangent.w;
    vec2 t = relief.rg * 2.0 - 1.0;
    vec3 bump = normalize(T * t.x + B * t.y + N * sqrt(max(0.04, 1.0 - dot(t, t))));
    vec3 V = normalize(-place);
    float metal = stuff.x, rough = clamp(stuff.y, 0.16, 1.0);
    // far away the fine relief turns into roughness instead of glitter
    vec3 dx = dFdx(bump), dy = dFdy(bump);
    rough = sqrt(clamp(rough * rough + min(0.22, 0.5 * (dot(dx, dx) + dot(dy, dy))), 0.02, 1.0));

    vec3 lamp = pow(texture(Lightmap, clamp(Lamp.xy + 0.03125, vec2(0.03125), vec2(0.96875))).rgb, vec3(2.2));
    lamp = max(lamp, vec3(0.20, 0.21, 0.24));
    vec3 tone = pow(Tone.rgb, vec3(2.2));
    vec3 f0 = mix(vec3(0.045), base * 1.15 + 0.02, metal);
    vec3 skin = base * (1.0 - 0.62 * metal);
    float nv = max(dot(bump, V), 0.02);

    // the light of the hall
    vec3 color = skin * mix(vec3(0.30, 0.26, 0.23), vec3(0.66, 0.72, 0.84), bump.y * 0.5 + 0.5) * lamp * ao * 1.15;

    // one strong lamp high above, with a real shadow
    vec3 L = normalize(Key.xyz), H = normalize(L + V);
    float nl = max(dot(bump, L), 0.0) * smoothstep(-0.05, 0.15, dot(N, L));
    float lit = nl > 0.0 ? shadow(N) : 0.0;
    float nh = max(dot(bump, H), 0.0), a2 = rough * rough * rough * rough;
    float ggx = a2 / (3.1416 * pow(nh * nh * (a2 - 1.0) + 1.0, 2.0));
    float k = (rough + 1.0) * (rough + 1.0) * 0.125;
    float vis = 0.25 / ((nl * (1.0 - k) + k) * (nv * (1.0 - k) + k));
    vec3 fres = f0 + (1.0 - f0) * pow(1.0 - max(dot(H, V), 0.0), 5.0);
    color += (skin * 0.95 + fres * min(ggx * vis, 14.0) * 1.3) * nl * lit * lamp * vec3(2.75, 2.45, 2.05) * mix(0.55, 1.0, ao);

    // what the metal mirrors
    vec3 R = reflect(-V, bump);
    vec3 edge = f0 + (max(vec3(1.0 - rough), f0) - f0) * pow(1.0 - nv, 5.0);
    color += hall(R, rough, lamp, tone) * edge * ao * mix(0.60, 1.0, lit) * 2.1;

    // cold light from behind cuts the figure out of the dark, in rage it takes the colour of its power
    float rim = pow(1.0 - max(dot(N, V), 0.0), 3.2) * smoothstep(-0.35, 0.55, bump.y + 0.25);
    color += rim * ao * mix(vec3(0.34, 0.42, 0.56) * (0.4 + lamp), tone * 2.4, 0.22 + 0.40 * Tone.w) * (0.55 + 0.5 * base + 0.5 * metal);

    // fire inside
    float beat = 0.86 + 0.14 * sin(Key.w * (2.1 + 2.4 * Tone.w) + Size.z + local.y * 2.4);
    vec3 fire = pow(texture(Ember, uv).rgb, vec3(2.2));
    color += fire * (3.4 + 3.2 * Tone.w) * beat;
    // rage breaks the shell open: thin burning veins that creep over plate and cloth
    if (Tone.w > 0.01) {
        vec3 q = local + 0.07 * vec3(cloud(local * 5.0), cloud(local * 5.0 + 9.0), cloud(local * 5.0 + 17.0));
        float ridge = abs(cloud(q * 6.5 + Size.z) - 0.5), fine = fwidth(ridge) * 1.2;
        float vein = smoothstep(0.026 + fine, 0.0, ridge) * (0.026 / (0.026 + fine * 0.6));
        float alive = smoothstep(0.44, 0.66, cloud(local * 1.9 + vec3(0.0, -Key.w * 0.22, Size.z)));
        color += tone * (vein * 4.2 + smoothstep(0.075, 0.0, ridge) * 0.30) * alive * Tone.w * beat;
        color += tone * pow(1.0 - relief.b, 3.0) * 0.018 * Tone.w * beat;
    }

    color = mix(color, vec3(1.0, 0.10, 0.06) * (0.35 + dot(color, vec3(0.5))), Lamp.z * 0.42);
    color += tone * burn * 7.0 + vec3(1.0, 0.8, 0.5) * pow(burn, 4.0) * 3.0;

    color *= 1.12;
    color = clamp(color * (2.51 * color + 0.03) / (color * (2.43 * color + 0.59) + 0.14), 0.0, 1.0);
    color = pow(color, vec3(1.0 / 2.2));
    float haze = total_fog_value(spherical, cylindrical, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    // fire burns through the fog for longer
    haze *= 1.0 - 0.45 * clamp(dot(fire, vec3(0.6)), 0.0, 1.0);
    fragColor = vec4(mix(color, FogColor.rgb, haze), 1.0);
}