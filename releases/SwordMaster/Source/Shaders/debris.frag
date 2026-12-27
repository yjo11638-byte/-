#include common.glsl
// Rocks torn from the ground (their colour is the block they came from), aura crystals and splinters of broken space.
in vec3 P, N, R;
in vec4 C;
flat in vec4 M;
in float layer;
out vec4 o;
uniform int kind;            // 0 rock, 1 crystal, 2 shard of space
uniform vec3 tint, sunDir, sunCol, skyCol, groundCol;
uniform float gain, seed, drain, dim;
uniform sampler2D src;

void main() {
    vec3 v = normalize(eye - P), n = normalize(N); if (dot(n, v) < 0.) n = -n;
    float nv = sat(dot(n, v)), rim = pow(1. - nv, 3.);
    if (kind == 0) {
        vec4 k = nz(R * .8 + seed), m = nz(R * 2.7 + seed);
        vec3 base = tint * (.55 + .65 * k.r) * (.8 + .4 * m.r) * C.a;
        vec3 c = base * (sunCol * sat(dot(n, sunDir)) + mix(groundCol, skyCol, .5 + .5 * n.y));
        float vein = smoothstep(.05, .0, abs(k.b - .5)) * smoothstep(.35, .7, m.b);
        c = mix(c, vec3(lum(c)), drain) * dim;
        o = vec4(c + (ramp(.42) * rim * .55 + ramp(.6) * vein * 2.2 + ramp(.35) * sat(-n.y) * .25) * gain, 1.);
        return;
    }
    vec2 u = gl_FragCoord.xy / res; vec3 h = normalize(v + sunDir);
    if (kind == 1) {
        float in_ = nz(R * 1.3 + seed + vec3(0., time * .12, 0.)).r, facet = pow(sat(dot(n, h)), 60.);
        vec3 c = ramp(sat(.30 + .45 * in_ + .4 * rim)) * (.35 + 1.4 * rim + .9 * in_ * in_) + PEAK * facet * 1.8;
        o = vec4(c * gain, 1.); return;
    }
    // a splinter still shows the place it was broken from, bent and tinted
    vec2 bend = (clip * vec4(n, 0.)).xy * .045 / max(length(P - eye) * .06, 1.);
    vec3 back = textureLod(src, clamp(u + bend, .002, .998), 0.).rgb; float edge = smoothstep(.62, 1., 1. - C.a) + rim;
    o = vec4(mix(back * vec3(.62, .85, 1.12) + ramp(.3) * .05, ramp(.7) * 1.8, sat(edge * .55)) + PEAK * pow(sat(dot(n, h)), 90.) * 2., 1.) * vec4(vec3(1.), gain);
}
