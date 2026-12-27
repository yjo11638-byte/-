#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <aetherfall:foe.glsl>

in ivec4 Position;
in vec4 Normal;
in vec4 Tangent;
in vec2 UV0;
in uvec4 Joint;
in vec4 Share;

out vec2 uv;
out vec3 place;
out vec3 local;
out vec3 normal;
out vec4 tangent;
out vec2 stuff;
out float spherical;
out float cylindrical;

void main() {
    vec4 p = vec4(vec3(Position.xyz) / 2048.0, 1.0);
    ivec3 j = ivec3(Joint.xyz) * 3;
    float a = 1.0 - Share.x - Share.y;
    vec4 r0 = Bone[j.x] * a + Bone[j.y] * Share.x + Bone[j.z] * Share.y;
    vec4 r1 = Bone[j.x + 1] * a + Bone[j.y + 1] * Share.x + Bone[j.z + 1] * Share.y;
    vec4 r2 = Bone[j.x + 2] * a + Bone[j.y + 2] * Share.x + Bone[j.z + 2] * Share.y;
    vec3 here = vec3(dot(r0, p), dot(r1, p), dot(r2, p));
    vec4 world = World * vec4(here, 1.0);
#ifdef SHADE
    gl_Position = Shade * world;
#else
    gl_Position = ProjMat * ModelViewMat * world;
#endif
    mat3 turn = mat3(World);
    normal = normalize(turn * vec3(dot(r0.xyz, Normal.xyz), dot(r1.xyz, Normal.xyz), dot(r2.xyz, Normal.xyz)));
    tangent = vec4(normalize(turn * vec3(dot(r0.xyz, Tangent.xyz), dot(r1.xyz, Tangent.xyz), dot(r2.xyz, Tangent.xyz))), Tangent.w < 0.0 ? -1.0 : 1.0);
    uv = UV0;
    place = world.xyz;
    local = p.xyz;
    stuff = Share.zw;
    spherical = fog_spherical_distance(world.xyz);
    cylindrical = fog_cylindrical_distance(world.xyz);
}