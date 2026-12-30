package yj.aetherfall;

import static org.lwjgl.opengl.GL33C.*;
import com.mojang.blaze3d.opengl.GlTexture;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.concurrent.LinkedBlockingQueue;
import net.minecraft.client.renderer.GameRenderer;
import org.lwjgl.BufferUtils;

/** Optional lab-only frame recorder. Four rotating pixel buffers let Minecraft render while the
 * previous images are copied. One raw RGBA frame per read, one monotonic nanosecond time per line.
 * Undo the bottom-left origin with vflip. Repeated frames are only generated in post. */
final class Negative extends Thread {
  record Image(ByteBuffer data, long time) {}
  private final LinkedBlockingQueue<Image> queue = new LinkedBlockingQueue<>();
  private final LinkedBlockingQueue<ByteBuffer> free = new LinkedBlockingQueue<>();
  private final int[] pbo = new int[4];
  private final long[] stamps = new long[4];
  private final int bytes, width, height, rate, fb;
  private final Path dir;
  private final String name;
  private final boolean direct;
  private int head, count, deepest, skipped;
  private long previous=-1, origin;
  private volatile Exception failure;

  Negative(String name,int rate,int w,int h) throws Exception {
    super("genesis-negative");
    this.name=name;
    direct=!name.startsWith("pbo");
    this.rate=rate;
    this.width=w;
    this.height=h;
    this.bytes=w*h*4;
    dir=Files.createDirectories(Path.of("takes"));
    int old=glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING);
    fb=glGenFramebuffers();
    for(int i=0;!direct && i<pbo.length;i++){
      pbo[i]=glGenBuffers();
      glBindBuffer(GL_PIXEL_PACK_BUFFER,pbo[i]);
      glBufferData(GL_PIXEL_PACK_BUFFER,bytes,GL_STREAM_READ);
    }
    glBindBuffer(GL_PIXEL_PACK_BUFFER,old);
    // A long take can outlast the SSD write cache. Keep the buffers bounded
    // and reuse them, with an opt-in larger pool on the capture machine.
    int seconds=Math.clamp(Integer.getInteger("mage.buffer.seconds",2),1,6);
    int reserve=Math.max(6,Math.min(seconds*rate+6,1536*1024*1024/bytes));
    for(int i=0;i<reserve;i++) free.add(BufferUtils.createByteBuffer(bytes));
    start();
    origin=System.nanoTime();
  }

  @Override public void run(){
    try(var out=FileChannel.open(dir.resolve(name+".raw"),StandardOpenOption.CREATE,StandardOpenOption.WRITE,StandardOpenOption.TRUNCATE_EXISTING);
        var text=Files.newBufferedWriter(dir.resolve(name+".csv"))){
      text.write(width+","+height+","+rate+"\n");
      for(Image image;(image=queue.take()).data()!=null;){
        var buf=image.data();
        while(buf.hasRemaining()) out.write(buf);
        text.write(image.time()+"\n");
        free.add(buf);
      }
    }catch(Exception e){ failure=e; Probe.log("raw readback failed "+e); }
  }

  private void drain(){
    ByteBuffer b=free.poll();
    if(b==null){++skipped;return;}
    glBindBuffer(GL_PIXEL_PACK_BUFFER,pbo[head]);
    glGetBufferSubData(GL_PIXEL_PACK_BUFFER,0L,b.clear());
    queue.add(new Image(b,stamps[head]));
    deepest=Math.max(deepest,queue.size());
  }

  void read(GameRenderer r,long now){
    long stamp=now-origin, sample=stamp*rate/1_000_000_000L;
    if(sample==previous || failure!=null)return;
    var target=r.mainRenderTarget();
    if(target.width!=width || target.height!=height)return;
    previous=sample;
    if(direct){
      ByteBuffer dest=free.poll();
      if(dest==null){++skipped;return;}
      Live.read(r,dest);
      queue.add(new Image(dest,stamp));
      ++count;
      deepest=Math.max(deepest,queue.size());
      return;
    }
    int old=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),pack=glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING);
    if(count>=pbo.length) drain();
    glBindFramebuffer(GL_READ_FRAMEBUFFER,fb);
    glFramebufferTexture2D(GL_READ_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,((GlTexture)target.getColorTexture()).glId(),0);
    glBindBuffer(GL_PIXEL_PACK_BUFFER,pbo[head]);
    glReadPixels(0,0,width,height,GL_RGBA,GL_UNSIGNED_BYTE,0L);
    glBindBuffer(GL_PIXEL_PACK_BUFFER,pack);
    glBindFramebuffer(GL_READ_FRAMEBUFFER,old);
    stamps[head]=stamp;
    head=(head+1)%pbo.length;
    ++count;
  }

  void finish() throws Exception {
    int pack=glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING);
    if(count<pbo.length)head=0;
    for(int i=0;!direct && i<Math.min(count,pbo.length);i++){
      drain();
      head=(head+1)%pbo.length;
    }
    glBindBuffer(GL_PIXEL_PACK_BUFFER,pack);
    glDeleteFramebuffers(fb);
    for(int id:pbo)glDeleteBuffers(id);
    queue.add(new Image(null,0));
    join();
    if(failure!=null)throw failure;
    Probe.log("negative "+name+" "+width+"x"+height+" frames="+count+" missed="+skipped+" deepest queue="+deepest);
  }
}

