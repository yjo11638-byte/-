package genesis;

import java.io.IOException;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import static genesis.Cue.*;
import static genesis.Rite.*;
import static genesis.Vision.*;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL33C.*;

/** The one crack: the bolts that ran out of the hole in the first film, large enough for the whole picture.
 * It is drawn into a texture of its own, because light that crosses must not add up, and the lens lays it over the scene. */
final class Fracture {
    static int vein,veinVao,buffer,strokes,field,fieldFb;
    static int mirror,glassArray,glassStore,vertices;
    static final Vector3f origin=new Vector3f();
    static void load()throws IOException{
        vein=compile("vein.vert","vein.frag");
        byte[] data=bytes("fracture.bin");
        var b=BufferUtils.createByteBuffer(data.length).put(data).flip();
        strokes=b.getInt();
        if(b.remaining()!=strokes*32)throw new IOException("Unmatched fracture");
        veinVao=glGenVertexArrays();glBindVertexArray(veinVao);
        buffer=glGenBuffers();glBindBuffer(GL_ARRAY_BUFFER,buffer);
        glBufferData(GL_ARRAY_BUFFER,b.slice(4,strokes*32),GL_STATIC_DRAW);
        java.lang.ref.Reference.reachabilityFence(b);   // the memory belongs to it and is read by its address
        for(int j=0;j<2;j++){glEnableVertexAttribArray(j);glVertexAttribPointer(j,4,GL_FLOAT,false,32,j*16L);glVertexAttribDivisor(j,1);}
        mirror=compile("mirror.vert","mirror.frag");
        byte[] triangles=bytes("mirror.bin");
        var glass=BufferUtils.createByteBuffer(triangles.length).put(triangles).flip();
        vertices=glass.getInt();
        if(vertices<=0||vertices%3!=0||glass.remaining()!=vertices*32)throw new IOException("Invalid mirror");
        glassArray=glGenVertexArrays();glBindVertexArray(glassArray);
        glassStore=glGenBuffers();glBindBuffer(GL_ARRAY_BUFFER,glassStore);
        glBufferData(GL_ARRAY_BUFFER,glass.slice(4,vertices*32),GL_STATIC_DRAW);
        java.lang.ref.Reference.reachabilityFence(glass);
        for(int j=0;j<2;j++){
            glEnableVertexAttribArray(j);glVertexAttribPointer(j,4,GL_FLOAT,false,32,j*16L);
        }
    }
    static void unload(){
        glDeleteProgram(vein);glDeleteVertexArrays(veinVao);glDeleteBuffers(buffer);
        glDeleteProgram(mirror);glDeleteVertexArrays(glassArray);glDeleteBuffers(glassStore);
    }
    /** Draw the scene engraved on each shard. Use the idle HDR target, never
     * sample the current output. Observers keep their own continuous view. */
    static int refract(Cast c,Vector3f pit,int image,boolean torn){
        float t=c.time;
        boolean burst=t>BANG+.025f&&t<BANG+1.25f;
        if(!c.mine()||soft||!(burst||torn&&t>CRACK+.09f))return image;
        int target=image==hdr?warp:hdr;
        attach(GL_COLOR_ATTACHMENT0,target);bind(0,image);
        use(mirror,t);i("hdr",0);i("field",3);
        if(burst)bind(3,0);
        f("aspect",(float)w/h);f("pixel",1f/h);
        glUniform2f(loc("origin"),burst?.5f:origin.x,burst?.5f:origin.y);
        f("radius",burst?0:max(0,pit.z));
        glBindVertexArray(glassArray);
        i("ground",1);glDrawArrays(GL_TRIANGLES,0,3);
        i("ground",0);glDrawArrays(GL_TRIANGLES,0,vertices);
        glBindVertexArray(vao);
        return target;
    }
    static void release(){
        if(field!=0){glDeleteTextures(field);glDeleteFramebuffers(fieldFb);}
        field=fieldFb=0;
    }
    /** Leaves the crack in texture slot 3. False while there is none. */
    static boolean draw(Cast c,Vector3f pit){
        float t=c.time;
        if(t<=CRACK||t>=POINT)return false;
        float asp=(float)w/h,rim=pit.z>0?pit.z:0,scale,bold=1;
        if(c.mine()&&!soft){
            // It starts at the hole. When that lies far from where the caster looks, it starts in the middle of the view instead.
            float off=pit.z>0?ease(.34,.62,max(abs(pit.x-.5f),abs(pit.y-.5f))):1;
            origin.set(off<1?pit.x+(.5f-pit.x)*off:.5f,off<1?pit.y+(.5f-pit.y)*off:.5f,0);
            rim*=1-off;
            // Large enough for the farthest corner of any picture, wherever the hole stands in it.
            scale=max(1,max(max(origin.x,1-origin.x)*asp/1.35f,max(origin.y,1-origin.y)));
        }else{
            // Everybody else keeps the picture and sees it run through the sky, as far from the hole as in the first film.
            if(pit.z<=0||abs(pit.x-.5f)>1.6f||abs(pit.y-.5f)>1.6f)return false;
            origin.set(pit.x,pit.y,0);
            float whole=Vow.sample(t,Vow.PIT+3);                // of the hole as it was before it began to shrink
            scale=min(1,3.4f*pit.z*whole/max(.01f,solar(t)));
            bold=min(3,1+.35f/max(.1f,scale));                  // seen from afar the same crack would be thinner than a pixel
        }
        // At the very end it lies in the same place as the point of the lens: in the middle of the dark.
        float home=ease(POINT-.34,POINT-.06,t);
        if(c.mine()&&!soft)origin.lerp(new Vector3f(.5f,.5f,0),home);
        int[] keep={glGetInteger(GL_BLEND_SRC_RGB),glGetInteger(GL_BLEND_DST_RGB),glGetInteger(GL_BLEND_SRC_ALPHA),glGetInteger(GL_BLEND_DST_ALPHA)};
        int equation=glGetInteger(GL_BLEND_EQUATION_RGB);
        float[] clear=new float[4];glGetFloatv(GL_COLOR_CLEAR_VALUE,clear);
        if(field==0){
            field=glGenTextures();bind(3,field);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,0L);
            for(int k:new int[]{GL_TEXTURE_MIN_FILTER,GL_TEXTURE_MAG_FILTER})glTexParameteri(GL_TEXTURE_2D,k,GL_LINEAR);
            for(int k:new int[]{GL_TEXTURE_WRAP_S,GL_TEXTURE_WRAP_T})glTexParameteri(GL_TEXTURE_2D,k,GL_CLAMP_TO_EDGE);
            fieldFb=glGenFramebuffers();
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fieldFb);attach(GL_COLOR_ATTACHMENT0,field);
        }else bind(3,0);
        try{
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fieldFb);
            glClearColor(0,0,0,0);glClear(GL_COLOR_BUFFER_BIT);
            glBindVertexArray(veinVao);
            glEnable(GL_BLEND);glBlendEquation(GL_MAX);glBlendFunc(GL_ONE,GL_ONE);
            use(vein,t);f("aspect",asp);f("scale",scale);glUniform2f(loc("origin"),origin.x,origin.y);
            f("front",rim/scale+Vow.smooth(t,Vow.CRACK));f("left",Vow.smooth(t,Vow.CRACK+1));
            f("pixel",1f/h);f("rim",rim);f("bold",bold);
            glDrawArraysInstanced(GL_TRIANGLE_STRIP,0,4,strokes);
        }finally{
            glBlendEquation(equation);glDisable(GL_BLEND);glBlendFuncSeparate(keep[0],keep[1],keep[2],keep[3]);
            glClearColor(clear[0],clear[1],clear[2],clear[3]);
            glBindVertexArray(vao);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,output);
            bind(3,field);
        }
        return true;
    }
}
