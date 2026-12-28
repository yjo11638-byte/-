#include common.glsl
// Extreme compression: everything released earlier streams back into a point on the blade.
in vec2 uv;
out vec4 o;
uniform vec3 centre;
uniform float radius, amount, turn, inside;

void main() {
    float d = texture(depthMap, uv).r;
    vec3 ray = normalize(recon(uv, .01) - eye), oc = eye - centre;
    float far = d < 1e-7 ? 900. : length(recon(uv, d) - eye);
    float B = dot(oc, ray), D = B * B - dot(oc, oc) + radius * radius;
    o = vec4(0.);
    if (D <= 0. || amount < .01) return;
    float q = sqrt(D), a = max(-B - q, .05), b = min(-B + q, far);
    if (b <= a) return;
    const int S = 26;
    float st = (b - a) / float(S), s = a + st * ign(gl_FragCoord.xy + 7.), T = 1.;
    vec3 c = vec3(0.);
    for (int i = 0; i < S; i++, s += st) {
        vec3 p = eye + ray * s - centre;
        float r = length(p), x = r / radius;
        vec3 w = p / max(r, 1e-3);
        // the closer to the blade, the further the stream has wound around it
        float an = turn + 2.6 / (x + .22), cs = cos(an), sn = sin(an);
        w.xz = mat2(cs, -sn, sn, cs) * w.xz;
        vec4 n = nz(vec3(w.xy * 1.15, w.z * 1.15) + vec3(0., x * .10 + time * .35, 0.));
        vec4 f = nz(w * 2.6 + vec3(x * .16 + time * .75));
        float thread = smoothstep(.60, .86, n.r * .55 + f.r * .55), veil = smoothstep(.45, .9, n.b);
        float fall = smoothstep(1., .55, x) * mix(1., smoothstep(.7, 3.2, s) * .45, inside), den = fall * (thread * 1.7 + veil * .10) / (.14 + x * 1.1);
        float al = 1. - exp(-den * st * 2.6 / radius * amount);
        c += T * al * ramp(sat(.30 + .55 * (1. - x) * (1. - x) + .2 * thread)) * (.7 + 3.4 * sq(1. - x));
        T *= 1. - al * .6;
    }
    o = vec4(c, 1. - T) * mix(1., .40, inside);
}
