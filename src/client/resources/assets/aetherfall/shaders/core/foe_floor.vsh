#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <aetherfall:foe.glsl>

in vec3 Position;

out vec3 place;
out vec2 reach;
out float spherical;

void main() {
    // a square around the feet, on the ground below them
    vec4 world = vec4(World[3].x + Position.x * Size.w, Bone[191].w, World[3].z + Position.z * Size.w, 1.0);
    gl_Position = ProjMat * ModelViewMat * world;
    place = world.xyz;
    reach = Position.xz;
    spherical = fog_spherical_distance(world.xyz);
}