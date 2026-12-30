package yj.aetherfall;

import static yj.aetherfall.MageNet.*;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class Spells {
  static final KeyMapping[] binding = new KeyMapping[16];
  static final Set<InputConstants.Key> held = new HashSet<>();
  static final Path prefs =
      net.fabricmc.loader.api.FabricLoader.getInstance()
          .getConfigDir()
          .resolve("mage-client.properties");
  static final Properties settings = new Properties();
  static boolean installed, mode, composing, toggle, tips, ignore, soft;
  static int charge, prompt, feedback, retryUntil, clock, next, surge;
  static double mana, capacity = 100, regen;
  static int[] cd = new int[8], total = new int[8];
  static String buffer = "", retry = "", message = "", suggest = "";
  /** The step of the combo that is shown, when it can be cast, and the ones behind it. */
  static int step = -1;
  static double due;
  static String behind = "";
  /** Chants that were sent and have not scored yet, and when. */
  static final Map<Integer, Integer> sent = new HashMap<>();
  /** The one that was sent last, and when it had been sent before that. Refusing it does not take back the first time. */
  private static int last;
  private static Integer had;
  /** Which combo is shown, and for how many ticks the list of all of them stays open. */
  static int way, choosing;
  /** The entry of a round that comes first now, which one it was before the last chant, and when something was cast. */
  private static int from, before, busy = -1000;
  /** Whether the server still has to answer the last chant. Its cooldowns are not known until then. */
  private static boolean asked;
  /** The chant that moved the round on. */
  private static String turned = "";
  private static Grimoire.Plan[] path;
  /** The chant of several steps that was sent last, the one before it, and when. A pause follows each of them. */
  private static Grimoire.Plan spoken, earlier;
  private static int spokenAt, earlierAt;
  private static Grimoire planned;
  /** Whether the path is the one for a grown mage. */
  private static boolean wide;
  static BitSet used = new BitSet();
  static Grimoire rules = new Grimoire(Grimoire.DEFAULT);
  static final int[] played = new int[30];
  static Object lastLevel;

  static void install() {
    var category = KeyMapping.Category.register(Aetherfall.at("mage"));
    String[] names = {
      "mode",
      "spell1",
      "spell2",
      "spell3",
      "spell4",
      "spell5",
      "spell6",
      "spell7",
      "hold",
      "alternate",
      "tips",
      "toggle",
      "ignore",
      "soft",
      "cancel",
      "ranks"
    };
    int[] defaults = {86, 49, 50, 51, 52, 53, 54, 55, 3, -1, 75, -1, -1, -1, 1, 74};
    for (int k = 0; k < names.length; k++) {
      var type = k == 8 || k == 14 ? InputConstants.Type.MOUSE : InputConstants.Type.KEYSYM;
      binding[k] =
          KeyMappingHelper.registerKeyMapping(
              new KeyMapping("key.aetherfall." + names[k], type, defaults[k], category));
    }
    if (Files.isRegularFile(prefs))
      try (var in = Files.newInputStream(prefs)) {
        settings.load(in);
      } catch (IOException e) {
        System.err.println(e);
      }
    tips = Boolean.parseBoolean(settings.getProperty("recommend", "false"));
    way = settings.getProperty("combo", "1").matches("[1-9]|1[01]") ? Integer.parseInt(settings.getProperty("combo", "1")) - 1 : 0;
    toggle = Boolean.parseBoolean(settings.getProperty("toggle", "false"));
    soft = Boolean.parseBoolean(settings.getProperty("soft", "false"));
    ClientPlayNetworking.registerGlobalReceiver(Ranks.TYPE, (m,c) -> StatBook.receive(m));
    ClientPlayNetworking.registerGlobalReceiver(Status.TYPE, (m, c) -> receive(m));
    ClientPlayNetworking.registerGlobalReceiver(Frame.TYPE, (m, c) -> frame(m));
    ClientTickEvents.END_CLIENT_TICK.register(Spells::tick);
    HudElementRegistry.attachElementBefore(
        VanillaHudElements.CHAT, Aetherfall.at("mage"), AstralHud::hud);
    installed = true;
  }

  static void save() {
    settings.setProperty("recommend", "" + tips);
    settings.setProperty("combo", "" + (way + 1));
    settings.setProperty("toggle", "" + toggle);
    settings.setProperty("soft", "" + soft);
    try (var out = Files.newOutputStream(prefs)) {
      settings.store(out, "Aetherfall | Astral magic");
    } catch (IOException e) {
      System.err.println(e);
    }
  }

  static void receive(Status s) {
    if (!s.rules().isEmpty()) Grimoire.shown = rules = new Grimoire(s.rules());
    mode = s.mode();
    mana = s.mana();
    capacity = s.capacity();
    regen = s.regen();
    charge = s.charge();
    boolean answer = !s.retry().isEmpty();
    for (int k = 1; k < 7; k++) answer |= s.cd()[k] > cd[k] + 2;
    cd = s.cd();
    total = s.total();
    used = s.used();
    ignore = s.ignore();
    next = s.next();
    surge = s.surge();
    if (!mode) cancel();
    if (!s.text().isEmpty()) notice(s.text());
    if (!s.retry().isEmpty()) {
      retry = s.retry();
      int refused = Grimoire.index(retry);
      if (refused == last && had != null) sent.put(refused, had);
      else sent.remove(refused);
      had = null;
      if (turned.equals(retry)) { // refused, so it is still the turn of that one
        from = before;
        turned = "";
      }
      if (spoken != null && spoken.code.equals(retry)) { // refused, so the pause of the one before it still counts
        spoken = earlier;
        spokenAt = earlierAt;
      }
      retryUntil = clock + Math.max(20, rules.i("chant.lockoutTicks"));
      tone(0, .65f);
    }
    if (answer) { // whatever was chosen with the cooldowns from before the chant does not count
      asked = false;
      step = -1;
      if (tips && active()) advise();
    }
  }

  static void notice(String text) {
    message = text;
    feedback = text.length() > 30 ? 70 : 36;
  }

  static boolean wand() {
    var p = Minecraft.getInstance().player;
    return p != null && p.isAlive() && !p.isSpectator() && Aetherfall.id(p.getMainHandItem()) == 2;
  }

  public static boolean active() {
    return mode && wand();
  }

  /** What index() adds to a key that chooses a combo. */
  private static final int CHOICE = 100;

  static int index(InputConstants.Key k) {
    if (!installed || k == null || k.equals(InputConstants.UNKNOWN)) return -1;
    var mc = Minecraft.getInstance();
    if (mc == null || mc.gui == null || mc.gui.screen() != null || !wand() || !mc.isWindowActive())
      return -1;
    if (choosing > 0 && !composing && k.getType() == InputConstants.Type.KEYSYM) {
      int v = k.getValue(), n = v >= 320 ? v - 320 : v - 48; // the row of numbers and the block of them
      if (n >= 0 && n <= 9) return CHOICE + (n + 9) % 10;
      if (v == 45 || v == 333) return CHOICE + 10; // minus, next to the zero
    }
    for (int j = 0; j < binding.length; j++)
      if (binding[j].matches(k) && (j == 0 || j == 15 || mode)) return j;
    return -1;
  }

  public static boolean claim(InputConstants.Key key) {
    // A number that has just closed the list must not change the hotbar as well.
    return held.contains(key) || index(key) >= 0;
  }

  public static boolean edge(InputConstants.Key key, boolean down) {
    if (!installed) return false;
    int j = index(key);
    if (!down) {
      if (held.remove(key) && (j == 8 || j == 9) && !toggle && composing) release();
      return false;
    }
    if (j < 0) return false;
    if (!held.add(key)) return true;
    if (j >= CHOICE) {
      choose(j - CHOICE);
      return true;
    }
    switch (j) {
      case 0 -> {
        cancel();
        send("T");
      }
      case 8, 9 -> {
        if (toggle && composing) {
          release();
          break;
        }
        if (!composing) {
          buffer = "";
          choosing = 0;
          composing = true;
          tone(1, .82f);
        }
      }
      case 10 -> { // once for the list, once more while it is open to show nothing
        tips = choosing == 0;
        choosing = tips ? 200 : 0;
        if (!tips) notice("콤보  OFF");
        save();
      }
      case 11 -> {
        cancel();
        toggle = !toggle;
        notice(toggle ? "영창 키  ·  다시 눌러 시전" : "영창 키  ·  떼면 시전");
        save();
      }
      case 12 -> send("I");
      case 13 -> {
        soft = !soft;
        notice("빛 효과 감소  " + (soft ? "ON" : "OFF"));
        save();
      }
      case 15 -> { cancel(); send("M"); }
      case 14 -> {
        cancel();
        notice("영창 취소");
      }
      case 7 -> {
        if (composing) {
          tone(0, .65f);
          notice("7  ·  독립 마법");
        } else send("7");
      }
      default -> {
        if (!composing) {
          retry = "";
          send("" + j);
        } else if (buffer.length() == 4) {
          tone(0, .75f);
          notice("최대 4단 영창");
        } else {
          buffer += j;
          retry = "";
          tone(1, .9f + .1f * buffer.length());
        }
      }
    }
    return true;
  }

  static void release() {
    String spell = buffer.isEmpty() && clock < retryUntil ? retry : buffer;
    cancel();
    if (!spell.isEmpty()) send(spell);
  }

  static void cancel() {
    choosing = 0;
    buffer = "";
    retry = "";
    composing = false;
  }

  static void send(String s) {
    if (Grimoire.valid(s)) {
      last = Grimoire.index(s);
      had = sent.put(last, clock);
      busy = clock;
      asked = true;
      if (path != null && Combo.WAYS[way].round())
        for (int k = 0; k < path.length; k++) {
          int j = (from + k) % path.length;
          if (!path[j].code.equals(s)) continue;
          before = from;
          from = (j + 1) % path.length;
          step = -1;
          turned = s;
          break;
        }
      if (s.length() > 1) {
        earlier = spoken;
        earlierAt = spokenAt;
        spoken = rules.new Plan(s);
        spokenAt = clock;
      }
    }
    if (ClientPlayNetworking.canSend(Input.TYPE)) ClientPlayNetworking.send(new Input(s));
  }

  static void choose(int n) {
    way = n;
    path = null;
    step = -1;
    from = 0;
    choosing = 0;
    asked = false;
    tips = true;
    advise();
    tone(1, 1.2f);
    notice("콤보 " + Combo.key(n) + "  ·  " + Combo.WAYS[n].name());
    save();
  }

  /** Ticks until the server takes another chant of several steps. Haste shortens this like the cooldowns. */
  private static double pause() {
    if (spoken == null) return 0;
    int s = spoken.skill[0];
    double quick = total[s] > 0 && spoken.cool[s] > 0 ? Math.min(1, (double) total[s] / spoken.cool[s]) : 1;
    return Math.max(0, rules.i("chant.lockoutTicks") * quick - (clock - spokenAt));
  }

  /** The next chant on the way to the ultimate. One that did not score comes back after a while. A round goes on for ever. */
  static void advise() {
    if (asked && clock - busy < 10) return;
    boolean round = Combo.WAYS[way].round();
    suggest = behind = "";
    if (charge >= rules.required && !round) {
      step = -1;
      suggest = "7";
      due = cd[7];
      return;
    }
    if (path == null || planned != rules || wide != capacity >= Combo.GROWN) {
      planned = rules;
      wide = capacity >= Combo.GROWN;
      path = Combo.WAYS[way].plans(rules, capacity);
      step = -1;
    }
    sent.values().removeIf(t -> clock - t > 100);
    var done = round ? new BitSet() : (BitSet) used.clone();
    if (!round) for (int k : sent.keySet()) done.set(k);
    if (round && from != 0 && clock - busy > Combo.REST) { // the next fight begins with the first one
      from = 0;
      step = -1;
    }
    step = Combo.next(rules, path, done, round ? from : 0, mana, capacity, regen, cd, surge, step);
    if (step < 0) return;
    suggest = path[step].code;
    due = Combo.wait(rules, path[step], mana, capacity, regen, cd, surge);
    if (path[step].n > 1) due = Math.max(due, pause());
    int n = 0;
    for (int k = 0; k < path.length && n < 3; k++) {
      int j = round ? (step + k) % path.length : k;
      if (j != step && !done.get(Grimoire.index(path[j].code))) {
        behind += (n > 0 ? "   " : "") + path[j].code;
        n++;
      }
    }
  }

  static void tick(Minecraft mc) {
    genesis.Rite.pulse(mc);
    SpellPose.tick(mc.level!=lastLevel);
    clock++;
    if (feedback > 0) feedback--;
    if (surge > 0) surge--;
    if (mc.level != lastLevel) {
      lastLevel = mc.level;
      held.clear();
      cancel();
      genesis.Astral.clear();
      Arrays.fill(played, -100);
      marked.clear();
      if (mc.level == null) {
        mode = false;
        charge = surge = 0;
        used.clear();
        sent.clear();
        spoken = null;
      }
      prompt = 110;
    }
    if (!wand() || mc.gui.screen() != null || !mc.isWindowActive()) {
      held.clear();
      cancel();
      if (!wand()) prompt = 100;
    } else if (prompt > 0) prompt--;
    if (!active()) return;
    if (clock >= retryUntil) retry = "";
    if (choosing > 0) choosing--;
    if (next > 0) next--;
    mana = Math.min(capacity, mana + regen);
    for (int j = 1; j < 8; j++) if (cd[j] > 0) cd[j]--;
    if (tips && clock % 4 == 0) advise();
  }

  static SoundEvent sound(int id) {
    return named("astral_" + id);
  }

  static SoundEvent named(String name) {
    return SoundEvent.createVariableRangeEvent(Aetherfall.at(name));
  }

  static SimpleSoundInstance heard(String name, float volume, float pitch, Vec3 p) {
    return new SimpleSoundInstance(
        named(name), SoundSource.PLAYERS, volume, pitch, RandomSource.create(), p.x, p.y, p.z);
  }

  /** The sound of an event. A step that follows another sounds of both, a first step of itself. */
  static String voice(int kind, int line) {
    String code = Grimoire.code(line);
    int n = code.length();
    return kind > 10 && kind < 17 && n > 1 ? "link_" + code.substring(n - 2) : "astral_" + kind;
  }

  /** Every combination has a melody of its own: one note per step, with the rings of its seal. */
  static void melody(MageNet.Glyph g) {
    String code = Grimoire.code(g.line());
    if (code.length() < 2) return;
    var player = Minecraft.getInstance().getSoundManager();
    for (int k = 0; k < code.length(); k++)
      player.playDelayed(heard("note_" + code.charAt(k), .9f, 1, g.p()), 1 + Math.round(1.6f * k));
  }

  /** How far the bodies of long chants have been heard to grow. */
  static final java.util.Map<Integer, Integer> grown = new java.util.HashMap<>();

  /** A long chant is drawn into one point before its last step. All its notes break out of there at once. */
  static void fuse(MageNet.Glyph g) {
    if (grown.size() > 64) grown.clear();
    Integer was = grown.put(g.id(), g.stage());
    if (was == null ? g.age() > 8 : was == g.stage()) return;
    String code = Grimoire.code(g.whole());
    int last = code.length() - 1;
    if (last < 2) return;
    boolean quick = "13".indexOf(code.charAt(last - 1)) >= 0; // the point is only reached after the step
    var player = Minecraft.getInstance().getSoundManager();
    if (g.stage() == last - 1 && !quick) player.playDelayed(heard("gather", .6f, 1, g.p()), 2);
    if (g.stage() < last) return;
    if (quick) player.play(heard("gather", .6f, 1.6f, g.p()));
    int at = quick ? 3 : 1;
    player.playDelayed(heard("fuse", 1.1f, 1, g.p()), at);
    for (int k = 0; k <= last; k++) player.playDelayed(heard("note_" + code.charAt(k), .75f, 1, g.p()), at);
  }

  /** The note of a skill. The ultimate has that of the first one, an octave lower. */
  private static SimpleSoundInstance note(int skill, float volume, Vec3 p) {
    return heard("note_" + (skill == 7 ? 1 : skill), volume, skill == 7 ? .5f : 1, p);
  }

  /** Marks that have been heard, and when a note, a burst and each hop of a transfer last sounded. */
  static final java.util.Map<Integer, Integer> marked = new java.util.HashMap<>();
  static final int[] rung = new int[8], passed = new int[4];
  static int burst;

  /** Every mark rings with the note of its spell. The third one draws all of them into one point, and they ring together. */
  static void seal(MageNet.Glyph g) {
    var player = Minecraft.getInstance().getSoundManager();
    if (g.kind() == 33) {
      if (Math.abs(clock - burst) < 2) return;
      burst = clock;
      player.play(heard("gather", .5f, 1.6f, g.p()));
      player.playDelayed(heard("seal", 1, 1, g.p()), 3);
      for (int k = 1; k <= 7; k++) if ((g.line() >> (k - 1) & 1) != 0) player.playDelayed(note(k, .6f, g.p()), 3);
      return;
    }
    if (marked.size() > 128) marked.clear();
    Integer was = marked.put(g.id(), g.stage());
    if (was != null && was == g.stage() || g.age() > 4) return;
    int skill = g.stage() == 0 ? g.flags() : Integer.numberOfTrailingZeros(g.line() & ~(1 << (g.flags() - 1))) + 1;
    if (skill < 1 || skill > 7 || Math.abs(clock - rung[skill]) < 2) return;
    rung[skill] = clock;
    player.play(note(skill, .4f, g.p()));
  }

  /** What is left of a blow flies on and strikes seven ticks later. Every further enemy sounds one note higher. */
  static void pass(MageNet.Glyph g) {
    int hop = Math.min(3, g.flags());
    if (Math.abs(clock - passed[hop]) < 2) return;
    passed[hop] = clock;
    var player = Minecraft.getInstance().getSoundManager();
    int at = 7 + Math.round(1.6f * hop); // as in Mantle
    Vec3 end = g.p().add(g.dir());
    if (hop == 0) player.play(heard("gather", .35f, 1.9f, g.p()));
    player.playDelayed(heard("astral_20", .5f, 1 + .08f * hop, end), at);
    player.playDelayed(note("2543".charAt(hop) - '0', .5f, end), at);
  }

  /** When the shield last cracked, an hour struck, the hands ran back, a clock broke and a singularity collapsed. */
  static final int[] told = new int[5];

  private static boolean lately(int k, int ticks) {
    if (Math.abs(clock - told[k]) < ticks) return true;
    told[k] = clock;
    return false;
  }

  /** Weakness, the wound clock and the collapse, see Omen. What is due at a certain moment begins early enough to end there. */
  static void omen(MageNet.Glyph g) {
    var player = Minecraft.getInstance().getSoundManager();
    if (marked.size() > 256) marked.clear();
    switch (g.kind()) {
      case 2 -> {
        int weight = g.flags() >> 2;
        float pitch = 1 - .022f * weight, length = 6 / pitch;
        if (weight == 0 || g.left() > length + 5 || marked.put(g.id(), 1) != null) return;
        player.playDelayed(heard("gather", .45f + .04f * weight, pitch, g.p()), Math.max(0, Math.round(g.left() - length)));
      }
      case 36 -> {
        Integer was = marked.put(g.id(), g.age());
        if ((was == null || g.age() < was) && g.age() <= 5 && !lately(0, 3)) player.playDelayed(heard("crack", .5f, .94f + .12f * (g.id() & 7) / 7, g.p()), Math.max(0, 3 - g.age()));
      }
      case 37 -> {
        Integer was = marked.put(g.id(), g.flags());
        if (g.flags() > (was == null ? 0 : was) && !lately(1, 2)) player.play(heard("tick", .42f, .86f + .04f * g.flags(), g.p()));
        if (g.flags() > 0 && g.left() <= 26 && g.left() > 12 && !lately(2, 24)) player.playDelayed(heard("rewind", .75f, 1, g.p()), Math.max(0, g.left() - 20));
      }
      case 38 -> {
        float w = (float) Math.min(1, g.dir().y / 15);
        if (!lately(4, 2)) player.play(heard("collapse", .75f + .55f * w, 1.16f - .24f * w, g.p()));
      }
      case 39 -> {
        if (!lately(3, 2)) player.play(heard("shatter", .7f + .02f * g.flags(), 1.10f - .012f * g.flags(), g.p()));
      }
      default -> {}
    }
  }

  static void tone(int id, float pitch) {
    Minecraft.getInstance()
        .getSoundManager()
        .play(SimpleSoundInstance.forUI(sound(id), pitch, .4f));
  }

  static void frame(Frame m) {
    genesis.Astral.receive(m, clock);
    for (var g : m.list())
      if (g.kind() == 27) {
        SpellPose.begin(g);
        melody(g);
      }
    for (var g : m.list())
      switch (g.kind()) {
        case 31 -> fuse(g);
        case 32, 33 -> seal(g);
        case 34 -> pass(g);
        case 2, 36, 37, 38, 39 -> omen(g);
        default -> {}
      }
    int slots = 4;
    for (var g : m.list()) {
      int k = g.kind();
      if (k < 10 || k >= 27 || k >= played.length || played[k] + (k == 20 ? 4 : 2) > clock) continue;
      if (played[k] + 2 > clock) continue;
      played[k] = clock;
      Minecraft.getInstance()
          .getSoundManager()
          .play(heard(voice(k, g.line()), k == 20 ? .38f : k < 17 && g.whole() > 42 ? .8f : 1.1f, 1f + g.stage() * .06f, g.p()));
      if (--slots == 0) break;
    }
  }

  public static void draw(GameRenderer renderer, Matrix4f vp) {
    if (!genesis.Rite.blind()) genesis.Astral.draw(renderer, vp, clock, soft);
  }
}
