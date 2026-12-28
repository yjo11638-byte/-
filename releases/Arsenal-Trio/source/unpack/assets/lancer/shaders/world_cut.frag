#include common.glsl
// The world itself is cut. A real plane, y = cutY, opens as a wedge that starts at the caster.
// Every pixel searches for the surface point that lands on it after the upper half rises and the lower half sinks,
// by iterating through depth and the inverse projection. rgb: moved world, a: distance along the view ray.
in vec2 uv;
out vec4 o;
uniform sampler2D src;
uniform float gap, slide, cutY, split;

float wedge(vec3 q) {
    float a = atan(abs(q.x), max(q.z, 1e-3));
    return min(max(q.z - 1.2, 0.), 320.) * (1. - smoothstep(1.02, 1.40, a));
}
vec3 surface(vec2 u) {
    float d = textureLod(depthMap, u, 0.).r;
    if (d > 1e-7) return recon(u, d);
    vec3 r = normalize(recon(u, .01) - eye);                    // the sky moves as if painted two hundred blocks away
    return eye + r * 320. / max(length(r.xz), .15);
}
bool solve(float s, out vec2 u, out float dist) {
    u = uv; float err = 9e9; vec3 q, p;
    for (int i = 0; i < 7; i++) {
        q = surface(u); float w = wedge(q);
        p = q + s * vec3(slide * min(1., w * .06), gap * w, 0.);
        vec4 h = clip * vec4(p, 1.); if (h.w < .02) return false;
        vec2 e = uv - (h.xy / h.w * .5 + .5); err = length(e * res); u += e;
        if (err < .3) break;
    }
    dist = length(p - eye);
    return err < 3. && (q.y - cutY) * s > -.02 - .0012 * dist;
}
vec2 inside(vec2 u) { return 1. - abs(1. - abs(u)); }              // beyond the edge of the picture: mirrored, never smeared
vec3 grab(vec2 u, float s) {
    // colours separate a little where the halves slide past each other
    float k = split * .0009 * s;
    return vec3(textureLod(src, inside(u + vec2(k, 0.)), 0.).r, textureLod(src, inside(u), 0.).g, textureLod(src, inside(u - vec2(k, 0.)), 0.).b);
}
void main() {
    vec2 a, b; float da, db;
    bool up = solve(1., a, da), low = solve(-1., b, db);
    if (up && low) { if (da < db) low = false; else up = false; }
    if (up) o = vec4(grab(a, 1.), da);
    else if (low) o = vec4(grab(b, -1.), db);
    else {
        // nothing of the old world lands here: this is the opening. A tiny error far from the wedge falls back to the frame.
        vec3 q = surface(uv); vec3 r = normalize(recon(uv, .01) - eye);
        float w = wedge(q); bool hollow = gap > .0005 && w > .0;
        o = vec4(textureLod(src, uv, 0.).rgb, hollow ? 1e4 : length(q - eye));
    }
}
