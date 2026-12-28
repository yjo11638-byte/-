#include common.glsl
// mode 0: copy with depth into the multisampled target. mode 1: half resolution volume over the frame, joined by depth.
in vec2 uv;
out vec4 o;
uniform sampler2D src;
uniform int mode;
void main() {
    if (mode == 0) { gl_FragDepth = texture(depthMap, uv).r; o = vec4(textureLod(src, uv, 0.).rgb, 1.); return; }
    gl_FragDepth = .5;
    vec2 half_ = vec2(textureSize(src, 0)), p = uv * half_ - .5, f = fract(p), b = (floor(p) + .5) / half_; float me = texture(depthMap, uv).r, sum = 1e-5; vec4 c = vec4(0.);
    for (int i = 0; i < 4; i++) {
        vec2 k = vec2(i & 1, i >> 1), u = b + k / half_; float z = texture(depthMap, u).r, w = mix(1. - f.x, f.x, k.x) * mix(1. - f.y, f.y, k.y) / (1e-4 + abs(z - me) / max(z + me, 1e-6)); c += textureLod(src, u, 0.) * w; sum += w;
    }
    o = c / sum;
}
