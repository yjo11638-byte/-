package genesis;

import java.io.*;
import java.nio.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL33C.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import com.mojang.blaze3d.opengl.GlTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import static java.lang.Math.*;
import static genesis.Rite.*;

/** Retained meshes, world-space lighting, and an HDR postprocess over the game target. */
final class Vision {
    record Part(String name, int parent, Vector3f pivot, int first, int count) {}
    static final ArrayList<Part> parts=new ArrayList<>();
    static final Map<String,Part> byName=new HashMap<>();
    static int vao,vbo,fb,output,hdr,ink,w,h,ms,msColor,msDepth;
    static int depthTex,warp,hole,sky,mesh,lens,program,modelLoc,gainLoc,kindLoc;
    static boolean zeroToOne,logged;
    static long recent;
    static void release(){
        if(hdr==0)return;
        glDeleteFramebuffers(fb);
        glDeleteFramebuffers(ms);
        glDeleteRenderbuffers(msColor);
        glDeleteRenderbuffers(msDepth);
        glDeleteTextures(hdr);glDeleteTextures(warp);glDeleteTextures(depthTex);
        hdr=warp=depthTex=w=h=0;
        fb=glGenFramebuffers();ms=glGenFramebuffers();
        msColor=glGenRenderbuffers();msDepth=glGenRenderbuffers();
    }
    static final float[] flo=new float[16];
    static final Map<Integer,Map<String,Integer>> locations=new HashMap<>();
    static int loc(String name){return locations.computeIfAbsent(program,k->new HashMap<>()).computeIfAbsent(name,k->glGetUniformLocation(program,k));}
    static void i(String n,int v){glUniform1i(loc(n),v);}
    static void f(String n,float v){glUniform1f(loc(n),v);}
    static void vec(String n,Vector3f v){glUniform3f(loc(n),v.x,v.y,v.z);}
    static void mat(String n,Matrix4f m){glUniformMatrix4fv(loc(n),false,m.get(flo));}
    static byte[] bytes(String file)throws IOException{
        try(var in=Vision.class.getResourceAsStream("/assets/aetherfall/genesis/"+file)){
            if(in==null)throw new FileNotFoundException(file);
            return in.readAllBytes();
        }
    }
    static int shader(int type,String file)throws IOException{
        int s=glCreateShader(type);
        glShaderSource(s,new String(bytes(file),java.nio.charset.StandardCharsets.UTF_8));
        glCompileShader(s);
        if(glGetShaderi(s,GL_COMPILE_STATUS)==0)throw new IOException(file+" shader error "+glGetShaderInfoLog(s));
        return s;
    }
    static int compile(String vertex,String frag)throws IOException{
        int p=glCreateProgram(),a=shader(GL_VERTEX_SHADER,vertex),b=shader(GL_FRAGMENT_SHADER,frag);
        glAttachShader(p,a);glAttachShader(p,b);
        glLinkProgram(p);glDeleteShader(a);glDeleteShader(b);
        if(glGetProgrami(p,GL_LINK_STATUS)==0)throw new IOException(glGetProgramInfoLog(p));
        return p;
    }
    static void initialize()throws IOException{
        sky=compile("quad.vert","sky.frag");
        mesh=compile("metal.vert","metal.frag");
        lens=compile("quad.vert","lens.frag");
        hole=compile("quad.vert","hole.frag");
        byte[] data=bytes("temple.bin");
        ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        ByteBuffer vertices=BufferUtils.createByteBuffer(data.length);
        int count=b.getInt();
        for(int j=0;j<count;j++){
            byte[] name=new byte[32];b.get(name);
            Part part=new Part(new String(name,java.nio.charset.StandardCharsets.US_ASCII).trim(),b.getInt(),
                new Vector3f(b.getFloat(),b.getFloat(),b.getFloat()),vertices.position()/40,b.getInt());
            if(!part.name.equals("rock"))soften(b,b.position(),part.count);
            vertices.put(data,b.position(),part.count*40); b.position(b.position()+part.count*40);
            parts.add(part);byName.put(part.name,part);
        }
        vertices.flip();vao=glGenVertexArrays();glBindVertexArray(vao);
        vbo=glGenBuffers();glBindBuffer(GL_ARRAY_BUFFER,vbo);glBufferData(GL_ARRAY_BUFFER,vertices,GL_STATIC_DRAW);
        for(int a=0;a<3;a++){glEnableVertexAttribArray(a);glVertexAttribPointer(a,a==2?4:3,GL_FLOAT,false,40,a*12L);}
        var img=ImageIO.read(new ByteArrayInputStream(bytes("firmament.png")));
        int iw=img.getWidth(),ih=img.getHeight();
        ByteBuffer texels=BufferUtils.createByteBuffer(iw*ih*4).order(ByteOrder.BIG_ENDIAN);
        for(int rgb:img.getRGB(0,0,iw,ih,null,0,iw))texels.putInt((rgb<<8)|255);
        ink=glGenTextures();bind(2,ink);
        int row=glGetInteger(GL_UNPACK_ROW_LENGTH),sp=glGetInteger(GL_UNPACK_SKIP_PIXELS),sr=glGetInteger(GL_UNPACK_SKIP_ROWS);
        glPixelStorei(GL_UNPACK_ROW_LENGTH,0);glPixelStorei(GL_UNPACK_SKIP_PIXELS,0);glPixelStorei(GL_UNPACK_SKIP_ROWS,0);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,iw,ih,0,GL_RGBA,GL_UNSIGNED_BYTE,texels.flip());
        glPixelStorei(GL_UNPACK_ROW_LENGTH,row);glPixelStorei(GL_UNPACK_SKIP_PIXELS,sp);glPixelStorei(GL_UNPACK_SKIP_ROWS,sr);
        System.out.println("[GENESIS] texture stride "+row+" skip "+sp+","+sr);
        glGenerateMipmap(GL_TEXTURE_2D);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
        fb=glGenFramebuffers();output=glGenFramebuffers();
        ms=glGenFramebuffers();msColor=glGenRenderbuffers();msDepth=glGenRenderbuffers();
        // Drivers finish shader compilation on first use. Do that while the world loads.
        w=h=4;int tiny=plate();w=h=0;
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,output);attach(GL_COLOR_ATTACHMENT0,tiny);glViewport(0,0,4,4);
        for(int p:new int[]{hole,lens,sky,mesh}){glUseProgram(p);glDrawArrays(GL_TRIANGLES,0,3);}
        attach(GL_COLOR_ATTACHMENT0,0);glDeleteTextures(tiny);
        smooth=smooth && glGetInteger(GL_MAX_SAMPLES)>=4;
        zeroToOne=GL.getCapabilities().GL_ARB_clip_control && glGetInteger(0x935D)==0x935F;
        System.out.println("[GENESIS] "+glGetString(GL_RENDERER)+" mesh="+vertices.limit()/120+" tris z01="+zeroToOne);
    }
    /** Averages face normals across shallow creases so curved plates shade as curves. */
    static void soften(ByteBuffer b,int start,int count){
        long[] keys=new long[count];
        float[] n=new float[count*3];
        var shared=new HashMap<Long,int[]>(count);
        for(int v=0;v<count;v++){
            int o=start+v*40;
            long k=b.getInt(o)*0x9E3779B97F4A7C15L;
            k=(k^k>>>29^b.getInt(o+4))*0xBF58476D1CE4E5B9L;
            k=(k^k>>>31^b.getInt(o+8))*0x94D049BB133111EBL;
            keys[v]=k;
            for(int a=0;a<3;a++)n[v*3+a]=b.getFloat(o+12+a*4);
            int[] list=shared.get(k);
            if(list==null)list=new int[]{1,v,0,0,0,0,0};
            else{
                if(list[0]+1==list.length)list=Arrays.copyOf(list,list.length*2);
                list[++list[0]]=v;
            }
            shared.put(k,list);
        }
        for(int v=0;v<count;v++){
            float x=0,y=0,z=0,nx=n[v*3],ny=n[v*3+1],nz=n[v*3+2];
            int[] list=shared.get(keys[v]);
            for(int j=1;j<=list[0];j++){
                int q=list[j]*3;
                if(nx*n[q]+ny*n[q+1]+nz*n[q+2]>.55f){x+=n[q];y+=n[q+1];z+=n[q+2];}
            }
            float l=(float)sqrt(x*x+y*y+z*z);
            if(l<1e-6f)continue;
            int o=start+v*40+12;
            b.putFloat(o,x/l);b.putFloat(o+4,y/l);b.putFloat(o+8,z/l);
        }
    }
    static void bind(int slot,int id){
        glActiveTexture(GL_TEXTURE0+slot);glBindTexture(GL_TEXTURE_2D,id);
    }
    static void attach(int attachment,int tex){
        glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,attachment,GL_TEXTURE_2D,tex,0);
    }
    static int plate(){
        int id=glGenTextures();bind(0,id);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA16F,w,h,0,GL_RGBA,GL_FLOAT,0L);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAX_LEVEL,6);
        return id;
    }
    static void target(int width,int height){
        if(w==width&&h==height)return;
        w=width;h=height;
        if(hdr!=0){glDeleteTextures(hdr);glDeleteTextures(warp);glDeleteTextures(depthTex);}
        depthTex=glGenTextures();bind(0,depthTex);
        glTexImage2D(GL_TEXTURE_2D,0,GL_DEPTH_COMPONENT32F,w,h,0,GL_DEPTH_COMPONENT,GL_FLOAT,0L);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAX_LEVEL,0);
        warp=plate();hdr=plate();
        attach(GL_COLOR_ATTACHMENT0,hdr);
        if(smooth){
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,ms);
            int original=glGetInteger(GL_RENDERBUFFER_BINDING);
            glBindRenderbuffer(GL_RENDERBUFFER,msColor);
            glRenderbufferStorageMultisample(GL_RENDERBUFFER,4,GL_RGBA16F,w,h);
            glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_RENDERBUFFER,msColor);
            glBindRenderbuffer(GL_RENDERBUFFER,msDepth);
            glRenderbufferStorageMultisample(GL_RENDERBUFFER,4,GL_DEPTH_COMPONENT32F,w,h);
            glFramebufferRenderbuffer(GL_DRAW_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,msDepth);
            glBindRenderbuffer(GL_RENDERBUFFER,original);
            smooth=glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE;
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fb);
        }
        System.out.println("[GENESIS] MSAA4 "+smooth);
    }
    static class State implements AutoCloseable {
        final int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        final int array=glGetInteger(GL_VERTEX_ARRAY_BINDING),buffer=glGetInteger(GL_ARRAY_BUFFER_BINDING),draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        final int prog=glGetInteger(GL_CURRENT_PROGRAM),activeSlot=glGetInteger(GL_ACTIVE_TEXTURE),dep=glGetInteger(GL_DEPTH_FUNC);
        final boolean write=glGetBoolean(GL_DEPTH_WRITEMASK);
        final int[] switches={GL_BLEND,GL_DEPTH_TEST,GL_SCISSOR_TEST,GL_CULL_FACE,GL_FRAMEBUFFER_SRGB,GL_MULTISAMPLE};
        final int[] tex=new int[3],samp=new int[3], viewport=new int[4];
        final boolean[] enabled=new boolean[switches.length];
        State(){
            glGetIntegerv(GL_VIEWPORT,viewport);
            for(int j=0;j<switches.length;j++){enabled[j]=glIsEnabled(switches[j]);glDisable(switches[j]);}
            for(int j=0;j<3;j++){
                glActiveTexture(GL_TEXTURE0+j);tex[j]=glGetInteger(GL_TEXTURE_BINDING_2D);
                samp[j]=glGetInteger(GL_SAMPLER_BINDING);glBindSampler(j,0);
            }
        }
        public void close(){
            for(int j=0;j<switches.length;j++)if(enabled[j])glEnable(switches[j]);else glDisable(switches[j]);
            for(int j=0;j<3;j++){bind(j,tex[j]);glBindSampler(j,samp[j]);}
            glActiveTexture(activeSlot);glBindVertexArray(array);glBindBuffer(GL_ARRAY_BUFFER,buffer);
            glUseProgram(prog);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
            glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
            glDepthMask(write);glDepthFunc(dep);
        }
    }
    static void use(int p,float time){
        glUseProgram(program=p);f("t",time);i("soft",soft?1:0);i("ink",2);
    }
    static Matrix4f local(CameraRenderState cam,Cast c){
        var offset=c.origin.subtract(cam.pos);
        return new Matrix4f().translation((float)offset.x,(float)offset.y,(float)offset.z)
            .rotateY((float)-toRadians(c.yaw)).rotateX((float)(-PI*.5));
    }
    static Vector3f project(Matrix4f clip,Vector3f p,float radius){
        var u=new Vector4f(p,1).mul(clip);
        return new Vector3f(u.x/u.w*.5f+.5f,u.y/u.w*.5f+.5f,u.w<=.001f?-1:radius/u.w);
    }
    /** Disk normal: tipped toward the caster's front so the far rim arches over the shadow. */
    static final Vector3f AXIS=new Vector3f(.23f,-.27f,1).normalize();
    static float surge(Cast c){return c.radius*(float)pow(clamp((c.time-10)/1.81f,0,1),.78);}
    static final Vector3f CENTER=new Vector3f(-.35f,-1.46f,4.69f);
    static float fold(float t){return 1-(float)pow(1-ease(8,9.29,t),1.69);}
    static Vector3f sun(float t){return new Vector3f(0,-16,75).lerp(CENTER,fold(t));}
    static float solar(float t){return 17.5f*ease(5,6.72,t)*(1-fold(t));}
    static void paint(GameRenderer r,Cast c,Collection<Cast> all,Matrix4f projection)throws IOException{
        var main=r.mainRenderTarget();
        if(!(main.getColorTexture() instanceof GlTexture color)||!(main.getDepthTexture() instanceof GlTexture depth)){
            if(!logged)System.err.println("[GENESIS] OpenGL is required for the effect");
            logged=true;return;
        }
        try(State ignored=new State()){
            if(vao==0)initialize();
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fb);target(main.width,main.height);
            glBindVertexArray(vao);glViewport(0,0,w,h);
            bind(0,color.glId());bind(1,depth.glId());bind(2,ink);
            var cam=r.gameRenderState().levelRenderState.cameraRenderState;
            var vp=new Matrix4f(projection).mul(cam.viewRotationMatrix);
            var frame=local(cam,c);var clip=new Matrix4f(vp).mul(frame);
            var eye=new Matrix4f(frame).invert().getTranslation(new Vector3f());
            float t=c.time;
            if(smooth){
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER,ms);glEnable(GL_MULTISAMPLE);
                glEnable(GL_DEPTH_TEST);glDepthMask(true);glDepthFunc(GL_ALWAYS);
            }
            use(sky,t);
            vec("eye",eye);mat("inverseClip",new Matrix4f(clip).invert());
            f("limit",c.radius);i("original",0);i("depthMap",1);
            glDrawArrays(GL_TRIANGLES,0,3);
            bind(1,0);if(!smooth)attach(GL_DEPTH_ATTACHMENT,depth.glId());
            glEnable(GL_DEPTH_TEST);glDepthFunc(GL_GEQUAL);glDepthMask(true);
            use(mesh,t);i("remap",zeroToOne?0:1);
            modelLoc=loc("model");gainLoc=loc("gain");kindLoc=loc("kind");
            for(var cast:all){
                Matrix4f space=local(cam,cast);
                mat("clip",new Matrix4f(vp).mul(space));
                Vector3f pos=space.invert().getTranslation(new Vector3f());
                vec("eye",pos);f("t",cast.time);
                stage(cast,pos.length(),cast==c);
            }
            glDisable(GL_DEPTH_TEST);
            if(smooth){
                glBindFramebuffer(GL_READ_FRAMEBUFFER,ms);
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fb);
                boolean near=solar(t)>.3f;
                if(near)attach(GL_DEPTH_ATTACHMENT,depthTex);
                glBlitFramebuffer(0,0,w,h,0,0,w,h,GL_COLOR_BUFFER_BIT|(near?GL_DEPTH_BUFFER_BIT:0),GL_NEAREST);
            }
            attach(GL_DEPTH_ATTACHMENT,0);
            glDepthMask(false);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,output);
            int image=hdr;
            if(solar(t)>.3f){
                attach(GL_COLOR_ATTACHMENT0,warp);
                bind(0,hdr);bind(1,smooth?depthTex:depth.glId());
                use(hole,t);i("hdr",0);i("depthMap",1);
                mat("clip",clip);mat("inverseClip",new Matrix4f(clip).invert());
                vec("eye",eye);vec("hole",sun(t));vec("axis",AXIS);
                f("solar",solar(t));f("spread",ease(5.25,7.1,t));
                glDrawArrays(GL_TRIANGLES,0,3);
                bind(1,0);image=warp;
            }
            attach(GL_COLOR_ATTACHMENT0,color.glId());
            bind(0,image);glGenerateMipmap(GL_TEXTURE_2D);
            use(lens,t);i("hdr",0);f("aspect",(float)w/h);
            float px=.5f*cam.projectionMatrix.m11();
            vec("focus",project(clip,CENTER,px));
            vec("eclipse",project(clip,sun(t),solar(t)*px));
            mat("inverseClip",new Matrix4f(clip).invert());
            vec("eye",eye);vec("core",CENTER);f("shell",surge(c));
            glDrawArrays(GL_TRIANGLES,0,3);
            attach(GL_COLOR_ATTACHMENT0,0);
            if(!logged){
                System.out.printf("[GENESIS] target %dx%d GL status=%x%n",w,h,glGetError());logged=true;
            }
        }
    }
    static void draw(String name,Matrix4f m,float strength,int kind){
        if(strength<.002f)return;
        Part p=byName.get(name);
        glUniformMatrix4fv(modelLoc,false,m.get(flo));glUniform1f(gainLoc,strength);glUniform1i(kindLoc,kind);
        glDrawArrays(GL_TRIANGLES,p.first,p.count);
    }
    static float sn(double x){return (float)sin(x);}
    static float cs(double x){return (float)cos(x);}
    static Matrix4f at(float x,float y,float z){return new Matrix4f().translation(x,y,z);}
    static void stage(Cast c,float dist,boolean primary){
        float t=c.time;
        if(t>=9.30f&&t<10.0f)return;
        float collapse=fold(t);
        float returnLight=ease(10.14,11.35,t);
        float gone=ease(11.98,14.60,t);
        float open=ease(5.2,7.93,t)-ease(8.24,9.28,t);
        float materialize=ease(2.42,4.95,t);
        float height=10*(1-materialize)+sn(t*.83)*1.44f+12*gone;
        float exit=(1-collapse)+returnLight;
        int lod=!primary||dist>184?2:dist>100?1:0;
        f("dissolve",0);f("reveal",1);
        if(t>2 && t<14.25){
            float rift=(ease(2,2.76,t)*(1-collapse)+returnLight*.52f)*(1-ease(12.62,14.25,t));
            draw("rift",at(0,0,94).scale(rift,1,ease(2,2.6,t)*(1-ease(8.1,9,t)+returnLight)*(1-ease(13,14.25,t))).translate(0,0,-94),rift*.73f,0);
        }
        float seal=ease(.01,1.85,t)*(1-collapse)+ease(10.07,10.55,t)*(1-ease(11.9,14.4,t));
        if(seal>.002){
            draw("seal",at(0,0,.13f).rotateZ(.135f*t).scale(seal,seal,1),seal*.92f,0);
            if(t<9.3 && lod==0)draw("seal",at(0,0,.08f+1.28f*ease(.5,2,t)).rotateZ(-.21f*t).scale(.185f*seal),.39f*seal,0);
        }
        if(t>2.42f && gone<1 && exit>0){
            var bones=new Matrix4f[parts.size()];
            f("reveal",materialize);f("dissolve",gone);
            float scale=max(.003f,1-collapse+returnLight);
            var root=new Matrix4f().translation(CENTER).scale(scale).translate(-CENTER.x,-CENTER.y,-CENTER.z+height);
            for(int j=0;j<parts.size();j++){
                Part p=parts.get(j);
                if(j>0&&p.parent==-1)break;
                Matrix4f m=bones[j]=p.parent<0?new Matrix4f(root):new Matrix4f(bones[p.parent]);
                m.translate(p.pivot);
                float side=p.name.endsWith("L")?1:-1;
                switch(p.name){
                    case "head"->m.rotateX(.28f-.22f*materialize+.21f*collapse+.12f*gone);
                    case "halo"->m.rotateY(.135f*t);
                    case "halo2"->m.rotateY(-.086f*t);
                    case "armL","armR"->m.rotateY(side*(.47f*open-.27f*(1-materialize)));
                    case "foreL","foreR"->m.rotateY(side*.23f*open);
                    case "handL","handR"->m.rotateY(-side*.36f*open);
                    case "wingL","wingR"->m.rotateY(side*(.12f*materialize-.49f*(1-materialize)+.045f*sn(t*.9)));
                }
                m.translate(-p.pivot.x,-p.pivot.y,-p.pivot.z);
                draw(p.name,m,exit*(1-.30f*returnLight),4);
            }
        }
        f("reveal",1);f("dissolve",0);
        if(t>5 && t<9.29){
            Vector3f sun=sun(t);
            float size=solar(t);
            if(size>.02f){
                Matrix4f center=new Matrix4f().translation(sun);
                if(!primary){ // The nearest cast owns the ray-bent sun. Others use the modelled one.
                    draw("sun",new Matrix4f(center).scale(size),1,1);
                    draw("disk",new Matrix4f(center).rotateY(-.17f).rotateX(.102f).rotateZ(t*.54f).scale(size),.87f,0);
                }
                float align=ease(6.20,7.98,t);
                for(int ring=0;ring<4;ring++){
                    float amount=ease(5.02+.19*ring,6.6+.14*ring,t)*(1-collapse);
                    if(amount<.002f)continue;
                    float radius=amount*(40+ring*15);
                    float angle=(1-align)*(.73f*ring+.24f*t)+align*.25f;
                    float tilt=(1-align)*(.48f+.61f*ring)+align*.49f;
                    var basis=new Matrix4f(center).rotateY(angle).rotateX(tilt).rotateZ((ring%2==0?1:-1)*(.1f*t+.15f*ring));
                    draw("orbit",new Matrix4f(basis).scale(radius),.61f,0);
                    for(int j=0;j<10;j++){
                        float u=j*.628319f+t*(.19f+.038f*ring);
                        draw("moon",new Matrix4f(basis).translate(radius*cs(u),radius*sn(u),0)
                            .rotateX(t*.56f+j).scale((j%3==0?2.04f:.90f)*amount),.95f,0);
                    }
                }
            }
        }
        if(t<9.29){
            int count=lod==0?84:lod==1?56:34;
            for(int j=0;j<count;j++){
                float a=j*2.399964f+.027f*t;
                float up=ease(.05+(j%11)*.087,2.8+(j%5)*.41,t);
                float d=(8+j%13*2.6f)*(1-collapse);
                if(sn(a)<-.62f && d>6 && t<3.5f)up*=ease(1.7,3.5,t);
                float size=up*(.21f+(.5f+.5f*sn(j*11.37))*.82f)*(1-collapse);
                float z=-1.5f+up*(4+j%19*1.07f+sn(j+t));
                draw("rock",at(d*cs(a)+collapse*CENTER.x,d*sn(a)+collapse*CENTER.y,z*(1-collapse)+4.69f*collapse)
                        .rotateY(j+.38f*t).rotateX(j*.14f+.2f*t).scale(size),up,0);
            }
        }
        if(t>8.1 && (t<9.30 || t>10.045 && t<10.30)){
            float size=.035f+(.174f+1.55f*ease(6,65,dist))*(1-collapse)*ease(8.1,8.6,t)+ease(10,10.3,t)*2;
            draw("point",new Matrix4f().translation(CENTER).scale(size),1,3);
        }
        if(t>10.0 && t<12.13){
            float rad=surge(c), g=1-ease(11.05,12.1,t);
            int src=glGetInteger(GL_BLEND_SRC_RGB),dst=glGetInteger(GL_BLEND_DST_RGB),sa=glGetInteger(GL_BLEND_SRC_ALPHA),da=glGetInteger(GL_BLEND_DST_ALPHA);
            glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glDepthMask(false);
            vec("core",CENTER);f("shell",rad);
            draw("sun",new Matrix4f().translation(CENTER).scale(rad*1.004f),g,2);
            glDepthMask(true);glDisable(GL_BLEND);glBlendFuncSeparate(src,dst,sa,da);
        }
        if(t>12 && gone<1){
            for(int j=0;j<(lod==2?65:142);j++){
                float u=ease(12.+(j%13)*.074,14.83,t);
                float d=24+(j%17)*4.4f;
                draw("point",at(d*cs(14.27*j+.061*t),52+36*sn(j*22.6),20+(j%27)*5+30*u)
                  .rotateY(j).scale(.26f*sn(PI*u),.18f*sn(PI*u),.43f*sn(PI*u)),.74f*(1-u),0);
            }
        }
    }
}
