#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;

out vec3 at;
out vec4 tint;
out float mist;

void main() {
    at = Position + ModelOffset;
    tint = Color;
    // ColorModulator: height of the foot, how deep the mist lies around it, how much of it there is
    mist = (1.0 - smoothstep(ColorModulator.x - 3.0, ColorModulator.x + ColorModulator.y, Position.y)) * ColorModulator.z;
    // TextureMat[0].y: a stand-in steps back along the line of sight, so that real blocks always win against it
    gl_Position = ProjMat * ModelViewMat * vec4(at + normalize(at) * TextureMat[0].y, 1.0);
}