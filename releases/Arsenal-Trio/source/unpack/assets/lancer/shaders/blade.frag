#include common.glsl
// Physically based metal, leather and cloth for the armour, the sword and the scabbard.
in vec3 P, N, R;
in vec4 C;
flat in vec4 M;
in float layer;
out vec4 o;
uniform sampler2D detail, avatarSkin;
uniform vec3 sunDir, sunCol, skyCol, groundCol, lampCol;
uniform vec4 lightPos[6];
uniform vec3 lightCol[6];
uniform int lights;
uniform float seam, eyes, channel, heat, ghost, fade, drain, clearing;

vec4 tri(vec3 p, vec3 n) {
    vec3 w = pow(abs(n), vec3(4.));
    w /= w.x + w.y + w.z;
    return texture(detail, p.yz) * w.x + texture(detail, p.zx) * w.y + texture(detail, p.xy) * w.z;
}
vec3 bump(vec3 n, float h, float s) {
    vec3 dx = dFdx(P), dy = dFdy(P), a = cross(dy, n), b = cross(n, dx);
    float det = dot(dx, a);
    vec3 g = sign(det) * (dFdx(h) * a + dFdy(h) * b);
    return normalize(abs(det) * n - s * g);
}
vec3 around(vec3 d, float rough) {
    float w = mix(.10, .75, rough);
    vec3 grey = mix(skyCol, vec3(lum(skyCol)), .45), horizon = grey * 1.25 + sunCol * .06;
    vec3 c = mix(groundCol, horizon, smoothstep(-w, w * .6, d.y));
    c = mix(c, grey * .62, smoothstep(.05, .9, d.y));
    // a soft bright band keeps polished plate readable under a flat sky
    c += grey * .8 * exp(-sq((d.y - .32) / mix(.10, .5, rough))) * (.6 + .4 * d.x);
    return c + lampCol * .35;
}
vec3 lobe(vec3 n, vec3 v, vec3 l, vec3 f0, float a, vec3 diff) {
    float nl = sat(dot(n, l));
    if (nl <= 0.) return vec3(0.);
    vec3 h = normalize(v + l);
    float nh = sat(dot(n, h)), nv = sat(dot(n, v)) + 1e-3, vh = sat(dot(v, h)), a2 = a * a;
    float D = a2 / (3.14159 * sq(nh * nh * (a2 - 1.) + 1.) + 1e-5);
    float G = .5 / (nl * sqrt(nv * nv * (1. - a2) + a2) + nv * sqrt(nl * nl * (1. - a2) + a2) + 1e-4);
    vec3 F = f0 + (1. - f0) * pow(1. - vh, 5.);
    return (diff * (1. - F) + min(D * G, 40.) * F) * nl;
}
void main() {
    if (clearing > 0. && distance(P, eye) < clearing) discard;       // the upper arm never blocks the eye
    if(abs(M.w-253.)<.25){
        ivec2 sz=textureSize(avatarSkin,0);
        vec4 skin=texelFetch(avatarSkin,clamp(ivec2(C.rg*(255./64.)*vec2(sz)),ivec2(0),sz-1),0);
        if(skin.a<.45) discard;
        vec3 normal=normalize(N);
        float rim=pow(1.-abs(clamp(dot(normal,normalize(eye-P)),-1.,1.)),4.);
        vec3 light=vec3(.56+.14*normal.y)+skyCol*.22+lampCol*.4+sunCol*.35*max(dot(normal,sunDir),0.);
        vec3 dye=pow(skin.rgb,vec3(2.2))*clamp(light,.34,1.45);
        o=vec4(dye*fade+vec3(1.,.29,.02)*rim*(.035+.38*clamp(heat+seam,0.,1.)),1.);
        return;
    }
    vec3 v = normalize(eye - P), n = normalize(N);
    if (dot(n, v) < 0.) n = -n;
    int id = int(M.w);
    if (ghost > 0.) {
        // a body left behind by its own speed: only the rim and the noise of it
        float rim = pow(1. - sat(dot(n, v)), 2.2), k = nz(R * .7 + time * .1).r;
        o = vec4(ramp(.26 + .34 * rim) * (rim * .55 + .025) * smoothstep(1. - ghost, 1.25 - ghost, k + .25) * ghost, 0.);
        return;
    }
    vec3 base = pow(C.rgb, vec3(2.2)) ;
    float metal = M.x, rough = M.y, ao = C.a, emit = M.z;
    vec3 add = vec3(0.);
    if (id == 1 || id == 2 || id == 3 || id == 9) {                 // steel, silver, black iron, blade
        vec4 d = tri(R * (id == 9 ? vec3(3.1, 3.1, 1.6) : vec3(4.2)), n);
        n = bump(n, d.g, id == 9 ? .0005 : .0009);                   // hammer marks under the polish
        n = bump(n, -d.r, .0006);
        rough = clamp(rough * mix(.82, 1.18, d.g) + d.r * .22 + (1. - ao) * .25, .08, .9);
        base *= 1. - .35 * (1. - ao);
        base = mix(base, base * vec3(.86, .95, 1.12), .6);
    } else if (id == 4) {
        vec4 d = tri(R * 5.5, n); n = bump(n, d.b, .004); rough = clamp(rough + (1. - d.b) * .15, .3, 1.); base *= .65 + .5 * d.b;
    } else if (id == 5) {
        vec4 d = tri(R * 6.5, n); n = bump(n, d.a, .0028); base *= .72 + .4 * d.a; rough = .92;
    } else if (id == 6) {
        // mail: rows of rings from two offset lattices
        vec2 q = vec2(atan(R.x, R.z) * 30., R.y * 95.); q.x += .5 * mod(floor(q.y), 2.);
        float ring = abs(length(fract(q) - .5) - .33); base *= mix(1.25, .25, smoothstep(.05, .20, ring)); n = bump(n, smoothstep(.2, .0, ring), .003);
    } else if (id == 11) {
        vec4 d = tri(R * .9, n); n = bump(n, d.g, .05); base *= .6 + .6 * d.g;
    }
    float power = 0.;
    if (id == 7) { float run = .55 + .45 * sin(R.y * 34. - time * 7.) * nz(R * .5 + time * .05).r; power = seam * run; add += ramp(.62) * power * 3.4; base *= .15; }
    if (id == 8) { power = max(seam, channel); add += ramp(.55 + .25 * nz(R * 3. + time * .1).r) * power * 2.2; rough = .06; base *= .5; }
    if (id == 10) { add += ramp(.52) * (.10 + eyes * 3.2); base *= .1; }
    if (id == 9 && channel > 0.) {
        // aura moving inside the steel, brightest along the fuller, hottest under compression
        float s = R.z - .25, x = R.x + .55;                         // the sword rests along +Z in rig space
        float along = s * 3.2 - time * (1.6 + 5. * heat), k = nz(vec3(x * 4., along * .22, .3)).r * .6 + nz(vec3(x * 9., along * .5, .7)).b * .4;
        float mid = exp(-sq(x / .012)), w = mix(mid, 1., heat * .8);
        add += ramp(clamp(.40 + .35 * k + .45 * heat, 0., 1.)) * channel * w * (.5 + 1.8 * k) * (1. + 5. * heat);
    }
    base = mix(base, vec3(lum(base)), drain); vec3 sky = mix(skyCol, vec3(lum(skyCol)), drain);
    vec3 f0 = mix(vec3(.04), base, metal), diff = base * (1. - metal) / 3.14159;
    float a = rough * rough, nv = sat(dot(n, v));
    vec3 c = lobe(n, v, sunDir, f0, a, diff) * sunCol * 3.14159 * mix(1., ao, .5);
    for (int i = 0; i < lights; i++) {
        vec3 l = lightPos[i].xyz - P; float d = length(l); if (d > lightPos[i].w * 5.) continue;
        c += lobe(n, v, l / d, f0, max(a, .06), diff) * lightCol[i] / (1. + sq(d / lightPos[i].w)) * 2.2;
    }
    vec3 r = reflect(-v, n), F = f0 + (max(vec3(1. - rough), f0) - f0) * pow(1. - nv, 5.);
    float occ = sat(pow(nv + ao, exp2(-7. * rough - 1.)) - 1. + ao);
    c += around(r, rough) * F * occ * mix(1., .75, drain);
    c += (mix(groundCol, sky, .5 + .5 * n.y) + lampCol) * base * (1. - metal) * ao * .8;
    if (id == 5) c += sky * base * pow(1. - nv, 3.) * 1.6 * ao;      // cloth sheen
    c = mix(c, vec3(lum(c)) * .8, drain * .7);
    c = c * fade + add; if (any(isnan(c)) || any(isinf(c))) c = vec3(0.);
    o = vec4(min(c, vec3(24.)), 1.);
}
