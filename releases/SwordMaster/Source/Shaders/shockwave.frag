#include common.glsl
// Pressure fronts. mode 0: standing wall of the release blast. mode 1: the great crescent. mode 2: supersonic sheet.
in vec3 P, N, R;
in vec4 C;
flat in vec4 M;
in float layer;
out vec4 o;
uniform int mode;
uniform float gain, age, near;

float behind() { if (near > 0.) return 99.; vec2 u = gl_FragCoord.xy / res; float d = texture(depthMap, u).r; return d < 1e-7 ? 99. : length(recon(u, d) - eye) - length(P - eye); }
void main() {
    vec3 v = normalize(eye - P), n = normalize(N);
    float nv = abs(dot(n, v)), rim = pow(1. - nv, 2.);
    float a; vec3 c;
    if (mode == 0) {
        float an = atan(R.x, R.z), h = R.y;
        vec4 k = nz(vec3(cos(an) * 1.4, h * .35 - age * .9, sin(an) * 1.4)), m = nz(vec3(an * 1.3, h * 1.4, age * .8));
        float tear = smoothstep(h * .95, h * .95 + .30, k.r * .8 + m.r * .4);
        a = tear * (1. - h) * (.35 + .65 * rim); c = ramp(sat(.35 + .5 * (1. - h) * k.r + .2 * rim));
    } else if (mode == 1) {
        float body = C.g, along = C.r, fade = sin(3.14159 * along);        // param: along the arc, inner to outer edge
        vec4 k = nz(vec3(along * 3.1, body * .7 - age * 1.7, age * .4)), m = nz(vec3(along * 9., body * 2. - age * 3., .3));
        float edge = smoothstep(.70, 1., body), film = smoothstep(.35, .8, k.r * .6 + m.r * .5 + body * .25);
        a = (edge * 1.5 + film * .55 * body) * pow(fade, .5); c = ramp(sat(.30 + .62 * edge + .25 * film * body));
        c *= 1. + 2.2 * edge;
    } else {
        vec4 k = nz(vec3(P.xz * .05, age * .7));
        a = smoothstep(.45, .85, k.r) * rim * .7; c = ramp(.45 + .3 * k.b);
    }
    o = vec4(c * a * gain * smoothstep(0., .6, behind()), 0.);
}
