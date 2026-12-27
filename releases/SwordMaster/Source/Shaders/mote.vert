#include common.glsl
// Every particle is a function of its index and the time, so nothing is uploaded and every client sees the same dust.
uniform int mode, count;
uniform float gain, seed, age, size, girth, cutY, open;
uniform vec3 centre, dir, body;
uniform vec4 site[48];       // ground points around the cast: xyz and packed colour
out vec2 q;
out vec4 K;                  // colour or ramp position in r, brightness, softness, kind
out vec3 P;
const float TAU = 6.2831853;

void main() {
    float id = float(gl_InstanceID) + seed * .731; vec3 h = hash3(id), g = hash3(id + 517.3);
    vec3 p = vec3(0.), stretch = vec3(0.); float s = 0., b = 0., x = .55, kind = 0.;
    if (mode == 0) {                                          // I: the air gathers
        float u = fract(h.x + t * .23), r = mix(9., .5, pow(u, 1.6)) * (.4 + .6 * g.x), a = h.y * TAU + t * .35 + u * 1.6;
        p = vec3(sin(a) * r, .15 + g.y * 2.4 + u * .5, cos(a) * r); s = .010 + .018 * h.z; b = sin(3.14159 * u) * smoothstep(.1, 1.1, t); x = .5 + .3 * g.z;
    } else if (mode == 1) {                                   // II: thrown out by the release
        float u = age, sp = 16. + 46. * h.x, drag = 2.3, d = sp * (1. - exp(-drag * u)) / drag, a = h.y * TAU, el = .12 + .9 * g.x * g.x;
        vec3 f = vec3(sin(a) * cos(el), sin(el), cos(a) * cos(el)); p = f * d + vec3(0., .2 - 3.2 * u * u * h.z, 0.); p.y = max(p.y, .05); stretch = f * sp * exp(-drag * u) * .018;
        s = .02 + .04 * h.z; b = exp(-u * 1.9) * 1.15; x = .42 + .40 * g.y;
    } else if (mode == 2) {                                   // rising with the column
        float life = 2.2 + 2.4 * g.x, u = fract(h.x + time / life), y = u * (42. + 40. * g.y), r = girth * (.35 + .75 * h.z) * (.55 + .6 * exp(-y * .12)), a = h.y * TAU + time * (1.6 + g.z) - y * .05;
        p = vec3(sin(a) * r, y, cos(a) * r); stretch = vec3(cos(a) * r * .02, .55, -sin(a) * r * .02); s = .035 + .06 * g.z * g.z; b = sin(3.14159 * u); x = .45 + .4 * h.z;
    } else if (mode == 3) {                                   // IV: called back into the blade
        float u = fract(h.x + time * (.55 + .4 * g.x)), r = (16. * h.y + 3.) * pow(1. - u, 1.5), a = g.y * TAU + 5. * u * u, el = (g.z - .35) * 2.2;
        vec3 f = vec3(sin(a) * cos(el), sin(el), cos(a) * cos(el)); p = centre + f * r; p.y = max(p.y, .05); stretch = -f * r * .10; s = .014 + .03 * h.z; b = u * u * 2.4; x = .5 + .5 * u;
    } else if (mode == 4) {                                   // the held breath: dust hangs in the plane, then is swept off
        float a = (h.x - .5) * 2.3, r = 2. + 70. * h.y * h.y; p = vec3(sin(a) * r, cutY + (g.x - .5) * (.5 + r * .10), cos(a) * r);
        float w = max(0., open - r * .010); p += vec3(sin(a), sign(g.x - .5) * .28, cos(a)) * w * (22. + 20. * g.y) + vec3(0., -.4, 0.) * w * w; stretch = vec3(sin(a), 0., cos(a)) * min(w * 2., .5);
        s = (.012 + .028 * h.z) * (1. + r * .02); b = (.5 + .6 * g.z) * exp(-w * 2.4); x = .52 + .35 * g.y;
    } else if (mode == 5) {                                   // VI: poured out of the wound
        float d = h.x * .8, u = age - d; if (u > 0.) { float a = (g.x - .5) * 2.3, r = 3. + 85. * h.y; p = vec3(sin(a) * r, cutY + sign(g.y - .5) * (.055 * r) * min(1., age * 3.), cos(a) * r);
        vec3 v = vec3(sin(a) * 14., (g.y - .5) * 34., cos(a) * 14.) * (.5 + g.z); float k = 1.6; p += v * (1. - exp(-k * u)) / k + vec3(0., -2.4 * u * u, 0.); stretch = v * exp(-k * u) * .022; s = .04 + .09 * h.z * h.z; b = exp(-u * 1.5) * 2.2; x = .5 + .45 * g.z; }
    } else if (mode == 6) {                                   // VII: it falls like snow
        float a = h.x * TAU, r = 1.5 + 46. * sqrt(h.y), top = 7. + 17. * g.x, u = age * (.9 + .9 * g.y); p = vec3(sin(a) * r, top - u * 2.6, cos(a) * r);
        p.xz += vec2(sin(time * (.6 + g.z) + id), cos(time * (.5 + g.x) + id * 1.7)) * .5; p.y += step(p.y, .04) * (.04 - p.y); s = .022 + .035 * h.z; b = smoothstep(0., .8, age) * (.55 + .45 * sin(time * 3. + id * 7.)) * smoothstep(3., 1.9, age); x = .5 + .4 * g.y;
    } else if (mode == 7) {                                   // sparks of a hit, steel first, then aura
        float a = h.x * TAU, sp = 3. + 9. * h.y; vec3 u0 = normalize(cross(dir, vec3(.13, 1., .27))), v0 = cross(dir, u0); vec3 f = normalize(dir * (.5 + g.x) + (u0 * cos(a) + v0 * sin(a)) * (.35 + .8 * g.y));
        float k = 3.2; p = centre + f * sp * (1. - exp(-k * age)) / k + vec3(0., -4.5 * age * age, 0.); stretch = f * sp * exp(-k * age) * .022; s = .010 + .016 * h.z; b = exp(-age * (4. + 6. * g.z)) * 4.; kind = h.z < girth ? 1. : 0.; x = .6 + .4 * g.x;
    } else if (mode == 8) {                                   // embers leaving armour and blade
        float life = .7 + .8 * g.x, u = fract(h.x + time / life), a = h.y * TAU; p = body + vec3(sin(a), 0., cos(a)) * (.18 + .24 * h.z) + vec3(0., .15 + 1.6 * g.y + u * .75, 0.) + dir * u * u; p.xz += vec2(sin(time * 2.1 + id), cos(time * 1.7 + id * 1.3)) * .06 * u;
        s = .006 + .010 * h.z; b = sin(3.14159 * u) * 1.4; x = .45 + .45 * g.z; stretch = vec3(0., .02, 0.);
    } else if (mode == 9 || mode == 10) {                     // dust: 9 driven outward in a ring, 10 bursting late from the cut ground
        vec4 st = site[gl_InstanceID % 48]; vec3 col = vec3(mod(floor(st.w / 65536.), 256.), mod(floor(st.w / 256.), 256.), mod(st.w, 256.)) / 255.; float delay = mode == 9 ? length(st.xz) * .022 : .28 + max(st.z, 0.) * .011, u = age - delay; kind = 2.;
        if (u > 0.) { vec3 f = mode == 9 ? normalize(vec3(st.x, .001, st.z)) * (5. + 8. * h.x) + vec3(0., 1.2 + 2.6 * h.y, 0.) : vec3((h.x - .5) * 7., 5. + 9. * h.y, 4. + 6. * g.x); float k = 1.9; p = st.xyz + (g - .5) * vec3(1.6, .4, 1.6) + f * (1. - exp(-k * u)) / k + vec3(0., -.5 * u * u, 0.);
        s = (.35 + .9 * g.y) * (.5 + 1.3 * (1. - exp(-u * 2.2))); b = smoothstep(0., .08, u) * exp(-u * 1.25) * .42; K.rgb = col; }
    }
    b *= smoothstep(.3, mode == 7 ? .8 : 3.2, distance(p, eye));
    q = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2. - 1.;
    vec3 view = normalize(p - eye), side = normalize(cross(view, vec3(0., 1., .001))), up = cross(side, view); float len = length(stretch);
    if (len > s * .5) { vec3 f = stretch / len; side = normalize(cross(view, f)); p += f * q.y * (len + s) + side * q.x * s; } else p += (side * q.x + up * q.y) * s;
    if (kind < 1.5) K = vec4(x, b * gain, 0., kind); else K = vec4(K.rgb, b * gain + 2.);
    P = p; gl_Position = clip * vec4(p, 1.); if (remap == 1) gl_Position.z = 2. * gl_Position.z - gl_Position.w;
    if (b <= .002 || s <= 0.) gl_Position = vec4(2., 2., 2., 1.);
}
