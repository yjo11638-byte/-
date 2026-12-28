#include common.glsl
in vec2 q;
in vec4 K;
in vec3 P;
out vec4 o;
uniform vec3 sunCol, skyCol;
uniform float drain, dim;
uniform int mode;
void main() {
    vec2 u = gl_FragCoord.xy / res; float d = texture(depthMap, u).r, back = d < 1e-7 ? 99. : length(recon(u, d) - eye) - length(P - eye);
    if (mode == 9 || mode == 10) {
        float r = length(q), n = nz(vec3(q * .22 + P.xz * .05, time * .12)).r, a = (K.a - 2.) * smoothstep(1., .15, r + (n - .5) * .7) * smoothstep(0., .7, back);
        vec3 c = pow(K.rgb, vec3(2.2)) * (skyCol * .9 + sunCol * .35) * (.7 + .6 * n); c = mix(c, vec3(lum(c)), drain) * dim + MAIN * .02;
        o = vec4(c * a, a); return;
    }
    float r = dot(q, q); if (r > 1. || back < 0.) discard;
    float k = exp(-r * 5.) + .35 * exp(-r * 22.); vec3 c = K.w > .5 ? mix(vec3(1., .42, .10), vec3(1., .86, .55), exp(-r * 6.)) : ramp(K.x);
    o = vec4(c * k * K.y * 1.8 * smoothstep(0., .08, back), 0.);
}
