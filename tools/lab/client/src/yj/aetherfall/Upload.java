package yj.aetherfall;

import static org.lwjgl.opengl.GL33C.*;

import java.nio.ByteBuffer;
import org.lwjgl.BufferUtils;

/** Hands a picture to the driver again and again while the collector is busy, as when a world loads. */
final class Upload {
  static volatile Object waste;
  static int freed;

  static void run(boolean fenced, int times) {
    Thread rubbish = new Thread(() -> {
      while (!Thread.interrupted()) waste = new byte[1 << 16];
    });
    rubbish.setDaemon(true);
    rubbish.start();
    int old = glGetInteger(GL_TEXTURE_BINDING_2D), id = glGenTextures();
    glBindTexture(GL_TEXTURE_2D, id);
    int row = glGetInteger(GL_UNPACK_ROW_LENGTH), sp = glGetInteger(GL_UNPACK_SKIP_PIXELS), sr = glGetInteger(GL_UNPACK_SKIP_ROWS);
    glPixelStorei(GL_UNPACK_ROW_LENGTH, 0);
    glPixelStorei(GL_UNPACK_SKIP_PIXELS, 0);
    glPixelStorei(GL_UNPACK_SKIP_ROWS, 0);
    long began = System.nanoTime();
    Probe.log("upload " + (fenced ? "new" : "old") + " way begins");
    for (int j = 1; j <= times; j++) {
      if (fenced) kept();
      else loose();
      if (j % 1000 == 0) Probe.log("upload " + j + " survived");
    }
    rubbish.interrupt();
    glPixelStorei(GL_UNPACK_ROW_LENGTH, row);
    glPixelStorei(GL_UNPACK_SKIP_PIXELS, sp);
    glPixelStorei(GL_UNPACK_SKIP_ROWS, sr);
    glDeleteTextures(id);
    glBindTexture(GL_TEXTURE_2D, old);
    long runs = java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(b -> b.getCollectionCount()).sum();
    Probe.log("upload done " + times + " in " + (System.nanoTime() - began) / 1_000_000L + " ms, collections so far " + runs);
  }

  static void loose() {
    ByteBuffer texels = BufferUtils.createByteBuffer(4 << 20);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 1024, 1024, 0, GL_RGBA, GL_UNSIGNED_BYTE, texels);
  }

  static void kept() {
    ByteBuffer texels = BufferUtils.createByteBuffer(4 << 20);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 1024, 1024, 0, GL_RGBA, GL_UNSIGNED_BYTE, texels);
    java.lang.ref.Reference.reachabilityFence(texels);
  }
}
