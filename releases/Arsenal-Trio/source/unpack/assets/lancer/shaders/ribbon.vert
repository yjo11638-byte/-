#include common.glsl
// Strips rebuilt every frame: sword trails (from sampled hilt and tip positions) and electric arcs.
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec4 aData;   // trail: age 0..1, hilt to tip 0..1, speed, kind   arc: along, across -1..1, brightness, kind
uniform float near;
out vec3 P;
out vec4 D;
void main() {
    P = aPos;
    D = aData;
    gl_Position = clip * vec4(aPos, 1.);
    if (near > 0.) gl_Position.z = mix(gl_Position.z, gl_Position.w, near);
    if (remap == 1) gl_Position.z = 2. * gl_Position.z - gl_Position.w;
}
