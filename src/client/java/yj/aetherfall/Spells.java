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
  static final KeyMapping[] binding = new KeyMapping[15];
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
      "cancel"
    };
    int[] defaults = {86, 49, 50, 51, 52, 53, 54, 55, 3, -1, 75, -1, -1, -1, 1};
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
    toggle = Boolean.parseBoolean(settings.getProperty("toggle", "false"));
    soft = Boolean.parseBoolean(settings.getProperty("soft", "false"));
    ClientPlayNetworking.registerGlobalReceiver(Status.TYPE, (m, c) -> receive(m));
    ClientPlayNetworking.registerGlobalReceiver(Frame.TYPE, (m, c) -> frame(m));
    ClientTickEvents.END_CLIENT_TICK.register(Spells::tick);
    HudElementRegistry.attachElementBefore(
        VanillaHudElements.CHAT, Aetherfall.at("mage"), AstralHud::hud);
    installed = true;
  }

  static void save() {
    settings.setProperty("recommend", "" + tips);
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
      retryUntil = clock + Math.max(20, rules.i("chant.lockoutTicks"));
      tone(0, .65f);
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

  static int index(InputConstants.Key k) {
    if (!installed || k == null || k.equals(InputConstants.UNKNOWN)) return -1;
    var mc = Minecraft.getInstance();
    if (mc == null || mc.gui == null || mc.gui.screen() != null || !wand() || !mc.isWindowActive())
      return -1;
    for (int j = 0; j < binding.length; j++)
      if (binding[j].matches(k) && (j == 0 || mode)) return j;
    return -1;
  }

  public static boolean claim(InputConstants.Key key) {
    return index(key) >= 0;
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
          composing = true;
          tone(1, .82f);
        }
      }
      case 10 -> {
        tips = !tips;
        notice("미사용 추천  " + (tips ? "ON" : "OFF"));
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
    buffer = "";
    retry = "";
    composing = false;
  }

  static void send(String s) {
    if (ClientPlayNetworking.canSend(Input.TYPE)) ClientPlayNetworking.send(new Input(s));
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
    if (next > 0) next--;
    mana = Math.min(capacity, mana + regen);
    for (int j = 1; j < 8; j++) if (cd[j] > 0) cd[j]--;
    if (tips && clock % 10 == 0) {
      suggest = "";
      int best = -1;
      for (int k = 7; k <= 1554; k++) {
        if (used.get(k)) continue;
        var plan = rules.new Plan(Grimoire.code(k));
        if (rules.price(plan.price, surge > 0, capacity) > mana + .001) continue;
        int score = plan.n * 12 - plan.price;
        boolean ok = true, offense = false;
        for (int n = 0; n < plan.n; n++) {
          int spell = plan.skill[n];
          if (cd[spell] > 0) {
            ok = false;
            break;
          }
          if (spell == 1 || spell == 3) offense = true;
        }
        if (offense) score += 20;
        if (ok && score > best) {
          suggest = plan.code + "  ·  " + plan.price + " MP";
          best = score;
        }
      }
    }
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
