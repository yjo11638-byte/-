#include common.glsl
// Glow spreads through a chain of half-size buffers. mode 0: bright pass, 1: down, 2: up (added over the finer level).
in vec2 uv;
out vec4 o;
uniform sampler2D src;
uniform vec2 texel;
uniform int mode;
uniform float gain;
vec3 s(vec2 d) { return textureLod(src, uv + d * texel, 0.).rgb; }
void main() {
    if (mode == 2) {
        vec3 c = s(vec2(0.)) * 4. + (s(vec2(1., 0.)) + s(vec2(-1., 0.)) + s(vec2(0., 1.)) + s(vec2(0., -1.))) * 2. + s(vec2(1.)) + s(vec2(-1.)) + s(vec2(1., -1.)) + s(vec2(-1., 1.));
        o = vec4(c / 16. * gain, 0.); return;
    }
    vec3 a = s(vec2(-1.)), b = s(vec2(1., -1.)), c = s(vec2(-1., 1.)), d = s(vec2(1.)), e = s(vec2(0.));
    if (mode == 0) {
        // energy is blue and beyond the display range; ordinary daylight must not glow
        vec4 w = 1. / (1. + vec4(lum(a), lum(b), lum(c), lum(d))); vec3 m = (a * w.x + b * w.y + c * w.z + d * w.w) / (w.x + w.y + w.z + w.w); m = min(mix(m, e, .2), vec3(24.));
        float top = max(m.r, max(m.g, m.b)), k = smoothstep(.92, 1.9, top + .30 * max(0., m.b - m.r * 1.6)); o = vec4(m * k, 1.); return;
    }
    vec3 f = s(vec2(-2., 0.)) + s(vec2(2., 0.)) + s(vec2(0., -2.)) + s(vec2(0., 2.));
    o = vec4(e * .20 + (a + b + c + d) * .14 + f * .06, 1.);
}
