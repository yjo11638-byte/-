#include common.glsl
// Screen offsets, added up at half resolution and applied in the last pass.
// mode 0: air dragged behind the blade. mode 1: expanding pressure shell. mode 2: heat and lensing around the aura.
in vec2 uv;
out vec4 o;
uniform int mode;
uniform vec3 centre;
uniform float radius, width, amount, column, lens;
uniform sampler2D volume;

vec2 screen(vec3 p) { vec4 h = clip * vec4(p, 1.); return h.w < .02 ? vec2(9.) : h.xy / h.w * .5 + .5; }
void main() {
    float d = texture(depthMap, uv).r; vec3 ray = normalize(recon(uv, .01) - eye);
    float far = d < 1e-7 ? 900. : length(recon(uv, d) - eye);
    vec2 aspect = vec2(1., res.x / res.y); o = vec4(0.);
    if (mode == 1) {
        // refraction at the skin of a sphere: strongest where the ray grazes it
        vec3 oc = eye - centre; float B = dot(oc, ray), m = sqrt(max(dot(oc, oc) - B * B, 0.));
        if (-B < 0. && dot(oc, oc) > radius * radius) return;
        float k = exp(-sq((m - radius) / width)); if (-B - 1. > far) k *= .15;
        vec3 q = eye + ray * -B; vec2 s = screen(centre), g = uv - s; float l = length(g * vec2(res.x / res.y, 1.));
        o.xy = normalize(g + 1e-5) * k * amount * smoothstep(0., .05, l) * aspect.yx / aspect.y;
    } else if (mode == 2) {
        float a = texture(volume, uv).a * column;
        vec4 n = nz(vec3(uv * vec2(res.x / res.y, 1.) * 2.6 + vec2(0., -time * .75), time * .22)), k = nz(vec3(uv * 7. + vec2(0., -time * 1.7), time * .5));
        o.xy = (vec2(n.r, n.b) - .5) * a * .020 + (vec2(k.r, k.b) - .5) * a * .009;
        if (lens > 0.) {                                                     // light bends toward the compressed blade
            vec2 s = screen(centre), g = (uv - s) * vec2(res.x / res.y, 1.); float r = length(g), size = radius / max(length(centre - eye), .5);
            float f = lens * size * size / (r * r + size * size * .16) * smoothstep(size * 5., size * .5, r) * .11; o.xy -= g * vec2(res.y / res.x, 1.) * min(f, .85);
        }
    }
}
