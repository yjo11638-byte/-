#version 330 core
// Cast space: origin at the caster's feet, +Z along the cut, +X to the caster's left, blocks.
// Without a cast the origin is the camera's own block and the axes are the world's.
uniform mat4 clip, inv;
uniform vec3 eye;
uniform float t, time;
uniform vec2 res;
uniform int soft, remap;
uniform sampler3D noiseVol;
uniform sampler2D depthMap;

const vec3 DEEP = vec3(.0009, .0056, .0273);   // #03112E
const vec3 OUTER = vec3(0., .0467, 1.);        // #003DFF
const vec3 MAIN = vec3(0., .147, 1.);          // #006BFF
const vec3 DENSE = vec3(0., .474, 1.);         // #00B7FF
const vec3 EDGE = vec3(.178, .807, 1.);        // #75E8FF
const vec3 PEAK = vec3(.783, .956, 1.);        // #E5FAFF

float sat(float x) { return clamp(x, 0., 1.); }
float sq(float x) { return x * x; }
float lum(vec3 c) { return dot(c, vec3(.2126, .7152, .0722)); }
float hash(float n) { return fract(sin(n * 12.9898) * 43758.5453); }
vec3 hash3(float n) { return fract(sin(vec3(n, n + 37.2, n + 91.7) * vec3(12.9898, 78.233, 39.425)) * 43758.5453); }
vec4 nz(vec3 p) { return textureLod(noiseVol, p, 0.); }
/** Energy ramp: density 0..1 to the palette, deep blue through cobalt to white-blue. */
vec3 ramp(float x) {
    vec3 c = mix(DEEP, OUTER, smoothstep(0., .22, x));
    c = mix(c, MAIN, smoothstep(.18, .42, x));
    c = mix(c, DENSE, smoothstep(.38, .62, x));
    c = mix(c, EDGE, smoothstep(.58, .82, x));
    return mix(c, PEAK, smoothstep(.80, 1., x));
}
/** Divergence-free enough swirl for bending lookups. */
vec3 curl(vec3 p) {
    vec4 a = nz(p), b = nz(p.yzx + vec3(.31, .17, .53));
    return vec3(a.r - b.b, a.b - b.r, a.a - b.a);
}
vec3 recon(vec2 u, float d) { vec4 q = inv * vec4(u * 2. - 1., d, 1.); return q.xyz / q.w; }
float ign(vec2 p) { return fract(52.9829189 * fract(dot(p, vec2(.06711056, .00583715)))); }
