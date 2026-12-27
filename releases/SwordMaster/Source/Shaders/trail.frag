#include common.glsl
// The path of the edge. Kinds: 0 plain steel, 1 aura, 2 the one draw that cuts the world, 3 electric arc.
in vec3 P;
in vec4 D;
out vec4 o;
uniform float gain, near;

void main() {
    vec2 u = gl_FragCoord.xy / res; float d = texture(depthMap, u).r;
    float back = d < 1e-7 || near > 0. ? 9. : length(recon(u, d) - eye) - length(P - eye);
    int kind = int(D.w + .5);
    if (kind == 3) {
        float x = abs(D.y), core = exp(-x * x * 42.), halo = exp(-x * 3.6) * (1. - x);
        o = vec4((PEAK * core * 2.8 + ramp(.46) * halo * .75) * D.z * gain * smoothstep(-.02, .05, back), 0.);
        return;
    }
    float age = D.x, v = D.y, sp = D.z, life = pow(1. - age, kind == 2 ? 1.1 : 1.7);
    vec4 n = nz(vec3(v * 1.3, age * .9 - time * .15, P.y * .2)), m = nz(vec3(v * 7.5, age * .55, .4));
    float edge = exp(-sq((1. - v) / .045)), body = smoothstep(.05, .95, v), streak = smoothstep(.40, .80, m.r);
    vec3 c; float a;
    if (kind == 0) { a = (.10 * body * streak + .42 * edge) * life; c = mix(vec3(.75, .85, 1.), EDGE, .25) * a; }
    else if (kind == 1) {
        float tear = smoothstep(age * .85, age * .85 + .25, n.r * .75 + .30 * v);
        a = (.20 * body + .55 * body * streak + 1.6 * edge) * life * tear;
        c = ramp(sat(.26 + .30 * v + .45 * edge + .25 * streak * (1. - age))) * a * 1.7;
    } else {
        float hair = exp(-sq((1. - v) / .012));                     // almost no width: only the very edge is bright
        a = (.10 * body * streak * streak + 3.6 * hair + .5 * edge) * life; c = mix(ramp(.55), PEAK, sat(hair + edge * .4)) * a;
    }
    o = vec4(c * gain * sat(sp) * smoothstep(-.02, .10, back), 0.);
}
