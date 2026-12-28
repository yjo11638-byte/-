package genesis;

/** Cue sheet of 창세 이전, in seconds. The shaders receive the same numbers through //CUES.
 * BANG is Authority.IMPACT: the server's damage and the flash are one moment. The thunder comes after the light. */
final class Cue {
    static final float GRIP=2.9f, TEAR=4.85f, IGNITE=5.9f, CRACK=8.9f, POINT=10.3f, BANG=11f, THUNDER=11.35f, END=15f;
    static final String GLSL="const float TEAR="+TEAR+",IGNITE="+IGNITE+",CRACK="+CRACK+",POINT="+POINT+",BANG="+BANG+";\n";
    private Cue(){}
}
