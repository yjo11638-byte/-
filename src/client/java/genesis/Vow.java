package genesis;
import java.io.*;
import java.nio.*;
import org.joml.*;
/** The 30 Hz track written by Atelier/motion.py. One sample drives the hands, the edge of the
 * portal they hold, the black hole with its rings, the crack and the camera, so none of them can drift apart.
 * Frame: pin 3 | pit 4 | eye 3 | look 3 | gaze 3 | axis 3 | spin | fall | crack 2 | 4 rings * 4 | joints * (quaternion 4, origin 3). */
final class Vow {
    static final int FRAMES=451, HEAD=39, BONE=7, PIN=0, PIT=3, EYE=7, LOOK=10, GAZE=13, AXIS=16, SPIN=19, FALL=20, CRACK=21, RINGS=23;
    static int count, stride;
    static float[] data;
    static final Matrix4f model=new Matrix4f();
    static final Quaternionf turn=new Quaternionf(), next=new Quaternionf();
    static final Vector3f seam=new Vector3f();
    static void load()throws IOException{
        var b=ByteBuffer.wrap(Vision.bytes("vow.bin")).order(ByteOrder.LITTLE_ENDIAN);
        int frames=b.getInt();count=b.getInt();stride=HEAD+count*BONE;
        if(count!=48||frames!=FRAMES||b.getInt()!=HEAD||b.remaining()!=4*frames*stride)throw new IOException("Unmatched Aion rig");
        var d=new float[frames*stride];b.asFloatBuffer().get(d);data=d;
    }
    private static float key(float t){return java.lang.Math.clamp(t*30,0,FRAMES-1.0001f);}
    static float sample(float t,int at){
        float k=key(t);int i=(int)k,a=i*stride+at;var d=data;
        return d[a]+(d[a+stride]-d[a])*(k-i);
    }
    /** Cubic through the neighbouring samples: a camera shows the corners of a linear path. */
    static float smooth(float t,int at){
        float k=key(t),u;int i=(int)k;u=k-i;var d=data;
        float p1=d[i*stride+at],p2=d[(i+1)*stride+at];
        float p0=i>0?d[(i-1)*stride+at]:p1,p3=i+2<FRAMES?d[(i+2)*stride+at]:p2;
        return p1+.5f*u*(p2-p0+u*(2*p0-5*p1+4*p2-p3+u*(3*(p1-p2)+p3-p0)));
    }
    static Vector3f point(float t,int at,Vector3f to){return to.set(smooth(t,at),smooth(t,at+1),smooth(t,at+2));}
    static void gate(float t){
        Vision.vec("pin",seam.set(sample(t,PIN),sample(t,PIN+1),sample(t,PIN+2)));
    }
    static Matrix4f pose(float t,int joint){
        float k=key(t);int i=(int)k,a=i*stride+HEAD+joint*BONE,b=a+stride;var d=data;float u=k-i;
        turn.set(d[a],d[a+1],d[a+2],d[a+3]).nlerp(next.set(d[b],d[b+1],d[b+2],d[b+3]),u);
        return model.translationRotate(d[a+4]+(d[b+4]-d[a+4])*u,d[a+5]+(d[b+5]-d[a+5])*u,d[a+6]+(d[b+6]-d[a+6])*u,turn);
    }
}
