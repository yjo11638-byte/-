#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <aetherfall:foe.glsl>

uniform sampler2D Paint;
uniform sampler2D Relief;
uniform sampler2D Ember;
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

// people belong to the street they stand in: the same light as everything around them, only rounder and softer
void main() {
    vec3 base = texture(Paint, uv).rgb;
    vec3 relief = texture(Relief, uv).rgb;
    float ao = mix(0.66, 1.0, relief.b);
    vec3 N = normalize(normal) * (gl_FrontFacing ? 1.0 : -1.0);
    vec3 T = normalize(tangent.xyz - N * dot(tangent.xyz, N));
    vec3 B = cross(N, T) * tangent.w;
    vec2 t = (relief.rg * 2.0 - 1.0) * 0.8;
    vec3 bump = normalize(T * t.x + B * t.y + N * sqrt(max(0.04, 1.0 - dot(t, t))));
    vec3 V = normalize(-place), L = normalize(Key.xyz), H = normalize(L + V);
    float metal = stuff.x, rough = clamp(stuff.y, 0.12, 1.0);
    vec3 lamp = texture(Lightmap, clamp(Lamp.xy + 0.03125, vec2(0.03125), vec2(0.96875))).rgb;
    // faces stay readable at night
    lamp = vec3(0.17, 0.17, 0.21) + lamp * vec3(0.85, 0.85, 0.82);

    float lit = smoothstep(0.0, 1.0, dot(bump, L) * 0.5 + 0.5);
    vec3 shade = mix(vec3(0.60, 0.58, 0.64), vec3(1.06, 1.04, 1.00), lit);
    // a little light comes back from the ground
    shade += vec3(0.07, 0.06, 0.045) * max(0.0, -bump.y);
    vec3 color = base * shade * ao;

    // metal carries sky and ground, everything smooth has a small bright spot
    float nv = max(dot(bump, V), 0.0);
    vec3 R = reflect(-V, bump);
    vec3 hall = mix(vec3(0.42, 0.37, 0.32), vec3(1.05, 1.10, 1.18), smoothstep(-0.25, 0.55, R.y + rough * 0.15 * lit));
    color = mix(color, base * hall * (0.75 + 0.45 * lit) * ao, metal * 0.75);
    float gloss = pow(max(dot(bump, H), 0.0), mix(160.0, 6.0, sqrt(rough))) * (1.0 - rough) * (1.0 - rough);
    color += mix(vec3(0.75), base * 1.6, metal) * gloss * smoothstep(0.0, 0.3, lit) * 0.9;
    // and the sky draws a fine line around them
    color += vec3(0.16, 0.18, 0.21) * pow(1.0 - nv, 3.5) * smoothstep(-0.2, 0.6, bump.y) * ao;

    color *= lamp;
    vec3 fire = texture(Ember, uv).rgb;
    color = max(color, fire * (0.92 + 0.08 * sin(Key.w * 2.3 + place.x)));
    color = mix(color, vec3(1.0, 0.25, 0.2) * (0.4 + dot(color, vec3(0.4))), Lamp.z * 0.45);
    float haze = total_fog_value(spherical, cylindrical, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    fragColor = vec4(mix(clamp(color, 0.0, 1.0), FogColor.rgb, haze), 1.0);
}
