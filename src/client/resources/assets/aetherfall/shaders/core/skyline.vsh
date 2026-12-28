#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:fog.glsl>

in vec3 Position;
in vec4 Color;
in vec4 Light;

out vec3 at;
out vec3 spot;
out vec4 tint;
out float mist;
out vec2 seen;

void main() {
    at = Position + ModelOffset;
    spot = Position;
    tint = Color;
    // ColorModulator: height of the foot, how deep the mist lies around it, how much of it there is
    mist = (1.0 - smoothstep(ColorModulator.x - 3.0, ColorModulator.x + ColorModulator.y, Position.y)) * ColorModulator.z;
    // sixteen places on the way of the sun, one bit each: set where nothing stands in between. TextureMat[1].w: where it is now
    int places = int(Light.r * 255.0 + 0.5) | int(Light.g * 255.0 + 0.5) << 8;
    float now = clamp(TextureMat[1].w, 0.0, 14.999);
    seen = vec2(mix(float(places >> int(now) & 1), float(places >> int(now) + 1 & 1), fract(now)), Light.b);
    // TextureMat[0].y: a stand-in steps back along the line of sight, so that real blocks always win against it
    float back = TextureMat[0].y;
    if (TextureMat[0].x > 0.5 && ColorModulator.w < 0.5) {
        // where a pack lets the last real blocks fade into the sky, the far shape steps in front of them
        vec2 p = abs(at.xz);
        back = -7.0 * smoothstep(0.74, 0.80, pow(p.x * p.x * p.x + p.y * p.y * p.y, 1.0 / 3.0) / FogRenderDistanceEnd);
    }
    gl_Position = ProjMat * ModelViewMat * vec4(at + normalize(at) * back, 1.0);
}
