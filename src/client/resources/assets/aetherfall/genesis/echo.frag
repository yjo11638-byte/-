#version 330 core
in vec2 uv;
out vec4 outColor;
uniform sampler2D depthMap,ink;
uniform mat4 inverseClip;
uniform vec3 eye;
uniform float t,heaven,wide,dim;
//CUES
//WOUND
// After the ceremony: only the hole in the sky and the cooling ground. Laid over the finished picture, nothing is copied.
void main(){
    float dep=texture(depthMap,uv).r;
    if(isnan(dep)||isinf(dep))dep=0.;
    vec4 horizon=inverseClip*vec4(uv*2.-1.,.001,1.);
    vec3 ray=normalize(horizon.xyz/horizon.w-eye);
    float reach=(heaven-eye.z)/max(ray.z,.0001);
    if(ray.z<=.004||eye.z>=heaven)discard;
    if(dep>.000001){
        vec4 q=inverseClip*vec4(uv*2.-1.,dep,1.);
        if(length(q.xyz/q.w-eye)<reach)discard;
    }
    outColor=wound(eye.xy+ray.xy*reach,wide,ray,t,dim,1.);
    outColor.rgb=whole(outColor.rgb);
    if(outColor.a+outColor.r<.004)discard;
}
