#include common.glsl
// Companion of distortion.frag for the ribbon mesh: the air follows the blade and settles again.
in vec3 P;
in vec4 D;
out vec4 o;
uniform float gain;
void main() {
    int kind = int(D.w + .5); if (kind == 3) discard;
    vec2 u = gl_FragCoord.xy / res; float d = texture(depthMap, u).r;
    if (d > 1e-7 && length(recon(u, d) - eye) < length(P - eye) - .1) discard;
    float w = sin(3.14159 * sqrt(D.x)) * smoothstep(0., .4, D.y) * smoothstep(1., .93, D.y) * sat(D.z);
    vec2 dir = normalize(vec2(dFdx(D.x), dFdy(D.x)) + 1e-6); float n = nz(vec3(D.x * 2., D.y * 2., time * .3)).r;
    o = vec4(-dir * w * gain * (.4 + n) * (kind == 0 ? .003 : kind == 1 ? .009 : .020), 0., 0.);
}
