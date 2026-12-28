#include common.glsl
// What is inside the cut: a wedge-shaped space with depth, marched between its two faces. Also the hairline that waits
// for the click: a sheet so thin that it only shows edge-on, and as a seam wherever it passes through the terrain.
in vec2 uv;
out vec4 o;
uniform sampler2D src;
uniform float gap, cutY, line, lineLen, power, scar;

float fan(vec3 p) { return 1. - smoothstep(1.02, 1.40, atan(abs(p.x), max(p.z, 1e-3))); }
bool within(vec3 p) { return p.z > 1.2 && abs(p.y - cutY) < gap * (p.z - 1.2); }

vec4 inside(vec3 ray, float a, float b) {
    const int S = 30;
    float T = 1.; vec3 c = vec3(0.);
    // steps grow with distance: the far end of the wedge is large
    float g = pow(max(b, a + .01) / max(a, .5), 1. / float(S)), s = max(a, .5) * mix(1., g, ign(gl_FragCoord.xy + 3.)), last = a;
    for (int i = 0; i < S && T > .01; i++) {
        vec3 p = eye + ray * s; float st = max(s - last, .01); last = s; s *= g;
        if (s > b * g) break;
        float z = p.z - 1.2, half_ = gap * z + 1e-3, v = (p.y - cutY) / half_, f = fan(p);
        if (abs(v) > 1. || z < 0. || f < .01) continue;
        float r = length(p.xz);
        vec3 q = vec3(atan(p.x, p.z) * 1.9, v * .20, log(r + 1.) * .85 - time * .42);
        q += curl(q * .9) * .10;
        vec4 n = nz(q), m = nz(q * vec3(3.1, 2., 2.3) + .27);
        float thread = smoothstep(.56, .84, n.r * .6 + m.r * .5), wall = pow(abs(v), 5.);
        float den = (.24 + 1.5 * thread + 1.9 * wall + .30 * m.g) * f;
        float x = .16 + .40 * thread + .46 * wall + .12 * exp(-r * .018);
        float al = 1. - exp(-den * st * .32 / (1. + half_ * .12));
        c += T * al * ramp(sat(x)) * (.40 + 1.35 * x * x) * power;
        T *= 1. - al;
    }
    return vec4(c, T);
}
void main() {
    vec4 w = textureLod(src, uv, 0.);
    vec3 ray = normalize(recon(uv, .01) - eye), c = w.rgb;
    float far = min(w.a, 260.);
    if (gap > .0005) {
        float z = eye.z - 1.2, h = cutY - eye.y;
        float a = (h + gap * z) / (ray.y - gap * ray.z), b = (h - gap * z) / (ray.y + gap * ray.z);
        float lo = clamp(min(a, b), 0., far), hi = clamp(max(a, b), 0., far), in0 = -1., in1 = -1.;
        if (within(eye + ray * lo * .5) && lo > 0.) { in0 = 0.; in1 = lo; }
        if (hi > lo && within(eye + ray * (lo + hi) * .5)) { if (in0 < 0.) in0 = lo; in1 = hi; }
        if (far > hi && within(eye + ray * (hi + far) * .5)) { if (in0 < 0.) in0 = hi; in1 = far; }
        if (in1 > in0 && in0 >= 0.) {
            vec4 r = inside(ray, in0, in1);
            if (w.a > 9e3) r = vec4(r.rgb + r.a * ramp(.24) * power * .5, 0.);
            c = c * r.a + r.rgb;
            // both lips of the wound burn
            vec3 e0 = eye + ray * in0, e1 = eye + ray * in1; float lip = 0.;
            if (in0 > .05) lip += exp(-abs(abs(e0.y - cutY) - gap * (e0.z - 1.2)) * 30.) * fan(e0) * smoothstep(1.2, 5., e0.z);
            if (in1 < far - .05) lip += exp(-abs(abs(e1.y - cutY) - gap * (e1.z - 1.2)) * 30.) * fan(e1) * smoothstep(1.2, 5., e1.z) * r.a;
            c += PEAK * lip * power * .30;
        }
    }
    if (line > .001) {
        float s = (cutY - eye.y) / (abs(ray.y) < 1e-5 ? 1e-5 : ray.y);
        if (s > 0. && s < far + 2.) {
            vec3 p = eye + ray * s; float r = length(p.xz), f = fan(p) * smoothstep(lineLen, lineLen * .82, r) * smoothstep(1.1, 3., r) * step(0., p.z);
            float edge = min((.0035 + .000085 * r) / abs(ray.y), 3.2);
            c += mix(DENSE, PEAK, sat(edge * .5)) * edge * f * line * (.85 + .3 * nz(vec3(p.xz * .02, time * .3)).r);
        }
        if (w.a < 220.) {                                           // seam across whatever stands in the plane
            vec3 p = eye + ray * w.a; float r = length(p.xz), k = .012 + .0011 * w.a, q = exp(-sq((p.y - cutY) / k));
            c += mix(DENSE, PEAK, .6) * q * fan(p) * smoothstep(lineLen, lineLen * .8, r) * smoothstep(1.6, 4., p.z) * line * 1.6;
        }
    }
    if (scar > .001 && w.a > 150.) { float h = ray.y - (cutY - eye.y) / 320., a = atan(abs(ray.x), ray.z); c += ramp(.5) * scar * exp(-abs(h) * 210.) * (1. - smoothstep(.8, 1.3, a)) * (.6 + .6 * nz(vec3(ray.x * .6, .3, time * .02)).r); }
    if (any(isnan(c)) || any(isinf(c))) c = w.rgb;
    o = vec4(c, 1.);
}
