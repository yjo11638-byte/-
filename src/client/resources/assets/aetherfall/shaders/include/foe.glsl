#version 330

// one boss: where it stands, how it is lit and where its bones are
layout(std140) uniform Foe {
    mat4 World;        // model to blocks around the camera
    mat4 Shade;        // blocks around the camera to the shadow map
    vec4 Tone;         // colour of its power, rage
    vec4 Lamp;         // block light, sky light, struck, solid
    vec4 Key;          // towards the light, time in seconds
    vec4 Size;         // height in blocks, one step in the shadow map, seed, reach of the shadow on the floor
    vec4 Bone[192];    // three rows for every bone; the very last number is the height of the floor
};