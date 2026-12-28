#include common.glsl
// Refraction, glow and the way back to the display. Values below .9 return unchanged so the vanilla look survives.
in vec2 uv;
out vec4 o;
uniform sampler2D src, bloom, bend;
uniform float glowGain, vignette, exposure, shoulder;
float curve(float x) { return x < .9 ? x : .9 + .1 * (1. - exp(-(x - .9) / .55)); }
void main() {
    vec2 rimmed = smoothstep(vec2(0.), vec2(.07), min(uv, 1. - uv)), k = textureLod(bend, uv, 0.).xy * rimmed.x * rimmed.y, u = clamp(uv + k, vec2(.001), vec2(.999)); float l = length(k);
    vec3 c = textureLod(src, u, 0.).rgb;
    if (l > .0006) { c.r = textureLod(src, clamp(uv + k * 1.09, vec2(.001), vec2(.999)), 0.).r; c.b = textureLod(src, clamp(uv + k * .92, vec2(.001), vec2(.999)), 0.).b; }
    c = c * exposure + textureLod(bloom, u, 0.).rgb * glowGain * (soft == 1 ? .55 : 1.);
    vec2 q = uv - .5; c *= 1. - vignette * smoothstep(.12, .62, dot(q, q) * 1.6);
    if(t>14.98&&t<16.){
        float f=exp(-sq((t-15.08)*9.));
        c+=vec3(1.12,.98,.68)*f*(soft==1?.14:.84);
    }
    // bright blue walks toward white only when it is really bright, so the hue holds
    float m = max(c.r, max(c.g, c.b)); if (m > 1.) c = mix(c, vec3(m), .30 * (1. - exp(-(m - 1.) * .22)));
    c = mix(min(c, vec3(1.)), vec3(curve(c.r), curve(c.g), curve(c.b)), shoulder); if (soft == 1) c = min(c, vec3(.82));
    o = vec4(pow(max(c, 0.), vec3(1. / 2.2)) + (ign(gl_FragCoord.xy) - .5) / 255., 1.);
}
