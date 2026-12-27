#include common.glsl
// Skinned armour, rigid props and layered aura shells share one vertex format (36 bytes).
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec4 aColor;
layout(location = 3) in vec4 aMat;
layout(location = 4) in ivec4 aBone;
layout(location = 5) in vec4 aWeight;
uniform mat4 model;
uniform mat4 bone[60];
uniform float show[60];
uniform int skinned, shells;
uniform float grow, near;
uniform vec3 drift;
out vec3 P, N, R;
out vec4 C;
flat out vec4 M;
out float layer;
void main() {
    vec4 p = vec4(aPos, 1.);
    vec3 n = aNormal;
    float keep = 1.;
    if (skinned == 1) {
        mat4 b = bone[aBone.x] * aWeight.x + bone[aBone.y] * aWeight.y + bone[aBone.z] * aWeight.z + bone[aBone.w] * aWeight.w;
        keep = show[aBone.x] * aWeight.x + show[aBone.y] * aWeight.y + show[aBone.z] * aWeight.z + show[aBone.w] * aWeight.w;
        p = b * p;
        n = mat3(b) * n;
    }
    layer = shells > 0 ? (float(gl_InstanceID) + 1.) / float(shells) : 0.;
    P = (model * p).xyz;
    N = normalize(mat3(model) * n);
    if (shells > 0) {
        vec3 w = curl(aPos * .9 + vec3(0., -time * .35, 0.));
        P += N * grow * layer * (.55 + .9 * w.x) + drift * layer * layer + w * grow * .8 * layer * layer;
    }
    R = aPos;
    C = aColor;
    M = vec4(aMat.xyz, floor(aMat.w * 255. + .5));
    gl_Position = clip * vec4(P, 1.);
    if (near > 0.) gl_Position.z = mix(gl_Position.z, gl_Position.w, near);
    if (remap == 1) gl_Position.z = 2. * gl_Position.z - gl_Position.w;
    if (keep < .5) gl_Position = vec4(2., 2., 2., 1.);
}
