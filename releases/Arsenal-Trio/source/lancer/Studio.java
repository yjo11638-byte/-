package lancer;

import static org.lwjgl.opengl.GL33C.*;

import com.mojang.blaze3d.opengl.GlTexture;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import javax.imageio.ImageIO;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;

/** Test bench. Active only when a system property names a mode and the game folder carries a marker file. */
final class Studio {
    private Studio() {}
    static final boolean on = System.getProperty("lancer.studio") != null && Files.isRegularFile(Path.of(".lancer-lab"));
    static final String mode = on ? System.getProperty("lancer.studio") : "";
    private interface Rail { float[] at(double s); }                       // left, up, ahead, aim xyz, fov from the stage
    private record Step(int tick, Runnable run) {}
    private static final List<Step> script = new ArrayList<>(); private static int next, tick = -1, wait; private static boolean opened, staged, showHud; private static Rail rail; private static double railFrom; private static Vec3 stage = Vec3.ZERO; private static float facing; static float fov = 70; private static boolean go, sprint, back;
    static boolean rail() { return on && rail != null; }
    static boolean hud() { return showHud; }
    static boolean steering() { return on && (go || back); }
    static void walk(ClientInput in, Field move) throws ReflectiveOperationException { in.keyPresses = new Input(go, back, false, false, false, false, sprint); move.set(in, new Vec2(0, go ? 1 : -1)); }

    private static Minecraft mc() { return Minecraft.getInstance(); }
    private static void say(String f, Object... a) { System.out.println("[STUDIO] " + String.format(Locale.ROOT, f, a)); }
    private static void cmd(String c) { mc().player.connection.sendCommand(c); }
    private static void at(int t, Runnable r) { script.add(new Step(t, r)); }
    private static void rail(Rail r) { rail = r; railFrom = Client.now; }
    private static float[] v(double... a) { float[] f = new float[7]; for (int i = 0; i < 7; i++) f[i] = (float) a[i]; return f; }
    private static Rail hold(double... a) { return s -> v(a); }
    private static Rail move(double secs, double[] a, double[] b) { return s -> { double u = Art.ease(0, secs, s); float[] f = new float[7]; for (int i = 0; i < 7; i++) f[i] = (float) (a[i] + (b[i] - a[i]) * u); return f; }; }
    static void camera(Camera cam, Method p, Method r) throws ReflectiveOperationException {
        float[] f = rail.at(Client.now - railFrom); double a = -Math.toRadians(facing), c = Math.cos(a), s = Math.sin(a); fov = f[6]; Client.point(cam, Client.lift(stage.add(c * f[0] + s * f[2], f[1], -s * f[0] + c * f[2])), stage.add(c * f[3] + s * f[5], f[4], -s * f[3] + c * f[5]), 1);
    }

    /** High, open ground with a clear view ahead. */
    private static void place() {
        var lv = mc().level; int bx = mc().player.getBlockX(), bz = mc().player.getBlockZ(); double best = -1e9; int X = bx, Z = bz, Y = 0; float yaw = 0;
        for (int x = bx - 72; x <= bx + 72; x += 3) for (int z = bz - 72; z <= bz + 72; z += 3) {
            int y = lv.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), flat = 0; if (y < 60 || !lv.getFluidState(new net.minecraft.core.BlockPos(x, y - 1, z)).isEmpty() || lv.getBlockState(new net.minecraft.core.BlockPos(x, y - 1, z)).is(net.minecraft.tags.BlockTags.LEAVES)) continue;
            for (int i = 0; i < 24; i++) { double a = i * Math.PI / 12, d = i % 3 == 0 ? 3 : i % 3 == 1 ? 6 : 9; flat += Math.min(4, Math.abs(lv.getHeight(Heightmap.Types.MOTION_BLOCKING, x + (int) (Math.sin(a) * d), z + (int) (Math.cos(a) * d)) - y)); }
            for (int k = 0; k < 8; k++) { double q = k * 45, s = -flat * 1.3 + y * .10; for (int d = 6; d <= 60; d += 6) for (int j = -4; j <= 4; j++) { double a = Math.toRadians(-q + j * 13); int h = lv.getHeight(Heightmap.Types.MOTION_BLOCKING, x + (int) (Math.sin(a) * d), z + (int) (Math.cos(a) * d)) - y; s += h > 1 ? -Math.min(h, 6) * .5 : h < -14 ? .1 : .35; } if (s > best) { best = s; X = x; Z = z; Y = y; yaw = (float) q; } }
        }
        stage = new Vec3(X + .5, Y, Z + .5); facing = yaw; say("stage %s yaw %.0f score %.1f", stage, yaw, best); cmd(String.format(Locale.ROOT, "tp @s %.1f %d %.1f %.1f 0", X + .5, Y, Z + .5, yaw));
    }
    private static float lookYaw, lookPitch; private static boolean looking;
    private static void look(float yaw, float pitch) { lookYaw = yaw; lookPitch = pitch; looking = true; var p = mc().player; p.setYRot(yaw); p.setXRot(pitch); p.yRotO = yaw; p.xRotO = pitch; }
    private static void foe(String type, double left, double ahead, String nbt) { double a = -Math.toRadians(facing), c = Math.cos(a), s = Math.sin(a), x = stage.x + c * left + s * ahead, z = stage.z - s * left + c * ahead; int y = mc().level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)); cmd(String.format(Locale.ROOT, "summon minecraft:%s %.2f %d %.2f {PersistenceRequired:1b,%s}", type, x, y, z, nbt)); }
    private static void home() { looking = false; cmd(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f 0", stage.x, stage.y, stage.z, facing)); }

    static void tick(Minecraft m) {
        if (!on) return;
        if (mode.startsWith("guest") && m.player == null) {
            if (m.gui.screen() instanceof TitleScreen s && m.gui.overlay() == null || m.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen) { if (++knock % 60 == 1) { say("knocking"); var a = new net.minecraft.client.multiplayer.resolver.ServerAddress("127.0.0.1", 25597); net.minecraft.client.gui.screens.ConnectScreen.startConnecting(new TitleScreen(), m, a, new net.minecraft.client.multiplayer.ServerData("lab", "127.0.0.1:25597", net.minecraft.client.multiplayer.ServerData.Type.OTHER), false, null); } }
            opened = true;
        }
        if (!opened && m.gui.screen() instanceof TitleScreen s && m.gui.overlay() == null) {
            opened = true; var f = m.createWorldOpenFlows(); String name = "SwordLab"; long seed = Long.getLong("lancer.seed", 20261227L);
            if (Files.isRegularFile(Path.of("saves", name, "level.dat"))) f.openWorld(name, m::stop);
            else f.createFreshLevel(name, new LevelSettings(name, GameType.SURVIVAL, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT), new WorldOptions(seed, false, false), WorldPresets::createNormalWorldDimensions, s);
        }
        if (++wait > Integer.getInteger("lancer.limit", 4000)) { say("time limit"); quit(); return; } if (m.player == null) return; if (m.gui.screen() != null && !m.player.isDeadOrDying()) { say("closing %s", m.gui.screen().getClass().getSimpleName()); m.gui.setScreen(null); } if (Client.broken) { say("renderer broken"); quit(); return; }
        tick++; if (looking && !Client.dashing()) look(lookYaw, lookPitch);
        if (tick == 10 && !mode.startsWith("guest")) for (String c : new String[]{"time set " + System.getProperty("lancer.time", "4000"), "weather clear", "gamemode creative", "kill @e[type=!minecraft:player]", "lancer join", "lancer level 10"}) cmd(c);
        if (tick == 90) { staged = true; if (mode.startsWith("guest")) stage = m.player.position(); else place(); direct(); script.sort(Comparator.comparingInt(Step::tick)); }
        while (staged && next < script.size() && script.get(next).tick <= tick - 90) { var s = script.get(next++); try { s.run.run(); } catch (RuntimeException e) { e.printStackTrace(); } }
    }
    private static void quit() { stopFilm(); mc().stop(); }

    // --- scripts ----------------------------------------------------------------------------------------------------
    private static void ready(int tier, int t) { at(t, () -> { cmd("lancer level " + (tier == 1 ? 1 : tier == 2 ? 5 : 10)); cmd("gamemode survival"); cmd("effect give @s minecraft:resistance infinite 4 true"); cmd("effect give @s minecraft:saturation infinite 0 true"); home(); look(facing, 0); }); at(t + 6, () -> { var inv = mc().player.getInventory(); for (int i = 0; i < 9; i++) if (Order.swordRank(inv.getItem(i)) > 0) inv.setSelectedSlot(i); }); }
    private static void direct() {
        if (!Boolean.getBoolean("lancer.keephud")) at(0, () -> { if (!mc().gui.hud.isHidden()) mc().gui.hud.toggle(); });
        String kind = mode.contains("-") ? mode.substring(0, mode.indexOf('-')) : mode;
        switch (kind) {
            case "model" -> {
                for (int i = 1; i <= 3; i++) { int k = i, t = 20 + (i - 1) * 60; ready(k, t); at(t + 26, () -> rail(hold(-.9, 1.45, 3.0, 0, 1.02, .1, 42))); at(t + 34, () -> still("model_" + k + "_front")); at(t + 36, () -> rail(hold(2.2, 1.5, -2.2, 0, 1.02, 0, 42))); at(t + 44, () -> still("model_" + k + "_back")); at(t + 46, () -> rail(hold(-.55, 1.75, 1.15, 0, 1.45, .1, 40))); at(t + 54, () -> still("model_" + k + "_close")); }
                at(205, Studio::quit);
            }
            case "moves" -> {
                int tier = mode.endsWith("1") ? 1 : mode.endsWith("2") ? 2 : 3; ready(tier, 10); at(20, () -> rail(hold(-3.3, 1.6, 3.4, 0, 1.15, .7, 50))); at(20, () -> foe("husk", 0, 2.4, "NoAI:1b,Health:1000f,attributes:[{id:\"minecraft:max_health\",base:1000}]")); if (tier > 1) at(50, () -> Client.use());
                at(90, () -> { look(facing, 0); rapid = true; rapidName = "moves" + tier; }); at(tier == 3 ? 112 : 112, () -> { }); for (int i = 0; i < 90; i++) at(90 + i, () -> Client.holding(true)); at(185, () -> rapid = false); at(195, Studio::quit);
            }
            case "marks" -> { ready(3, 10); boolean first = mode.contains("first"); at(20, () -> { mc().options.setCameraType(first ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK); herd(); }); at(60, () -> { marks = times(System.getProperty("lancer.marks", "0.6,1.2,1.56,1.8,2.4,3.2,4.0,4.6,5.2,5.9,6.4,6.9,7.4,7.9,8.4,9.0,9.42,9.54,9.58,9.62,9.72,10.1,10.5,10.75,10.95,11.03,11.12,11.25,11.45,11.8,12.3,13,13.8,14.6")); if (mode.contains("side") || mode.contains("top") || mode.contains("far") || mode.contains("front")) rail(ultRail(mode)); cmd("lancer test"); }); at(400, Studio::quit); }
            case "film" -> { ready(3, 10); boolean first = mode.contains("first"); at(20, () -> { mc().options.setCameraType(first ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK); herd(); }); at(60, () -> { if (mode.contains("far") || mode.contains("side") || mode.contains("behind") || mode.contains("front")) rail(ultRail(mode)); }); at(70, () -> { film(mode + ".mp4", Integer.getInteger("lancer.fps", 60)); cmd("lancer test"); }); at(385, Studio::quit); }
            case "duel" -> duel();
            case "bench" -> {
                ready(3, 10); at(40, () -> { mc().options.setCameraType(CameraType.THIRD_PERSON_BACK); herd(); begin("idle_with_sword"); }); at(200, () -> { end(); Client.use(); begin("aura_blade"); }); at(340, () -> { end(); cmd("gamemode creative"); mc().player.getInventory().setSelectedSlot(8); }); at(360, () -> begin("vanilla_same_view")); at(500, () -> { end(); mc().player.getInventory().setSelectedSlot(0); cmd("gamemode survival"); });
                at(540, () -> cmd("lancer test")); at(870, () -> { mc().options.setCameraType(CameraType.FIRST_PERSON); herd(); }); at(880, () -> cmd("lancer test")); at(1200, Studio::quit);
            }
            case "check" -> check();
            case "keys" -> {     // the real way in: key and button events as the window delivers them
                ready(3, 10); at(30, () -> foe("husk", 0, 2.4, "NoAI:1b,Health:900f,attributes:[{id:\"minecraft:max_health\",base:900}]")); var o = mc().options;
                at(60, () -> { say("== left button"); tap(o.keyAttack); }); at(64, () -> say("attack step %d", step())); at(90, () -> { say("== right button"); tap(o.keyUse); }); at(104, () -> say("aura ticks %d", Client.me[6]));
                at(120, () -> { cmd("kill @e[type=husk]"); say("== shift + right button"); o.keyShift.setDown(true); }); at(124, () -> { at0 = mc().player.position(); tap(o.keyUse); }); at(140, () -> { o.keyShift.setDown(false); say("moved %.1f blocks", mc().player.position().distanceTo(at0)); });
                at(170, () -> { say("== R through the keyboard handler"); try { var m = net.minecraft.client.KeyboardHandler.class.getDeclaredMethod("keyPress", long.class, int.class, net.minecraft.client.input.KeyEvent.class); m.setAccessible(true); for (int a = 1; a >= 0; a--) m.invoke(mc().keyboardHandler, mc().getWindow().handle(), a, new net.minecraft.client.input.KeyEvent(82, 19, 0)); } catch (ReflectiveOperationException e) { e.printStackTrace(); } });
                at(190, () -> say("cast running: %s", Client.focus() != null)); at(200, () -> cmd("lancer cancel")); at(215, Studio::quit);
            }
            case "host" -> host();
            case "guest" -> {
                marks = times("0.9,1.6,2.8,5.0,6.3,7.2,9.2,9.6,10.1,10.8,11.05,11.2,11.5,12.4,14"); at(0, () -> say("guest is in at %s", mc().player.position()));
                for (int i = 0; i < 1500; i += 10) at(i, () -> { var c = Client.focus(); if (c != null) { seen = true; say("clock guest cast=%.3f wall=%d mine=%s forced_camera=%s health=%.1f", c.time, System.currentTimeMillis(), c.mine(), Client.filming(), mc().player.getHealth()); } else if (seen && ++gone == 4) quit(); });
                for (int i = 0; i < 60; i++) { int k = i; at(20 + i * 10, () -> { for (var b : Client.bodies.values()) if (b.who != null && b.who != mc().player && b.act != null && shots < 14) { shots++; want = "guest_%02d_step%d".formatted(k, b.act.step); } }); }
            }
            default -> { say("unknown mode"); at(5, Studio::quit); }
        }
    }
    private static Vec3 at0 = Vec3.ZERO; private static void tap(net.minecraft.client.KeyMapping k) { net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(k.saveString())); }
    private static int step() { for (var b : Client.bodies.values()) if (b.who == mc().player && b.act != null) return b.act.step; return 0; }
    private static int knock, gone, shots; private static boolean seen, begun;
    /** Two clients on this computer: the world is opened on the loopback address only, the other client joins and watches. */
    private static void host() {
        ready(3, 10); at(5, () -> { var sv = mc().getSingleplayerServer(); sv.execute(() -> { try { sv.setUsesAuthentication(false); sv.getConnection().startTcpServerListener(java.net.InetAddress.getLoopbackAddress(), 25597); say("listening on loopback"); } catch (java.io.IOException e) { e.printStackTrace(); } }); });
        at(20, () -> mc().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        for (int i = 0; i < 70; i++) at(30 + i * 20, () -> { if (begun || mc().getSingleplayerServer().getPlayerList().getPlayerCount() < 2) return; begun = true; int n = tick - 90 + 90; say("guest joined");
            double a = -Math.toRadians(facing), x = stage.x + Math.cos(a) * 4.5 + Math.sin(a) * 5, z = stage.z - Math.sin(a) * 4.5 + Math.cos(a) * 5;
            at(n, () -> { cmd(String.format(Locale.ROOT, "tp Guest %.2f %.2f %.2f facing %.2f %.2f %.2f", x, stage.y + .1, z, stage.x, stage.y + 1.4, stage.z)); cmd("gamemode survival Guest"); cmd("effect give Guest minecraft:regeneration 2 4 true"); });
            at(n + 30, () -> foe("husk", 0, 2.2, "NoAI:1b,Health:900f,attributes:[{id:\"minecraft:max_health\",base:900}]")); for (int k = 0; k < 60; k++) at(n + 40 + k, () -> Client.holding(true)); at(n + 106, () -> Client.use()); for (int k = 0; k < 40; k++) at(n + 130 + k, () -> Client.holding(true)); at(n + 180, Studio::home); at(n + 190, () -> cmd("effect clear Guest")); at(n + 200, () -> cmd("lancer test"));
            for (int k = 0; k < 300; k += 10) at(n + 200 + k, () -> { var c = Client.focus(); if (c != null) say("clock host cast=%.3f wall=%d", c.time, System.currentTimeMillis()); });
            at(n + 500, () -> { var sv = mc().getSingleplayerServer(); sv.execute(() -> { for (var q : sv.getPlayerList().getPlayers()) say("server sees %s health %.1f alive %s", q.getScoreboardName(), q.getHealth(), q.isAlive()); }); }); at(n + 580, Studio::quit); script.sort(Comparator.comparingInt(Step::tick)); });
        at(1500, Studio::quit);
    }
    private static void herd() { for (int i = 0; i < 14; i++) foe(i % 4 == 0 ? "skeleton" : i % 4 == 1 ? "husk" : "zombie", (i % 5 - 2) * (1.6 + i * .32), 9 + i * 3.4, "NoAI:1b,equipment:{head:{id:\"minecraft:iron_helmet\"}}"); }
    private static Rail ultRail(String m) {
        if (m.contains("front")) return s -> v(-14, 8 + s * .35, 24 + s * 2.2, 0, 16, 0, 68); if (m.contains("far")) return s -> v(-118, 30, -62, 0, 13, 34, 66); if (m.contains("behind")) return s -> v(1.6, 2.4, -6.5, 0, 2.6, 20, 80);
        if (m.contains("top")) return s -> v(-26, 46, -20, 0, 1, 22, 70); return s -> v(-34, 7, 14, 0, 4, 12, 75);
    }
    /** A level field of grass in the test world. */
    private static void field() { int x = (int) Math.floor(stage.x), y = (int) stage.y, z = (int) Math.floor(stage.z), r = 26; for (String c : new String[]{"%d %d %d %d %d %d minecraft:air".formatted(x - r, y, z - r, x + r, y + 7, z + r), "%d %d %d %d %d %d minecraft:dirt".formatted(x - r, y - 4, z - r, x + r, y - 2, z + r), "%d %d %d %d %d %d minecraft:grass_block".formatted(x - r, y - 1, z - r, x + r, y - 1, z + r)}) cmd("fill " + c); home(); }
    private static void duel() {
        ready(3, 10); at(20, () -> { mc().options.setCameraType(mode.contains("first") ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK); });
        at(12, Studio::field); at(40, () -> { for (int i = 0; i < 4; i++) foe("husk", (i - 1.5) * 1.1, 6 + i % 2 * 1.3, "NoAI:1b,Health:500f,attributes:[{id:\"minecraft:max_health\",base:500}]"); }); at(60, () -> film(mode + ".mp4", Integer.getInteger("lancer.fps", 60)));
        at(64, () -> go = true); at(86, () -> go = false); for (int i = 0; i < 74; i++) at(88 + i, () -> Client.holding(true)); at(170, () -> Client.use()); for (int i = 0; i < 82; i++) at(194 + i, () -> Client.holding(true)); at(282, () -> dash()); at(300, () -> { look(facing + 180, 0); }); at(306, () -> { go = true; sprint = true; }); at(330, () -> { go = false; sprint = false; }); at(334, () -> Client.press2()); at(341, () -> Client.press2()); at(349, () -> Client.press2()); at(372, Studio::quit);
    }
    private static void dash() { var c = mc().getConnection(); c.send(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(Wire.pack("dash"))); }
    private static void check() {
        Runnable state = () -> { var s = mc().getSingleplayerServer(); int[] k = Order.peek(s, mc().player.getUUID()); say("state level=%d xp=%d mp=%d aura=%d step=%d cast=%d pos=%s", k[0], k[1], k[2], k[3], k[4], k[5], mc().player.position()); };
        Runnable count = () -> { var s = mc().getSingleplayerServer(); s.execute(() -> { var l = s.overworld(); int n = 0; var b = new StringBuilder(); for (var e : l.getAllEntities()) if (e instanceof net.minecraft.world.entity.LivingEntity v && !(e instanceof net.minecraft.world.entity.player.Player) && v.isAlive() && "husk cow wolf".contains(e.getType().toShortString())) { n++; b.append(String.format(Locale.ROOT, " %s@%.0f:%.0f", e.getType().toShortString(), Math.sqrt(e.distanceToSqr(stage)), v.getHealth())); } say("alive %d%s", n, b); }); };
        ready(1, 10); at(24, () -> { cmd("kill @e[type=!minecraft:player]"); say("== knight: five cuts on one husk, no aura, no ultimate"); }); at(30, () -> foe("husk", 0, 1.9, "NoAI:1b,Health:300f,attributes:[{id:\"minecraft:max_health\",base:300}]")); at(40, count); for (int i = 0; i < 72; i++) at(44 + i, () -> Client.holding(true)); at(130, count); at(131, state); at(132, () -> Client.ult()); at(136, state);
        at(140, () -> { say("== parry: a husk with AI hits a guarding knight"); cmd("kill @e[type=!minecraft:player]"); cmd("effect clear @s"); }); at(150, () -> foe("husk", 0, 1.6, "Health:300f,attributes:[{id:\"minecraft:max_health\",base:300},{id:\"minecraft:movement_speed\",base:0.23}]")); at(200, () -> { say("unguarded so far: health %.1f", mc().player.getHealth()); cmd("kill @e[type=!minecraft:player]"); home(); }); at(206, () -> foe("husk", 0, 1.6, "NoAI:1b,Health:300f,attributes:[{id:\"minecraft:max_health\",base:300}]")); at(214, () -> Client.use()); at(218, () -> { say("guard up, struck now: health %.1f", mc().player.getHealth()); var sv = mc().getSingleplayerServer(); sv.execute(() -> { for (var e : sv.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.Mob h && e.getType().toShortString().equals("husk")) { h.doHurtTarget(sv.overworld(), sv.getPlayerList().getPlayers().get(0)); break; } }); }); at(228, () -> say("after the parry: health %.1f", mc().player.getHealth())); at(250, () -> say("health %.1f", mc().player.getHealth())); at(250, count); at(252, () -> cmd("kill @e[type=!minecraft:player]"));
        at(260, () -> { say("== level up by experience: 4 -> 5 replaces the sword"); cmd("lancer level 4"); home(); }); for (int i = 0; i < 26; i++) { int k = i; at(266 + i * 3, () -> { if (k % 2 == 0) foe("zombie", 0, 1.8, "NoAI:1b,Health:4f,attributes:[{id:\"minecraft:max_health\",base:140}]"); Client.holding(true); }); } at(350, state); at(351, () -> say("sword rank %d", Order.swordRank(mc().player.getMainHandItem())));
        at(360, () -> { say("== dash against a wall 6 blocks ahead"); cmd("kill @e[type=!minecraft:player]"); home(); double a = -Math.toRadians(facing), x = stage.x + Math.sin(a) * 6, z = stage.z + Math.cos(a) * 6; cmd(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:oak_planks", (int) Math.floor(x) - 3, (int) stage.y, (int) Math.floor(z) - 3, (int) Math.floor(x) + 3, (int) stage.y + 4, (int) Math.floor(z) + 3)); }); at(380, state); at(381, Studio::dash); at(395, state);
        at(396, () -> { double a = -Math.toRadians(facing), x = stage.x + Math.sin(a) * 6, z = stage.z + Math.cos(a) * 6; cmd(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:air", (int) Math.floor(x) - 3, (int) stage.y, (int) Math.floor(z) - 3, (int) Math.floor(x) + 3, (int) stage.y + 4, (int) Math.floor(z) + 3)); home(); cmd("lancer level 10"); say("== ultimate: enemies ahead 10..58 and 70, one behind, a cow and a tame wolf ahead"); });
        at(420, () -> { cmd("effect give @s minecraft:resistance infinite 4 true"); for (int d : new int[]{10, 25, 40, 55, 70}) foe("husk", 0, d, "NoAI:1b,NoGravity:1b"); foe("husk", 0, -8, "NoAI:1b"); foe("husk", 14, 12, "NoAI:1b,NoGravity:1b"); foe("cow", 3, 9, "NoAI:1b,NoGravity:1b"); foe("wolf", -3, 9, "NoAI:1b,NoGravity:1b,Owner:[I;1,2,3,4]"); }); at(436, count); at(440, () -> Client.ult()); at(640, count); at(655, count); at(672, count); at(700, () -> Client.ult()); at(704, state); at(745, state); at(750, () -> Client.ult()); at(760, state); at(775, () -> { say("== control returned: walk one second"); go = true; }); at(795, () -> { go = false; state.run(); });
        at(800, () -> { say("== cancel by command"); cmd("lancer test"); }); at(840, () -> cmd("lancer cancel")); at(850, state); at(860, () -> { say("== death during the cast"); cmd("lancer test"); }); at(900, () -> cmd("kill @s")); at(925, () -> { mc().player.respawn(); }); at(960, state); at(965, () -> { go = true; }); at(980, () -> { go = false; state.run(); }); at(990, Studio::quit);
    }

    private static double probed = -9; private static boolean probing;
    /** Counts pixels that are not finite or absurdly bright after a pass. Runs only with -Dlancer.probe=true. */
    static void probe(String pass, int fb, int w, int h) {
        if (!on || !Boolean.getBoolean("lancer.probe") || Client.focus() == null) return; if (pass.equals("world")) { probing = Client.now - probed > .25; if (probing) probed = Client.now; } if (!probing) return;
        int o = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), pk = glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING); glBindBuffer(GL_PIXEL_PACK_BUFFER, 0); glBindFramebuffer(GL_READ_FRAMEBUFFER, fb); var b = MemoryUtil.memAllocFloat(w * h * 3); glReadPixels(0, 0, w, h, GL_RGB, GL_FLOAT, b); int bad = 0, hot = 0, at = -1; float top = 0; double white = 0;
        for (int i = 0; i < w * h; i++) { float r = b.get(i * 3), g = b.get(i * 3 + 1), c = b.get(i * 3 + 2), m = Math.max(r, Math.max(g, c)); if (!Float.isFinite(r + g + c)) { bad++; if (at < 0) at = i; } else { top = Math.max(top, m); if (m > 60) { hot++; if (hot == 1) say("first hot pixel %d,%d = %.1f %.1f %.1f", i % w, i / w, r, g, c); } if (Math.min(r, Math.min(g, c)) > .92f) white++; } }
        MemoryUtil.memFree(b); glBindFramebuffer(GL_READ_FRAMEBUFFER, o); glBindBuffer(GL_PIXEL_PACK_BUFFER, pk); if (bad > 0 || hot > 0 || pass.equals("energies")) say("probe t=%.2f %-9s bad=%d first=(%d,%d) hot=%d max=%.1f white=%.1f%%", Client.focus().time, pass, bad, at < 0 ? -1 : at % w, at < 0 ? -1 : at / w, hot, top, 100 * white / (w * h));
    }

    // --- pictures, films, numbers -------------------------------------------------------------------------------------
    private static String want; private static float[] marks; private static int mark; private static boolean rapid; private static String rapidName; private static int rapidN; private static double rapidAt;
    private static float[] times(String s) { String[] a = s.split(","); float[] f = new float[a.length]; for (int i = 0; i < a.length; i++) f[i] = Float.parseFloat(a[i]); return f; }
    private static void still(String n) { want = n; }
    static void began(Client.Cast c) { if (on) say("cast %d at %s", c.id, c.origin); }
    static void ended(Client.Cast c, String why) { if (on) say("cast over: %s, player %s, film offset %.3f", why, mc().player == null ? "-" : mc().player.position(), c.sync - filmFrom); }
    private static int fbo, W, H; private static ByteBuffer px;
    private static byte[] read(GameRenderer r) {
        var t = r.mainRenderTarget(); W = t.width; H = t.height; if (fbo == 0) fbo = glGenFramebuffers(); if (px == null || px.capacity() != W * H * 4) { if (px != null) MemoryUtil.memFree(px); px = MemoryUtil.memAlloc(W * H * 4); }
        int o = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), pack = glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING), al = glGetInteger(GL_PACK_ALIGNMENT), rl = glGetInteger(GL_PACK_ROW_LENGTH); glBindBuffer(GL_PIXEL_PACK_BUFFER, 0); glPixelStorei(GL_PACK_ALIGNMENT, 4); glPixelStorei(GL_PACK_ROW_LENGTH, 0); glBindFramebuffer(GL_READ_FRAMEBUFFER, fbo); glFramebufferTexture2D(GL_READ_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, ((GlTexture) t.getColorTexture()).glId(), 0); px.clear(); glReadPixels(0, 0, W, H, GL_RGBA, GL_UNSIGNED_BYTE, px);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, o); glBindBuffer(GL_PIXEL_PACK_BUFFER, pack); glPixelStorei(GL_PACK_ALIGNMENT, al); glPixelStorei(GL_PACK_ROW_LENGTH, rl); byte[] b = new byte[W * H * 4]; px.get(b); return b;
    }
    private static void save(GameRenderer r, String name) {
        byte[] b = read(r); int w = W, h = H; new Thread(() -> { try { var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); int[] row = new int[w]; for (int y = 0; y < h; y++) { for (int x = 0; x < w; x++) { int i = ((h - 1 - y) * w + x) * 4; row[x] = (b[i] & 255) << 16 | (b[i + 1] & 255) << 8 | b[i + 2] & 255; } img.setRGB(0, y, w, 1, row, 0, w); } Files.createDirectories(Path.of("shots")); ImageIO.write(img, "jpg", new File("shots/" + name + ".jpg")); } catch (Exception e) { e.printStackTrace(); } }).start();
    }
    private record Shot(byte[] b, int times) {}
    private static final int[] ring = new int[4], due = new int[4]; private static int head; private static java.util.concurrent.ConcurrentLinkedQueue<byte[]> pool = new java.util.concurrent.ConcurrentLinkedQueue<>();
    /** Starts copying the picture into a buffer on the graphics card; it is fetched a few frames later, so the game never waits for it. */
    private static void ask(GameRenderer r, int k) {
        var t = r.mainRenderTarget(); if (fbo == 0) fbo = glGenFramebuffers(); int i = head++ % ring.length, o = glGetInteger(GL_READ_FRAMEBUFFER_BINDING), pack = glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING), al = glGetInteger(GL_PACK_ALIGNMENT), rl = glGetInteger(GL_PACK_ROW_LENGTH);
        if (ring[i] == 0) { ring[i] = glGenBuffers(); glBindBuffer(GL_PIXEL_PACK_BUFFER, ring[i]); glBufferData(GL_PIXEL_PACK_BUFFER, (long) W * H * 4, GL_STREAM_READ); due[i] = -1; } else glBindBuffer(GL_PIXEL_PACK_BUFFER, ring[i]);
        fetch(i); glPixelStorei(GL_PACK_ALIGNMENT, 4); glPixelStorei(GL_PACK_ROW_LENGTH, 0); glBindFramebuffer(GL_READ_FRAMEBUFFER, fbo); glFramebufferTexture2D(GL_READ_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, ((GlTexture) t.getColorTexture()).glId(), 0); glReadPixels(0, 0, W, H, GL_RGBA, GL_UNSIGNED_BYTE, 0L); due[i] = k;
        glBindFramebuffer(GL_READ_FRAMEBUFFER, o); glBindBuffer(GL_PIXEL_PACK_BUFFER, pack); glPixelStorei(GL_PACK_ALIGNMENT, al); glPixelStorei(GL_PACK_ROW_LENGTH, rl);
    }
    private static void fetch(int i) {
        if (due[i] < 0) return; byte[] b = pool.poll(); if (b == null) b = new byte[W * H * 4]; var m = glMapBufferRange(GL_PIXEL_PACK_BUFFER, 0, b.length, GL_MAP_READ_BIT); if (m != null) { m.get(b); glUnmapBuffer(GL_PIXEL_PACK_BUFFER); }
        int n = due[i] - filmed; late += n - 1; filmed = due[i]; due[i] = -1; try { queue.put(new Shot(b, n)); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
    private static ArrayBlockingQueue<Shot> queue; private static Process enc; private static Thread writer; private static double filmFrom; private static int asked, filmed, late, rate; private static String filmName;
    private static void film(String name, int fps) { filmName = name; rate = fps; filmed = -1; }
    private static void startFilm() throws java.io.IOException {
        Files.createDirectories(Path.of("films")); enc = new ProcessBuilder(System.getProperty("lancer.ffmpeg"), "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", W + "x" + H, "-r", "" + rate, "-i", "-", "-vf", "vflip", "-sws_flags", "fast_bilinear", "-c:v", "libx264", "-preset", "ultrafast", "-crf", "12", "-pix_fmt", "yuv420p", "films/" + filmName).redirectErrorStream(true).redirectOutput(new File("films/" + filmName + ".log")).start();
        queue = new ArrayBlockingQueue<>(48); writer = new Thread(() -> { try (OutputStream o = enc.getOutputStream()) { for (Shot q = queue.take(); q.times > 0; q = queue.take()) { for (int i = 0; i < q.times; i++) o.write(q.b); pool.add(q.b); } } catch (Exception e) { e.printStackTrace(); try { while (queue.take().times > 0) { } } catch (InterruptedException x) { } } }); writer.start(); filmFrom = Client.now; say("film %s %dx%d@%d starts, cast time %.3f", filmName, W, H, rate, Client.focus() == null ? -1 : Client.focus().time);
    }
    private static void stopFilm() { if (queue == null) { filmName = null; return; } try { int o = glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING); for (int i = 0; i < ring.length; i++) { int q = head++ % ring.length; if (ring[q] != 0) { glBindBuffer(GL_PIXEL_PACK_BUFFER, ring[q]); fetch(q); } } glBindBuffer(GL_PIXEL_PACK_BUFFER, o); queue.put(new Shot(null, 0)); writer.join(60000); enc.waitFor(); say("film %s frames %d repeated %d", filmName, filmed + 1, late); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } queue = null; filmName = null; }
    private static double[] ms = new double[60000]; private static int n; private static long last; private static String bench;
    private static void begin(String s) { bench = s; n = 0; last = 0; }
    private static void end() { double[] s = Arrays.copyOf(ms, n); double sum = Arrays.stream(s).sum(); Arrays.sort(s); say("bench %s frames=%d avg_fps=%.1f p95_ms=%.2f p99_ms=%.2f", bench, n, n * 1000 / sum, s[(int) (n * .95)], s[(int) (n * .99)]); bench = null; }
    static void shot(GameRenderer r) {
        if (!on) return; long now = System.nanoTime(); if (bench != null) { if (last != 0 && n < ms.length) ms[n++] = (now - last) * 1e-6; last = now; }
        if (want != null) { save(r, want); want = null; } var c = Client.focus();
        if (marks != null && c != null && mark < marks.length && c.time >= marks[mark]) { save(r, mode + "_%05d".formatted(Math.round(c.time * 1000))); while (mark < marks.length && c.time >= marks[mark]) mark++; }
        if (rapid && Client.now - rapidAt > .05) { rapidAt = Client.now; var b = Client.self(); save(r, rapidName + "_%03d_s%d_%03d".formatted(rapidN++, b == null || b.act == null ? 0 : b.act.step, b == null ? 0 : Math.round(b.time(Client.now) * 1000))); }
        if (filmName != null) try {
            if (queue == null) { W = r.mainRenderTarget().width; H = r.mainRenderTarget().height; startFilm(); asked = 0; ask(r, 0); return; }
            int k = (int) ((Client.now - filmFrom) * rate); if (k <= asked) return; asked = k; ask(r, k);
        } catch (Exception e) { e.printStackTrace(); filmName = null; }
    }
}
