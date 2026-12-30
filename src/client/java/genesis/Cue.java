package genesis;

/** Cue sheet of 창세 이전, in seconds. The shaders receive the same numbers through //CUES.
 * BANG is Authority.IMPACT: the server's damage and the flash are one moment. The thunder comes after the light. */
final class Cue {
    static final float GRIP=2.9f, TEAR=4.85f, IGNITE=5.9f, CRACK=8.9f, HUSH=10f, POINT=10.3f, BANG=11f, THUNDER=11.35f, END=15f, CLOSED=26f; // the overload runs out fifteen seconds after the blast
    static final String GLSL="const float TEAR="+TEAR+",IGNITE="+IGNITE+",CRACK="+CRACK+",POINT="+POINT+",BANG="+BANG+";\n"
        // An invalid number in one pixel would be spread over the screen by the bloom. The lab paints it magenta, to be found.
        +"vec3 whole(vec3 c){return any(isnan(c))||any(isinf(c))?"+(Boolean.getBoolean("genesis.alarm")?"vec3(9e3,0.,9e3)":"vec3(0.)")+":clamp(c,-6e4,6e4);}\n";
    private Cue(){}
}
