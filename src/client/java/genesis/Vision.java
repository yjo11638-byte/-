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
import static genesis.Cue.*;

/** Retained meshes, world-space lighting, and an HDR postprocess over the game target. */
final class Vision {
    record Part(String name, int parent, Vector3f pivot, int first, int count) {}
    static final ArrayList<Part> parts=new ArrayList<>();
    static final Map<String,Part> byName=new HashMap<>();
    static int vao,vbo,fb,output,hdr,ink,w,h,ms,msColor,msDepth;
    static int depthTex,warp,hole,sky,mesh,lens,echo,program,modelLoc,gainLoc,kindLoc;
    static boolean zeroToOne,logged;
    static long recent;
    static void release(){
        if(hdr==0)return;
        glDeleteFramebuffers(fb);
        glDeleteFramebuffers(ms);
        glDeleteRenderbuffers(msColor);
        glDeleteRenderbuffers(msDepth);
        glDeleteTextures(hdr);glDeleteTextures(warp);glDeleteTextures(depthTex);Fracture.release();
        hdr=warp=depthTex=w=h=0;
        fb=glGenFramebuffers();ms=glGenFramebuffers();
        msColor=glGenRenderbuffers();msDepth=glGenRenderbuffers();
    }
    static final Vector3f aperture=new Vector3f();
    static final float[] flo=new float[16];
    static final Map<Integer,Map<String,Integer>> locations=new HashMap<>();
    static int loc(String name){return locations.computeIfAbsent(program,k->new HashMap<>()).computeIfAbsent(name,k->glGetUniformLocation(program,k));}
    static void i(String n,int v){glUniform1i(loc(n),v);}
    static void f(String n,float v){glUniform1f(loc(n),v);}
    static void vec(String n,Vector3f v){glUniform3f(loc(n),v.x,v.y,v.z);}
    static void mat(String n,Matrix4f m){glUniformMatrix4fv(loc(n),false,m.get(flo));}
    /** Only the marked lab game may read an unfinished asset from a folder. */
    static final java.nio.file.Path workshop=lab&&System.getProperty("genesis.assets")!=null?java.nio.file.Path.of(System.getProperty("genesis.assets")):null;
    static byte[] bytes(String file)throws IOException{
        if(workshop!=null&&java.nio.file.Files.isRegularFile(workshop.resolve(file)))return java.nio.file.Files.readAllBytes(workshop.resolve(file));
        try(var in=Vision.class.getResourceAsStream("/assets/aetherfall/genesis/"+file)){
            if(in==null)throw new FileNotFoundException(file);
            return in.readAllBytes();
        }
    }
    static int shader(int type,String file)throws IOException{
        int s=glCreateShader(type);
        var code=new String(bytes(file),java.nio.charset.StandardCharsets.UTF_8);
        if(code.contains("//PORTAL"))code=code.replace("//PORTAL",new String(bytes("rift.glsl"),java.nio.charset.StandardCharsets.UTF_8));
        if(code.contains("//REBIRTH"))code=code.replace("//REBIRTH",new String(bytes("rebirth.glsl"),java.nio.charset.StandardCharsets.UTF_8));
        if(code.contains("//WOUND"))code=code.replace("//WOUND",new String(bytes("wound.glsl"),java.nio.charset.StandardCharsets.UTF_8));
        glShaderSource(s,code.replace("//CUES",Cue.GLSL));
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
    /** Lab only: take changed shaders, meshes and tracks into the running game. */
    static void reload(){
        if(vao==0)return;
        release();Fracture.unload();
        for(int p:new int[]{sky,mesh,lens,hole,echo})glDeleteProgram(p);
        glDeleteVertexArrays(vao);glDeleteBuffers(vbo);glDeleteTextures(ink);glDeleteFramebuffers(fb);glDeleteFramebuffers(output);
        glDeleteFramebuffers(ms);glDeleteRenderbuffers(msColor);glDeleteRenderbuffers(msDepth);
        parts.clear();byName.clear();seeds.clear();locations.clear();vao=0;
    }
    static void initialize()throws IOException{
        Vow.load();Fracture.load();sky=compile("quad.vert","sky.frag");
        mesh=compile("metal.vert","metal.frag");
        lens=compile("quad.vert","lens.frag");
        hole=compile("quad.vert","hole.frag");
        echo=compile("quad.vert","echo.frag");
        byte[] data=bytes("temple.bin");
        ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        ByteBuffer vertices=BufferUtils.createByteBuffer(data.length);
        int count=b.getInt();
        for(int j=0;j<count;j++){
            byte[] name=new byte[32];b.get(name);
            Part part=new Part(new String(name,java.nio.charset.StandardCharsets.US_ASCII).trim(),b.getInt(),
                new Vector3f(b.getFloat(),b.getFloat(),b.getFloat()),vertices.position()/40,b.getInt());
            if(!part.name.equals("rock"))soften(b,b.position(),part.count);
            if(j==0||part.parent>=0){
                var g=new Vector3f[Math.max(18,part.count/346)];
                for(int k=0;k<g.length;k++){
                    int a=b.position()+40*(int)(((long)(k+29)*2654435761L)%part.count);
                    g[k]=new Vector3f(b.getFloat(a),b.getFloat(a+4),b.getFloat(a+8));
                }
                seeds.put(part.name,g);
            }
            vertices.put(data,b.position(),part.count*40); b.position(b.position()+part.count*40);
            parts.add(part);byName.put(part.name,part);
        }
        vertices.flip();vao=glGenVertexArrays();glBindVertexArray(vao);
        vbo=glGenBuffers();glBindBuffer(GL_ARRAY_BUFFER,vbo);glBufferData(GL_ARRAY_BUFFER,vertices,GL_STATIC_DRAW);
        java.lang.ref.Reference.reachabilityFence(vertices);
        for(int a=0;a<3;a++){glEnableVertexAttribArray(a);glVertexAttribPointer(a,a==2?4:3,GL_FLOAT,false,40,a*12L);}
        var img=ImageIO.read(new ByteArrayInputStream(bytes("firmament.png")));
        int iw=img.getWidth(),ih=img.getHeight();
        ByteBuffer texels=BufferUtils.createByteBuffer(iw*ih*4).order(ByteOrder.BIG_ENDIAN);
        for(int rgb:img.getRGB(0,0,iw,ih,null,0,iw))texels.putInt((rgb<<8)|255);
        ink=glGenTextures();bind(2,ink);
        int row=glGetInteger(GL_UNPACK_ROW_LENGTH),sp=glGetInteger(GL_UNPACK_SKIP_PIXELS),sr=glGetInteger(GL_UNPACK_SKIP_ROWS);
        glPixelStorei(GL_UNPACK_ROW_LENGTH,0);glPixelStorei(GL_UNPACK_SKIP_PIXELS,0);glPixelStorei(GL_UNPACK_SKIP_ROWS,0);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,iw,ih,0,GL_RGBA,GL_UNSIGNED_BYTE,texels.flip());
        // The driver reads the address, not the object: without this the collector may free the pixels while they are being copied.
        java.lang.ref.Reference.reachabilityFence(texels);
        glPixelStorei(GL_UNPACK_ROW_LENGTH,row);glPixelStorei(GL_UNPACK_SKIP_PIXELS,sp);glPixelStorei(GL_UNPACK_SKIP_ROWS,sr);
        System.out.println("[GENESIS] texture stride "+row+" skip "+sp+","+sr);
        glGenerateMipmap(GL_TEXTURE_2D);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
        fb=glGenFramebuffers();output=glGenFramebuffers();
        ms=glGenFramebuffers();msColor=glGenRenderbuffers();msDepth=glGenRenderbuffers();
        smooth=smooth && glGetInteger(GL_MAX_SAMPLES)>=4;
        zeroToOne=GL.getCapabilities().GL_ARB_clip_control && glGetInteger(0x935D)==0x935F;
        warmPipelines();
        System.out.println("[GENESIS] "+glGetString(GL_RENDERER)+" mesh="+vertices.limit()/120+" tris z01="+zeroToOne);
    }
    /** Force lazy driver compilation with the actual MSAA and post-process
     * layouts, before the first cast. The tiny render targets are private:
     * the game screen and its depth are never used as scratch textures. */
    private static void warmPipelines(){
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fb);
        target(16,16);
        glViewport(0,0,16,16);
        bind(0,ink);bind(1,ink);bind(2,ink);bind(3,ink);
        glBindVertexArray(vao);
        if(smooth){
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,ms);
            glEnable(GL_MULTISAMPLE);
        }else attach(GL_DEPTH_ATTACHMENT,depthTex);
        glEnable(GL_DEPTH_TEST);glDepthFunc(GL_ALWAYS);glDepthMask(true);
        var identity=new Matrix4f();
        use(sky,.4f);i("depthMap",1);mat("inverseClip",identity);f("limit",200);
        glDrawArrays(GL_TRIANGLES,0,3);
        glDepthFunc(GL_GEQUAL);
        use(mesh,5.4f);i("kind",4);mat("clip",identity);mat("model",identity);f("reveal",1);
        glDrawArrays(GL_TRIANGLES,0,3);
        glDisable(GL_DEPTH_TEST);glDepthMask(false);glDisable(GL_MULTISAMPLE);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,output);
        attach(GL_COLOR_ATTACHMENT0,warp);
        use(hole,7);mat("clip",identity);mat("inverseClip",identity);i("depthMap",1);f("solar",1);
        glDrawArrays(GL_TRIANGLES,0,3);
        glBindVertexArray(Fracture.glassArray);
        use(Fracture.mirror,9.33f);i("field",3);f("pixel",.0625f);f("aspect",1);i("ground",1);
        glDrawArrays(GL_TRIANGLES,0,3);
        glBindVertexArray(vao);
        use(lens,.5f);mat("inverseClip",identity);f("aspect",1);i("field",3);
        glDrawArrays(GL_TRIANGLES,0,3);
        attach(GL_COLOR_ATTACHMENT0,0);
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
        // Complete from the start: whoever joins, or resizes the window, while the hole is up reads it before it was ever reduced.
        glGenerateMipmap(GL_TEXTURE_2D);
        return id;
    }
    static void target(int width,int height){
        if(w==width&&h==height)return;
        w=width;h=height;
        if(hdr!=0){glDeleteTextures(hdr);glDeleteTextures(warp);glDeleteTextures(depthTex);Fracture.release();}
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
        if(width>16)System.out.println("[GENESIS] MSAA4 "+smooth);
    }
    static class State implements AutoCloseable {
        final int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
        final int array=glGetInteger(GL_VERTEX_ARRAY_BINDING),buffer=glGetInteger(GL_ARRAY_BUFFER_BINDING),draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        final int prog=glGetInteger(GL_CURRENT_PROGRAM),activeSlot=glGetInteger(GL_ACTIVE_TEXTURE),dep=glGetInteger(GL_DEPTH_FUNC);
        final boolean write=glGetBoolean(GL_DEPTH_WRITEMASK);
        final int[] switches={GL_BLEND,GL_DEPTH_TEST,GL_SCISSOR_TEST,GL_CULL_FACE,GL_FRAMEBUFFER_SRGB,GL_MULTISAMPLE};
        final ByteBuffer colors=BufferUtils.createByteBuffer(4);
        final int[] tex=new int[4],samp=new int[4], viewport=new int[4];
        final boolean[] enabled=new boolean[switches.length];
        State(){
            glGetIntegerv(GL_VIEWPORT,viewport);
            glGetBooleanv(GL_COLOR_WRITEMASK,colors);
            glColorMask(true,true,true,true);
            for(int j=0;j<switches.length;j++){enabled[j]=glIsEnabled(switches[j]);glDisable(switches[j]);}
            for(int j=0;j<4;j++){
                glActiveTexture(GL_TEXTURE0+j);tex[j]=glGetInteger(GL_TEXTURE_BINDING_2D);
                samp[j]=glGetInteger(GL_SAMPLER_BINDING);glBindSampler(j,0);
            }
        }
        public void close(){
            for(int j=0;j<switches.length;j++)if(enabled[j])glEnable(switches[j]);else glDisable(switches[j]);
            for(int j=0;j<4;j++){bind(j,tex[j]);glBindSampler(j,samp[j]);}
            glActiveTexture(activeSlot);glBindVertexArray(array);glBindBuffer(GL_ARRAY_BUFFER,buffer);
            glUseProgram(prog);glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
            glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
            glColorMask(colors.get(0)!=0,colors.get(1)!=0,colors.get(2)!=0,colors.get(3)!=0);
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
        if(u.w<=.001f)return new Vector3f(.5f,.5f,-1);
        return new Vector3f(u.x/u.w*.5f+.5f,u.y/u.w*.5f+.5f,radius/u.w);
    }
    static float surge(Cast c){return c.radius*(float)pow(clamp((c.time-BANG)/1.75f,0,1),.78);}
    /** The raised hand of the caster. All of it goes in there, and comes out of there. */
    static final Vector3f CENTER=new Vector3f(-.35f,-1.46f,4.69f);
    /** 0 while the world stands, 1 when all of it lies in the point, back to 0 as it is thrown out again. */
    static float swallowed(float t){
        return t<POINT?Vow.smooth(t,Vow.FALL):t<BANG?1:1-ease(BANG+.1,BANG+1.15,t);
    }
    /** The hole where it hangs, and where it is seen: hole, rings and being shrink into the hand as one picture. */
    static Vector3f well(float t){return Vow.point(t,Vow.PIT,new Vector3f());}
    static Vector3f sun(float t){return well(t).lerp(CENTER,swallowed(t));}
    static float solar(float t){return t<POINT?Vow.smooth(t,Vow.PIT+3)*(1-swallowed(t)):0;}
    /** Is the eye behind the gate in view, or is a hand or the torn edge in front of it? */
    static float glimpse(float t,Vector3f eye){
        if(eye.y>=36||aperture.y<=36)return 1;
        float k=(36-eye.y)/(aperture.y-eye.y),x=eye.x+(aperture.x-eye.x)*k,z=eye.z+(aperture.z-eye.z)*k;
        return ease(11,17,abs(z-Vow.sample(t,Vow.PIN+1)))*ease(11,17,abs(z-Vow.sample(t,Vow.PIN+2)))*(1-ease(.45,.8,abs(x)/Vow.sample(t,Vow.PIN)));
    }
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
            } else {
                // Never use Minecraft's live depth texture as an attachment. The sky pass copies
                // valid scene depth into this private buffer, then the mesh writes only here.
                attach(GL_DEPTH_ATTACHMENT,depthTex);
            }
            glEnable(GL_DEPTH_TEST);glDepthMask(true);glDepthFunc(GL_ALWAYS);
            use(sky,t);
            // Only the unattenuated caster sees the blackout. Keep the point on
            // the raised hand and preserve navigation cues for everyone else.
            int witness=c.mine()&&!soft?0:1;
            i("witness",witness);
            i("heroLayer",c.mine() && (isolated || maskRain()) ? 1 : 0);Vow.gate(t);
            vec("eye",eye);mat("inverseClip",new Matrix4f(clip).invert());
            f("limit",c.radius);i("original",0);i("depthMap",1);
            ground(c);f("pixel",2/(cam.projectionMatrix.m11()*h));vec("core",CENTER);vec("crownAt",BREAST);
            f("heaven",heaven(c));f("wide",wound(t));
            glDrawArrays(GL_TRIANGLES,0,3);
            bind(1,0);
            glEnable(GL_DEPTH_TEST);glDepthFunc(GL_GEQUAL);glDepthMask(true);
            Studio.probe("sky");
            use(mesh,t);i("remap",zeroToOne?0:1);
            modelLoc=loc("model");gainLoc=loc("gain");kindLoc=loc("kind");
            for(var cast:all){
                Matrix4f space=local(cam,cast);
                mat("clip",new Matrix4f(vp).mul(space));
                Vector3f pos=space.invert().getTranslation(new Vector3f());
                vec("eye",pos);f("t",cast.time);
                stage(cast,pos,cast==c);
            }
            glDisable(GL_DEPTH_TEST);
            if(smooth){
                glBindFramebuffer(GL_READ_FRAMEBUFFER,ms);
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fb);
                boolean near=solar(t)>.3f;
                if(near)attach(GL_DEPTH_ATTACHMENT,depthTex);
                glBlitFramebuffer(0,0,w,h,0,0,w,h,GL_COLOR_BUFFER_BIT|(near?GL_DEPTH_BUFFER_BIT:0),GL_NEAREST);
            }
            Studio.probe("scene");
            attach(GL_DEPTH_ATTACHMENT,0);
            glDepthMask(false);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,output);
            int image=hdr;
            if(solar(t)>.3f){
                attach(GL_COLOR_ATTACHMENT0,warp);
                bind(0,hdr);bind(1,depthTex);
                use(hole,t);i("hdr",0);i("depthMap",1);
                mat("clip",clip);mat("inverseClip",new Matrix4f(clip).invert());
                vec("eye",eye);vec("hole",sun(t));vec("axis",Vow.point(t,Vow.AXIS,new Vector3f()).normalize());
                f("solar",solar(t));f("spread",ease(IGNITE+.25,IGNITE+2.1,t));f("pixel",2/(cam.projectionMatrix.m11()*h));
                // Turns of the inner edge, and how fast it runs now: what is too fast for the eye is drawn as a streak.
                f("turn",Vow.smooth(t,Vow.SPIN)*SPEED);f("haste",(Vow.smooth(t+.02f,Vow.SPIN)-Vow.smooth(t-.02f,Vow.SPIN))*25*SPEED);
                glDrawArrays(GL_TRIANGLES,0,3);
                bind(1,0);image=warp;
            }
            float px=.5f*cam.projectionMatrix.m11();
            var pit=project(clip,sun(t),solar(t)*px);
            boolean torn=Fracture.draw(c,pit);
            int intact=image;
            image=Fracture.refract(c,pit,image,torn);
            Studio.probe("crack");
            attach(GL_COLOR_ATTACHMENT0,color.glId());
            bind(0,image);glGenerateMipmap(GL_TEXTURE_2D);
            use(lens,t);i("hdr",0);f("aspect",(float)w/h);
            i("witness",witness);
            i("split",image!=intact?1:0);
            i("field",3);i("torn",torn?1:0);if(torn)glUniform2f(loc("origin"),Fracture.origin.x,Fracture.origin.y);
            vec("focus",project(clip,t<POINT?sun(t):CENTER,px));
            vec("visor",project(clip,aperture,px));
            vec("eclipse",pit);
            f("seen",glimpse(t,eye));
            mat("inverseClip",new Matrix4f(clip).invert());
            vec("eye",eye);vec("core",CENTER);f("shell",surge(c));
            glDrawArrays(GL_TRIANGLES,0,3);
            Studio.probe("lens");
            attach(GL_COLOR_ATTACHMENT0,0);
            if(!logged){
                System.out.printf("[GENESIS] target %dx%d GL status=%x%n",w,h,glGetError());logged=true;
            }
        }
    }
    /** The breast of the being: the light of the sky gathers behind it. */
    static final Vector3f BREAST=new Vector3f(0,58,136);
    private static final float[] nine=new float[9];
    /** How the stage lies on the grid of the world, so that the land can be drawn again along the edges of its blocks. */
    private static void ground(Cast c){
        var o=c.origin;
        glUniformMatrix3fv(loc("axes"),false,new org.joml.Matrix3f().rotationY((float)-toRadians(c.yaw)).rotateX((float)(-PI*.5)).get(nine));
        glUniform3f(loc("corner"),(float)(o.x-floor(o.x/64)*64),(float)(o.y-floor(o.y/64)*64),(float)(o.z-floor(o.z/64)*64));
    }
    /** Height of the hole over the caster: at the level of the clouds, but never close above the head. */
    static float heaven(Cast c){return (float)clamp(188-c.origin.y,104,150);}
    /** Its radius. It is as wide as it gets when the sky has closed around it, and shrinks as the overload runs out. */
    static float wound(float t){
        float left=clamp((CLOSED-t)/(CLOSED-14.3f),0,1);
        return 118*(.14f+.86f*left)*ease(0,.05,left);
    }
    /** After the ceremony: only the hole, laid over the finished picture. */
    static void linger(GameRenderer r,Cast c,Matrix4f projection)throws IOException{
        var main=r.mainRenderTarget();
        if(!(main.getColorTexture() instanceof GlTexture color)||!(main.getDepthTexture() instanceof GlTexture depth))return;
        float t=c.time,wide=wound(t);
        if(wide<.5f)return;
        try(State ignored=new State()){
            if(vao==0)initialize();
            int src=glGetInteger(GL_BLEND_SRC_RGB),dst=glGetInteger(GL_BLEND_DST_RGB),sa=glGetInteger(GL_BLEND_SRC_ALPHA),da=glGetInteger(GL_BLEND_DST_ALPHA);
            glBindVertexArray(vao);glViewport(0,0,main.width,main.height);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,output);attach(GL_COLOR_ATTACHMENT0,color.glId());
            bind(1,depth.glId());bind(2,ink);
            var cam=r.gameRenderState().levelRenderState.cameraRenderState;
            var frame=local(cam,c);
            use(echo,t);i("depthMap",1);
            mat("inverseClip",new Matrix4f(projection).mul(cam.viewRotationMatrix).mul(frame).invert());
            vec("eye",new Matrix4f(frame).invert().getTranslation(new Vector3f()));
            f("heaven",heaven(c));f("wide",wide);f("dim",soft?.8f:1);
            glDisable(GL_DEPTH_TEST);glDepthMask(false);
            glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
            glDrawArrays(GL_TRIANGLES,0,3);
            Studio.probe("echo");
            glDisable(GL_BLEND);glBlendFuncSeparate(src,dst,sa,da);
            attach(GL_COLOR_ATTACHMENT0,0);
        }
    }
    static void draw(String name,Matrix4f m,float strength,int kind){
        if(strength<.002f)return;
        Part p=byName.get(name);
        if(kind==0 && name.equals("rock"))kind=11;
        glUniformMatrix4fv(modelLoc,false,m.get(flo));glUniform1f(gainLoc,strength);glUniform1i(kindLoc,kind);
        glDrawArrays(GL_TRIANGLES,p.first,p.count);
    }
    static float sn(double x){return (float)sin(x);}
    static float cs(double x){return (float)cos(x);}
    static Matrix4f at(float x,float y,float z){return new Matrix4f().translation(x,y,z);}
        // A palm-sized orrery sits in the world. It casts the last modelled shadow on the way in.
    static void hand(Cast c,float dist){
        float t=c.time;
        float show=ease(1.56,2.64,t)-ease(9.45,10.1,t);
        float pulse=ease(BANG+.01,BANG+.22,t)-ease(BANG+.25,BANG+1.37,t);
        if((show+pulse)<.002f||dist>58)return;
        float lock=ease(IGNITE,7.6,t)-ease(9.35,10.,t);
        float tiny=.375f*show+.57f*pulse;
        float recoil=ease(CRACK,CRACK+.3,t)-ease(CRACK+.35,10.,t);
        var palm=at(-.35f,-1.46f,4.69f-.5f*(1-ease(1.5,3.3,t)));
        var armature=new Matrix4f(palm).rotateY(.18f*t+.75f*swallowed(t));
        draw("cipher",new Matrix4f(armature).scale(tiny),.69f*show+.38f*pulse,0);
        if(lock>.001f){
            draw("sun",new Matrix4f(palm).scale(.095f*lock),.96f,1);
            draw("disk",new Matrix4f(palm).rotateY(-.27f).rotateX(.29f).rotateZ(t*1.8f).scale(.113f*lock),.54f*lock,0);
            for(int j=0;j<3;j++){
                float phase=j*1.047198f;
                draw("orbit",new Matrix4f(palm).rotateY(.12f*t+.62f*cs(phase)*lock)
                   .rotateX((.48f+phase)*lock).rotateZ(t*.32f+j).scale((.272f+.05f*j)*lock),lock*.53f,0);
            }
        }
        if(dist<16 && show>.01f){
            for(int side:new int[]{-1,1}){
                var s=new Matrix4f(palm).translate(.76f*side*show,-.13f,-.145f+.09f*recoil).rotateZ(-side*.38f);
                draw("cipher",s.rotateY(-.35f*t*side).scale(.17f*show),.46f*show,0);
                for(int k=0;k<4;k++){
                    float u=(k+.45f)*.25f;
                    draw("relic",new Matrix4f(palm).translate((.42f+.146f*u)*side*show,-.11f*u,-.145f*u)
                        .rotateY(side*1.24f).rotateZ(t).scale(.018f*show),.62f*show,0);
                }
            }
        }
    }
    // Sample a stable point on each plate in bind space. The ember separates from that
    // plate's animated transform at the exact height where the material burns away.
    static final Map<String,Vector3f[]> seeds=new HashMap<>();
    static void shed(Part p, Matrix4f m,float gone,int lod){
        var grains=seeds.get(p.name);
        if(grains==null||gone<=0)return;
        f("dissolve",0);f("reveal",1);
        for(int j=0;j<grains.length;j+=lod==2?3:1){
            Vector3f s=grains[j];
            float phase=.11f+.59f*s.z/197f+.09f*sn(s.x*.12f)+.052f*cs(j*17.1);
            float a=(gone-phase)/.315f;
            if(a<=0||a>=1)continue;
            float size=(.67f+.53f*cs(j*4.21))*sn(PI*a);
            var q=new Matrix4f(m).translate(s).translate(a*(.13f*s.x+6*sn(j*4)),a*16*cs(j),a*(28+13*cs(j*3.4)))
                .rotateY(j*.841f+a*3).rotateZ(j*2.67f+a).scale(size,size,1.83f*size);
            draw("relic",q,1.4f*(1-a),0);
        }
        f("dissolve",gone);
    }
    /** Splinters of the edge, broken off where the fingers close and at every pull. */
    private static final float[] BITE={3.2f,3.48f,3.66f,4.02f,4.36f,4.68f,4.97f,5.2f};
    static void chips(float t){
        float gap=Vow.sample(t,Vow.PIN);
        for(int k=0;k<BITE.length;k++){
            float s=t-BITE[k];
            if(s<=0||s>1.15f)continue;
            for(int j=0;j<15;j++){
                int side=k==0?1:k==1||k==2?-1:(j&1)*2-1;
                float a=sn(j*12.9898+k*78.23),b=sn(j*39.35+k*11.7),d=sn(j*7.13+k*3.3);
                float edge=Vow.sample(BITE[k],Vow.PIN)+(gap-Vow.sample(BITE[k],Vow.PIN))*.3f;
                float x=side*(edge+5+5*a+s*(14+16*abs(b))),y=33-s*(16+15*abs(a)),z=Vow.sample(BITE[k],Vow.PIN+(side<0?1:2))+13*d+s*(9+13*b)-24*s*s;
                float size=(.35f+.85f*abs(a*d))*(1-ease(.55,1.15,s))*ease(0,.05,s);
                if(size>.02f)draw("rock",at(x,y,z).rotateX(j+7*s*b).rotateY(j*.7f+6*s*a).scale(size,size*.62f,size*1.5f),1.25f,0);
            }
        }
    }
    /** The inner edge of the disc in turns, for every radian the track counts. */
    static final float SPEED=.76f;
    // The stones rise from the moving marks on the outermost circle. On the
    // second pass the broken front carries them out before they fall through it.
    static void stelae(float t,float seal,Vector3f eye){
        if(t<.44f||t>14.44f||t>4.51f&&t<BANG+.29f)return;
        float back=ease(BANG+.29,BANG+1.92,t);
        for(int j=0;j<12;j++){
            float rise=ease(.44+.043*(j%3),1.65+.047*(j%3),t)-ease(2.83+.07*(j%4),4.50,t)
                    +ease(BANG+.29+.04*(j%3),BANG+1.23,t)-ease(BANG+1.45,BANG+2.4,t);   // gone before the sky is back
            if(rise<.002f)continue;
            float a=.52359878f*(j+.5f)+.135f*t;
            float d=18.13f*seal+back*7.0f, z=.36f+rise*(4.7f+.76f*cs(a*3+t)+2.34f*back);
            float sx=d*cs(a),sy=d*sn(a);
            float k=rise*ease(3.1,8.6,eye.distance(sx,sy,z))*(.90f+.26f*(j%2));
            // Leave the line of sight to the caster open.
            float view=max(.001f,(float)Math.hypot(eye.x,eye.y));
            float side=abs((sx*eye.y-sy*eye.x)/view);
            if(view>3.5f){
                if(eye.x*sx+eye.y*sy>0)k*=ease(1.8,5.7,side);
                else k*=.13f+.87f*ease(.64,3.35,side);
            }
            if(k>.012f)draw("stele",at(sx,sy,z).rotateZ(a+1.5707963f)
                .rotateX(-(.14f+.48f*back)*k).scale(k),k*.93f,8);
        }
    }
    // Same hand matrices used for the visible palms, before spatial collapse.
    // One continuous surface for each braid. The end meets the outer accretion
    // flow, so the event horizon remains black even as the hands close.
    static void bridge(float t,Vector3f palm,Vector3f sun,int sign,float amount){
        if(amount<=.003f)return;
        Vector3f direction=new Vector3f(sun).sub(palm);
        float length=direction.length()-1.24f*Vow.smooth(t,Vow.PIT+3);
        if(length<.3f)return;
        float width=min(10,.18f*length)*amount;
        var frame=new Matrix4f().translation(palm).rotate(new org.joml.Quaternionf()
            .rotationTo(0,0,1,direction.x,direction.y,direction.z)).rotateZ(sign*(t-6.19f)*1.12f);
        draw("strand",frame.scale(width,width,length*amount),amount,7);
    }
    static final Vector3f leftPalm=new Vector3f(),rightPalm=new Vector3f();
    static void stage(Cast c,Vector3f eye,boolean primary){
        float dist=eye.length();
        float t=c.time;
        if(t>=POINT&&t<BANG)return; // nothing is left but the point
        float x=t-BANG,late=x/1.28f;
        float fall=swallowed(t);
        float gone=ease(1.35,2.8,late);
        int lod=!primary||dist>184?2:dist>100?1:0;
        f("dissolve",0);f("reveal",1);Vow.gate(t);
        vec("pit",t<BANG?sun(t):CENTER);f("lit",ease(IGNITE,7.4,t)*(1-ease(POINT-.7,POINT-.1,t)));
        vec("well",well(t));vec("core",CENTER);vec("pole",Vow.point(t,Vow.AXIS,new Vector3f()).normalize());f("wind",t<BANG?2.7f*fall*fall:0);
        f("swallow",0);
        float seal=ease(.02,2.47,t)*(1-ease(CRACK+.3,POINT-.4,t))+ease(.05,.45,x)*(1-ease(1.55,2.85,late));
        if(seal>.002){
            stelae(t,seal,eye);
            float wake=ease(.28,1.12,t)-ease(1.68,2.47,t);
            if(wake>0 && dist>2.8f){
                float angle=(float)atan2(eye.x,-eye.y);
                float height=1.31f+3*ease(0,2.,t);
                float edge=ease(2.8,5.,dist);
                var back=at(-.86f*sn(angle),.86f*cs(angle),height).rotateZ(angle).rotateY(-.48f*t);
                draw("cipher",back.scale((.62f+.56f*wake)*wake),edge*wake*.54f,0);
            }
            draw("seal",at(0,0,.13f).rotateZ(.135f*t).scale(seal,seal,1),seal*.99f,5);
            if(lod==0&&t<BANG){
                float reach=ease(.44,2.39,t);
                if(reach>.01f)draw("cipher",at(0,0,.3f+1.58f*reach).rotateX(1.570796f)
                  .rotateY(.24f*t).scale(6.7f*reach),.34f*reach,0);
                draw("seal",at(0,0,.08f+.88f*ease(.5,2,t)).rotateZ(-.21f*t).scale(.149f*seal),.37f*seal,0);
            }
        }
        hand(c,dist);
        // The afterimage of the great iris descends on the caster's overload halo.
        // Its trail is a tapered braid, rooted in the iris instead of the sky.
        if(t>13.f && t<14.91f){
            float sink=1-ease(13.22,14.52,t);
            float last=ease(13.,13.52,t)-ease(14.54,14.91,t);
            float py=.33f+36*sink*sink,pz=2.22f+109*sink;
            float face=(float)atan2(eye.x,py-eye.y);
            float visible=last*ease(.7,4.2,eye.distance(0,py,pz));
            float size=(.59f+9.1f*sink)*visible;
            if(size>.01f){
                draw("vestige",at(0,py,pz).rotateZ(face).rotateX(.20f*sink).rotateY(.29f*sn(t*2.1f)*sink).scale(size),visible,10);
                float life=last*(1-ease(14.2,14.71,t));
                if(life>.01f){
                    float span=(.83f+14.52f*sink)*life;
                    draw("strand",at(0,py,pz).rotateX(-.31f).scale(span,span,(13.6f+55*sink)*life),life,12);
                }
            }
        }
        // The last diadem falls back into the seal. Its gems follow the same arc as the caster.
        if(late>1.4f && late<2.96f){
            float last=ease(1.4,2.05,late)-ease(2.45,2.96,late);
            float rise=1-ease(0,3.12,late);
            float sink=ease(1.42,2.87,late);
            float size=.85f+3.24f*(1-sink);
            var end=at(0,1.2f,1.03f+3*rise+11*(1-sink)).rotateZ((float)atan2(eye.x,1.2f-eye.y)).rotateY(.41f*(15-t));
            draw("cipher",end.scale(size*last),last*.47f*(1-ease(13.77,14.4,t)),0);
            for(int j=0;j<26;j++){
                float a=j*2.39996f+.29f*t;
                float b=ease(1.36+.030*(j%13),2.45+.04*(j%12),late);
                float d=(1-b)*(4+j%11*1.73f)+.93f;
                float z=(1-b)*(13+j%7*4)+.29f;
                float bright=sn(PI*b);
                draw("relic",at(d*cs(a),d*sn(a),z).rotateY(.42f*sn(a)).rotateZ(j+t)
                    .scale(.24f*bright,.24f*bright,(.62f+j%5*.28f)*bright),last*bright,0);
            }
        }
        if(t>1.54 && gone<1 && fall<1){
            f("dissolve",gone);f("swallow",fall);
            for(int j=0;j<Vow.count;j++){
                Part p=parts.get(j);
                Matrix4f m=Vow.pose(t,j);
                if(primary&&p.name.equals("visor"))m.transformPosition(aperture.set(0,35.81f,134));
                String name=p.name;
                if(name.equals("handL"))m.transformPosition(leftPalm.set(-26.4f,57.95f,10.2f));
                if(name.equals("handR"))m.transformPosition(rightPalm.set(26.4f,57.95f,10.2f));
                boolean grasp=name.startsWith("digit")||name.startsWith("hand")||name.startsWith("fore")||name.startsWith("arm");
                int tier=grasp?1:name.equals("head")||name.equals("visor")||name.startsWith("lancet")?2:name.startsWith("wing")||name.startsWith("crest")||name.startsWith("train")?3:0;
                i("tier",tier);
                draw(name,m,1,4);
                if(gone>0)shed(p,m,gone,lod);
            }
        }
        f("dissolve",0);f("swallow",0);
        if(t>3&&t<6.4f&&lod<2)chips(t);
        if(t>IGNITE&&t<POINT){
            Vector3f sun=well(t),pole=Vow.point(t,Vow.AXIS,new Vector3f()).normalize();
            float size=solar(t);
            // Four rings leave the hole crosswise and swing into the plane of the disc. What runs on them drags its light behind.
            f("swallow",fall);
            float clear=dist<24?52:0;f("clear",clear);
            float braid=ease(6.04,6.94,t)-ease(8.94,9.58,t);
            bridge(t,leftPalm,sun,-1,braid);
            bridge(t,rightPalm,sun,1,braid);
            for(int ring=0;ring<4;ring++){
                int k=Vow.RINGS+4*ring;
                float radius=Vow.smooth(t,k),amount=radius/(40+15*ring);
                if(amount<.002f)continue;
                float phase=Vow.smooth(t,k+3);
                var basis=new Matrix4f().translation(sun).rotateY(Vow.smooth(t,k+1)).rotateX(Vow.smooth(t,k+2)).rotateZ(.35f*phase);
                f("runner",.65f*phase);
                draw("orbit",new Matrix4f(basis).scale(radius),.61f,6);
                for(int j=0;j<10;j++){
                    float u=j*.628319f+.65f*phase;
                    var moon=new Matrix4f(basis).translate(radius*cs(u),radius*sn(u),0);
                    float near=clear>0?ease(5,clear,eye.distance(moon.m30(),moon.m31(),moon.m32())):1;
                    boolean big=j%3==0;
                    draw(big?"astrolabe":"moon",moon.rotateX(phase*.9f+j).scale((big?2.04f:.90f)*amount*near),near>.02f?(big?1.23f:.95f):0,0);
                }
            }
            f("swallow",0);
            if(!primary&&size>.02f){ // The nearest cast owns the ray-bent sun. Others use the modelled one.
                var center=new Matrix4f().translation(sun(t));
                draw("sun",new Matrix4f(center).scale(size),1,1);
                draw("disk",center.rotate(new org.joml.Quaternionf().rotationTo(new Vector3f(0,0,1),pole)).rotateZ(Vow.smooth(t,Vow.SPIN)*1.5f).scale(size),.87f,0);
            }
        }
        if(t<POINT){
            int count=lod==0?84:lod==1?56:34;
            for(int j=0;j<count;j++){
                float a=j*2.399964f+.027f*t;
                float up=ease(.05+(j%11)*.087,2.8+(j%5)*.41,t);
                float pull=ease(8.3+(j%9)*.11,9.75+.035*(j%12),t);
                Vector3f sun=sun(t);
                float d=(8+j%13*2.6f)*(1-pull);
                a+=2.5f*pull;
                if(sn(a)<-.62f && d>6 && t<3.5f)up*=ease(1.7,3.5,t);
                float grain=up*(.21f+(.5f+.5f*sn(j*11.37))*.82f);
                float z=-1.5f+up*(4+j%19*1.07f+sn(j+t));
                float rx=d*cs(a)+sun.x*pull,ry=d*sn(a)+sun.y*pull,rz=z*(1-pull)+sun.z*pull;
                // Eaten at the edge of the shadow: nothing is seen inside it.
                grain*=ease(5,22,eye.distance(rx,ry,rz))*(1-ease(.93,1,pull))*ease(1.05*solar(t),1.05*solar(t)+9,sun.distance(rx,ry,rz));
                if(grain<.01f)continue;
                draw("rock",at(rx,ry,rz)
                        .rotateY(j+.38f*t).rotateX(j*.14f+.2f*t).scale(grain),up,0);
            }
        }
        f("swallow",0);
        if(x>.045f&&x<.30f)draw("point",new Matrix4f().translation(CENTER).scale(.035f+ease(0,.3,x)*(soft?.22f:2)),1,3); // with fewer flashes it stays a star and never fills the picture
        if(x>0 && x<2.05f){
            float rad=surge(c), g=1-ease(1.05,2.,x);
            int src=glGetInteger(GL_BLEND_SRC_RGB),dst=glGetInteger(GL_BLEND_DST_RGB),sa=glGetInteger(GL_BLEND_SRC_ALPHA),da=glGetInteger(GL_BLEND_DST_ALPHA);
            glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE);glDepthMask(false);
            vec("core",CENTER);f("shell",rad);
            draw("sun",new Matrix4f().translation(CENTER).scale(rad*1.004f),g,2);
            glDepthMask(true);glDisable(GL_BLEND);glBlendFuncSeparate(src,dst,sa,da);
        }
        if(x>.03 && x<2.7f){
            float wave=surge(c);
            float present=ease(.03,.24,x)-ease(1.15,2.,x);
            draw("shock",at(0,0,.41f).scale(wave*.944f),.62f*present,0);
            if(present>.018f)draw("mandorla",at(0,0,1.0f).rotateZ(-.08f*t)
                .scale(wave,wave,wave*present),.53f*present,9);
            for(int j=0;j<(lod==2?42:102);j++){
                float a=j*2.399964f-.05f*t;
                float u=ease(.02+(j%17)*.023,1.6+(j%11)*.092,x);
                if(u<=0||u>=1)continue;
                float d=16+u*(50+7*(j%17));
                float s=.19f+.61f*sn(j*9.86)*sn(j*9.86);
                float z=sn(u*PI)*(5+2*(j%12));
                draw("rock",at(d*cs(a),d*sn(a),z-1).rotateZ(j+3*u).rotateX(j+6*u).scale(s*sn(u*PI)),present,0);
            }
        }
    }
}
