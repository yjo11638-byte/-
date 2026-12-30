/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import com.mojang.blaze3d.platform.InputConstants;
import genesis.Astral;
import genesis.Rite;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import yj.aetherfall.Aetherfall;
import yj.aetherfall.AstralHud;
import yj.aetherfall.Grimoire;
import yj.aetherfall.MageNet;
import yj.aetherfall.SpellPose;
import yj.aetherfall.StatBook;

public final class Spells {
    static final KeyMapping[] binding = new KeyMapping[16];
    static final Set<InputConstants.Key> held = new HashSet<InputConstants.Key>();
    static final Path prefs = FabricLoader.getInstance().getConfigDir().resolve("mage-client.properties");
    static final Properties settings = new Properties();
    static boolean installed;
    static boolean mode;
    static boolean composing;
    static boolean toggle;
    static boolean tips;
    static boolean ignore;
    static boolean soft;
    static int charge;
    static int prompt;
    static int feedback;
    static int retryUntil;
    static int clock;
    static int next;
    static int surge;
    static double mana;
    static double capacity;
    static double regen;
    static int[] cd;
    static int[] total;
    static String buffer;
    static String retry;
    static String message;
    static String suggest;
    static BitSet used;
    static Grimoire rules;
    static final int[] played;
    static Object lastLevel;
    static final Map<Integer, Integer> grown;
    static final Map<Integer, Integer> marked;
    static final int[] rung;
    static final int[] passed;
    static int burst;

    static void install() {
        KeyMapping.Category category = KeyMapping.Category.register((Identifier)Aetherfall.at("mage"));
        String[] names = new String[]{"mode", "spell1", "spell2", "spell3", "spell4", "spell5", "spell6", "spell7", "hold", "alternate", "tips", "toggle", "ignore", "soft", "cancel", "ranks"};
        int[] defaults = new int[]{86, 49, 50, 51, 52, 53, 54, 55, 3, -1, 75, -1, -1, -1, 1, 74};
        for (int k = 0; k < names.length; ++k) {
            InputConstants.Type type = k == 8 || k == 14 ? InputConstants.Type.MOUSE : InputConstants.Type.KEYSYM;
            Spells.binding[k] = KeyMappingHelper.registerKeyMapping((KeyMapping)new KeyMapping("key.aetherfall." + names[k], type, defaults[k], category));
        }
        if (Files.isRegularFile(prefs, new LinkOption[0])) {
            try (InputStream in = Files.newInputStream(prefs, new OpenOption[0]);){
                settings.load(in);
            }
            catch (IOException e) {
                System.err.println(e);
            }
        }
        tips = Boolean.parseBoolean(settings.getProperty("recommend", "false"));
        toggle = Boolean.parseBoolean(settings.getProperty("toggle", "false"));
        soft = Boolean.parseBoolean(settings.getProperty("soft", "false"));
        ClientPlayNetworking.registerGlobalReceiver(MageNet.Ranks.TYPE, (m, c) -> StatBook.receive(m));
        ClientPlayNetworking.registerGlobalReceiver(MageNet.Status.TYPE, (m, c) -> Spells.receive(m));
        ClientPlayNetworking.registerGlobalReceiver(MageNet.Frame.TYPE, (m, c) -> Spells.frame(m));
        ClientTickEvents.END_CLIENT_TICK.register(Spells::tick);
        HudElementRegistry.attachElementBefore((Identifier)VanillaHudElements.CHAT, (Identifier)Aetherfall.at("mage"), AstralHud::hud);
        installed = true;
    }

    static void save() {
        settings.setProperty("recommend", "" + tips);
        settings.setProperty("toggle", "" + toggle);
        settings.setProperty("soft", "" + soft);
        try (OutputStream out = Files.newOutputStream(prefs, new OpenOption[0]);){
            settings.store(out, "Aetherfall | Astral magic");
        }
        catch (IOException e) {
            System.err.println(e);
        }
    }

    static void receive(MageNet.Status s) {
        if (!s.rules().isEmpty()) {
            Grimoire.shown = rules = new Grimoire(s.rules());
        }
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
        if (!mode) {
            Spells.cancel();
        }
        if (!s.text().isEmpty()) {
            Spells.notice(s.text());
        }
        if (!s.retry().isEmpty()) {
            retry = s.retry();
            retryUntil = clock + Math.max(20, rules.i("chant.lockoutTicks"));
            Spells.tone(0, 0.65f);
        }
    }

    static void notice(String text) {
        message = text;
        feedback = text.length() > 30 ? 70 : 36;
    }

    static boolean wand() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && p.isAlive() && !p.isSpectator() && Aetherfall.id(p.getMainHandItem()) == 2;
    }

    public static boolean active() {
        return mode && Spells.wand();
    }

    static int index(InputConstants.Key k) {
        if (!installed || k == null || k.equals((Object)InputConstants.UNKNOWN)) {
            return -1;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null || mc.gui.screen() != null || !Spells.wand() || !mc.isWindowActive()) {
            return -1;
        }
        for (int j = 0; j < binding.length; ++j) {
            if (!binding[j].matches(k) || j != 0 && j != 15 && !mode) continue;
            return j;
        }
        return -1;
    }

    public static boolean claim(InputConstants.Key key) {
        return Spells.index(key) >= 0;
    }

    public static boolean edge(InputConstants.Key key, boolean down) {
        if (!installed) {
            return false;
        }
        int j = Spells.index(key);
        if (!down) {
            if (held.remove(key) && (j == 8 || j == 9) && !toggle && composing) {
                Spells.release();
            }
            return false;
        }
        if (j < 0) {
            return false;
        }
        if (!held.add(key)) {
            return true;
        }
        switch (j) {
            case 0: {
                Spells.cancel();
                Spells.send("T");
                break;
            }
            case 8: 
            case 9: {
                if (toggle && composing) {
                    Spells.release();
                    break;
                }
                if (composing) break;
                buffer = "";
                composing = true;
                Spells.tone(1, 0.82f);
                break;
            }
            case 10: {
                tips = !tips;
                Spells.notice("\ubbf8\uc0ac\uc6a9 \ucd94\ucc9c  " + (tips ? "ON" : "OFF"));
                Spells.save();
                break;
            }
            case 11: {
                Spells.cancel();
                toggle = !toggle;
                Spells.notice(toggle ? "\uc601\ucc3d \ud0a4  \u00b7  \ub2e4\uc2dc \ub20c\ub7ec \uc2dc\uc804" : "\uc601\ucc3d \ud0a4  \u00b7  \ub5bc\uba74 \uc2dc\uc804");
                Spells.save();
                break;
            }
            case 12: {
                Spells.send("I");
                break;
            }
            case 13: {
                soft = !soft;
                Spells.notice("\ube5b \ud6a8\uacfc \uac10\uc18c  " + (soft ? "ON" : "OFF"));
                Spells.save();
                break;
            }
            case 15: {
                Spells.cancel();
                Spells.send("M");
                break;
            }
            case 14: {
                Spells.cancel();
                Spells.notice("\uc601\ucc3d \ucde8\uc18c");
                break;
            }
            case 7: {
                if (composing) {
                    Spells.tone(0, 0.65f);
                    Spells.notice("7  \u00b7  \ub3c5\ub9bd \ub9c8\ubc95");
                    break;
                }
                Spells.send("7");
                break;
            }
            default: {
                if (!composing) {
                    retry = "";
                    Spells.send("" + j);
                    break;
                }
                if (buffer.length() == 4) {
                    Spells.tone(0, 0.75f);
                    Spells.notice("\ucd5c\ub300 4\ub2e8 \uc601\ucc3d");
                    break;
                }
                buffer = buffer + j;
                retry = "";
                Spells.tone(1, 0.9f + 0.1f * (float)buffer.length());
            }
        }
        return true;
    }

    static void release() {
        String spell = buffer.isEmpty() && clock < retryUntil ? retry : buffer;
        Spells.cancel();
        if (!spell.isEmpty()) {
            Spells.send(spell);
        }
    }

    static void cancel() {
        buffer = "";
        retry = "";
        composing = false;
    }

    static void send(String s) {
        if (ClientPlayNetworking.canSend(MageNet.Input.TYPE)) {
            ClientPlayNetworking.send((CustomPacketPayload)new MageNet.Input(s));
        }
    }

    static void tick(Minecraft mc) {
        Rite.pulse(mc);
        SpellPose.tick(mc.level != lastLevel);
        ++clock;
        if (feedback > 0) {
            --feedback;
        }
        if (surge > 0) {
            --surge;
        }
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            held.clear();
            Spells.cancel();
            Astral.clear();
            Arrays.fill(played, -100);
            marked.clear();
            if (mc.level == null) {
                mode = false;
                surge = 0;
                charge = 0;
                used.clear();
            }
            prompt = 110;
        }
        if (!Spells.wand() || mc.gui.screen() != null || !mc.isWindowActive()) {
            held.clear();
            Spells.cancel();
            if (!Spells.wand()) {
                prompt = 100;
            }
        } else if (prompt > 0) {
            --prompt;
        }
        if (!Spells.active()) {
            return;
        }
        if (clock >= retryUntil) {
            retry = "";
        }
        if (next > 0) {
            --next;
        }
        mana = Math.min(capacity, mana + regen);
        for (int j = 1; j < 8; ++j) {
            if (cd[j] <= 0) continue;
            int n = j;
            cd[n] = cd[n] - 1;
        }
        if (tips && clock % 10 == 0) {
            suggest = "";
            int best = -1;
            for (int k = 7; k <= 1554; ++k) {
                if (used.get(k)) continue;
                Grimoire grimoire = rules;
                Objects.requireNonNull(grimoire);
                Grimoire.Plan plan = new Grimoire.Plan(grimoire, Grimoire.code(k));
                if ((double)rules.price(plan.price, surge > 0, capacity) > mana + 0.001) continue;
                int score = plan.n * 12 - plan.price;
                boolean ok = true;
                boolean offense = false;
                for (int n = 0; n < plan.n; ++n) {
                    int spell = plan.skill[n];
                    if (cd[spell] > 0) {
                        ok = false;
                        break;
                    }
                    if (spell != 1 && spell != 3) continue;
                    offense = true;
                }
                if (offense) {
                    score += 20;
                }
                if (!ok || score <= best) continue;
                suggest = plan.code + "  \u00b7  " + plan.price + " MP";
                best = score;
            }
        }
    }

    static SoundEvent sound(int id) {
        return Spells.named("astral_" + id);
    }

    static SoundEvent named(String name) {
        return SoundEvent.createVariableRangeEvent((Identifier)Aetherfall.at(name));
    }

    static SimpleSoundInstance heard(String name, float volume, float pitch, Vec3 p) {
        return new SimpleSoundInstance(Spells.named(name), SoundSource.PLAYERS, volume, pitch, RandomSource.create(), p.x, p.y, p.z);
    }

    static String voice(int kind, int line) {
        String code = Grimoire.code(line);
        int n = code.length();
        return kind > 10 && kind < 17 && n > 1 ? "link_" + code.substring(n - 2) : "astral_" + kind;
    }

    static void melody(MageNet.Glyph g) {
        String code = Grimoire.code(g.line());
        if (code.length() < 2) {
            return;
        }
        SoundManager player = Minecraft.getInstance().getSoundManager();
        for (int k = 0; k < code.length(); ++k) {
            player.playDelayed((SoundInstance)Spells.heard("note_" + code.charAt(k), 0.9f, 1.0f, g.p()), 1 + Math.round(1.6f * (float)k));
        }
    }

    static void fuse(MageNet.Glyph g) {
        Integer was;
        if (grown.size() > 64) {
            grown.clear();
        }
        if ((was = grown.put(g.id(), g.stage())) == null ? g.age() > 8 : was.intValue() == g.stage()) {
            return;
        }
        String code = Grimoire.code(g.whole());
        int last = code.length() - 1;
        if (last < 2) {
            return;
        }
        boolean quick = "13".indexOf(code.charAt(last - 1)) >= 0;
        SoundManager player = Minecraft.getInstance().getSoundManager();
        if (g.stage() == last - 1 && !quick) {
            player.playDelayed((SoundInstance)Spells.heard("gather", 0.6f, 1.0f, g.p()), 2);
        }
        if (g.stage() < last) {
            return;
        }
        if (quick) {
            player.play((SoundInstance)Spells.heard("gather", 0.6f, 1.6f, g.p()));
        }
        int at = quick ? 3 : 1;
        player.playDelayed((SoundInstance)Spells.heard("fuse", 1.1f, 1.0f, g.p()), at);
        for (int k = 0; k <= last; ++k) {
            player.playDelayed((SoundInstance)Spells.heard("note_" + code.charAt(k), 0.75f, 1.0f, g.p()), at);
        }
    }

    private static SimpleSoundInstance note(int skill, float volume, Vec3 p) {
        return Spells.heard("note_" + (skill == 7 ? 1 : skill), volume, skill == 7 ? 0.5f : 1.0f, p);
    }

    static void seal(MageNet.Glyph g) {
        int skill;
        Integer was;
        SoundManager player = Minecraft.getInstance().getSoundManager();
        if (g.kind() == 33) {
            if (Math.abs(clock - burst) < 2) {
                return;
            }
            burst = clock;
            player.play((SoundInstance)Spells.heard("gather", 0.5f, 1.6f, g.p()));
            player.playDelayed((SoundInstance)Spells.heard("seal", 1.0f, 1.0f, g.p()), 3);
            for (int k = 1; k <= 7; ++k) {
                if ((g.line() >> k - 1 & 1) == 0) continue;
                player.playDelayed((SoundInstance)Spells.note(k, 0.6f, g.p()), 3);
            }
            return;
        }
        if (marked.size() > 128) {
            marked.clear();
        }
        if ((was = marked.put(g.id(), g.stage())) != null && was.intValue() == g.stage() || g.age() > 4) {
            return;
        }
        int n = skill = g.stage() == 0 ? g.flags() : Integer.numberOfTrailingZeros(g.line() & ~(1 << g.flags() - 1)) + 1;
        if (skill < 1 || skill > 7 || Math.abs(clock - rung[skill]) < 2) {
            return;
        }
        Spells.rung[skill] = clock;
        player.play((SoundInstance)Spells.note(skill, 0.4f, g.p()));
    }

    static void pass(MageNet.Glyph g) {
        int hop = Math.min(3, g.flags());
        if (Math.abs(clock - passed[hop]) < 2) {
            return;
        }
        Spells.passed[hop] = clock;
        SoundManager player = Minecraft.getInstance().getSoundManager();
        int at = 7 + Math.round(1.6f * (float)hop);
        Vec3 end = g.p().add(g.dir());
        if (hop == 0) {
            player.play((SoundInstance)Spells.heard("gather", 0.35f, 1.9f, g.p()));
        }
        player.playDelayed((SoundInstance)Spells.heard("astral_20", 0.5f, 1.0f + 0.08f * (float)hop, end), at);
        player.playDelayed((SoundInstance)Spells.note("2543".charAt(hop) - 48, 0.5f, end), at);
    }

    static void tone(int id, float pitch) {
        Minecraft.getInstance().getSoundManager().play((SoundInstance)SimpleSoundInstance.forUI((SoundEvent)Spells.sound(id), (float)pitch, (float)0.4f));
    }

    static void frame(MageNet.Frame m) {
        Astral.receive(m, clock);
        for (MageNet.Glyph g : m.list()) {
            if (g.kind() != 27) continue;
            SpellPose.begin(g);
            Spells.melody(g);
        }
        for (MageNet.Glyph g : m.list()) {
            switch (g.kind()) {
                case 31: {
                    Spells.fuse(g);
                    break;
                }
                case 32: 
                case 33: {
                    Spells.seal(g);
                    break;
                }
                case 34: {
                    Spells.pass(g);
                    break;
                }
            }
        }
        int slots = 4;
        for (MageNet.Glyph g : m.list()) {
            int k = g.kind();
            if (k < 10 || k >= 27 || k >= played.length || played[k] + (k == 20 ? 4 : 2) > clock || played[k] + 2 > clock) continue;
            Spells.played[k] = clock;
            Minecraft.getInstance().getSoundManager().play((SoundInstance)Spells.heard(Spells.voice(k, g.line()), k == 20 ? 0.38f : (k < 17 && g.whole() > 42 ? 0.8f : 1.1f), 1.0f + (float)g.stage() * 0.06f, g.p()));
            if (--slots != 0) continue;
            break;
        }
    }

    public static void draw(GameRenderer renderer, Matrix4f vp) {
        if (!Rite.blind()) {
            Astral.draw(renderer, vp, clock, soft);
        }
    }

    static {
        capacity = 100.0;
        cd = new int[8];
        total = new int[8];
        buffer = "";
        retry = "";
        message = "";
        suggest = "";
        used = new BitSet();
        rules = new Grimoire(Grimoire.DEFAULT);
        played = new int[30];
        grown = new HashMap<Integer, Integer>();
        marked = new HashMap<Integer, Integer>();
        rung = new int[8];
        passed = new int[4];
    }
}

