package yj.aetherfall;

import java.nio.file.*;
import java.util.*;

/** Every chant once in every scene, written to a file: code, mana, then damage, seconds of safety, seconds of hold, ticks and points for each scene. */
final class Worth {
  public static void main(String[] args) throws Exception {
    Locale.setDefault(Locale.ROOT);
    Route.table();
    Route.write(Path.of(args[0]));
  }
}
