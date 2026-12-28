package lancer;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Unit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Everything that matters is decided here, on the server thread: rank, MP, cooldowns, hits, casts. */
public final class Order {
    private Order() {}
    static { Rig.load(); }
    private static final String KEY = "redsun_lance";
    private static final Map<MinecraftServer, State> STATES = Collections.synchronizedMap(new WeakHashMap<>());

    // --- settings ---------------------------------------------------------------------------------
    static final class Config {
        static final String TEMPLATE = """
            # AETHERFALL : SWORD MASTER  /  Minecraft Java 26.2  /  서버 설정
            # 기본 공격력 (단계별)
            damageKnight=8
            damageExpert=11
            damageMaster=15
            # 레벨당 추가 피해 (0.03 = 3%)
            damagePerLevel=0.03
            auraDamage=1.4
            waveDamage=0.45
            dashDamage=1.6
            ultimateDamage=120
            bossMultiplier=1.5
            ultimateRange=100
            ultimateCooldownSeconds=150
            dashCooldownSeconds=4
            ultimateMana=60
            dashMana=15
            auraSeconds=20
            # 시전 중 피해 무시
            ultimateProtected=true
            # 다른 플레이어 공격 허용 (월드 PvP 규칙도 함께 적용)
            pvp=false
            # 천룡멸세, 창기, 축지용보가 평화로운 생물도 베는지
            harmPassive=false
            announce=true
            """;
        final double[] base = new double[4];
        double perLevel, aura, wave, dash, ult, boss, range;
        int ultCooldown, dashCooldown, ultMana, dashMana, auraTicks;
        boolean guarded, pvp, passive, announce;

        static Config read(Path file) throws IOException {
            if (Files.notExists(file)) { Files.createDirectories(file.getParent()); Files.writeString(file, TEMPLATE); }
            var p = new Properties(); var d = new Properties(); d.load(new java.io.StringReader(TEMPLATE));
            try (var r = Files.newBufferedReader(file)) { p.load(r); }
            var c = new Config();
            c.base[1] = num(p, d, "damageKnight", 0, 1000); c.base[2] = num(p, d, "damageExpert", 0, 1000); c.base[3] = num(p, d, "damageMaster", 0, 1000);
            c.perLevel = num(p, d, "damagePerLevel", 0, 1); c.aura = num(p, d, "auraDamage", 1, 10); c.wave = num(p, d, "waveDamage", 0, 10); c.dash = num(p, d, "dashDamage", 0, 10);
            c.ult = num(p, d, "ultimateDamage", 0, 10000); c.boss = num(p, d, "bossMultiplier", 0, 20); c.range = num(p, d, "ultimateRange", 1, 100);
            c.ultCooldown = (int) (20 * num(p, d, "ultimateCooldownSeconds", 0, 86400)); c.dashCooldown = (int) (20 * num(p, d, "dashCooldownSeconds", 0, 3600));
            c.ultMana = (int) num(p, d, "ultimateMana", 0, 1000); c.dashMana = (int) num(p, d, "dashMana", 0, 1000); c.auraTicks = (int) (20 * num(p, d, "auraSeconds", 1, 600));
            c.guarded = flag(p, d, "ultimateProtected"); c.pvp = flag(p, d, "pvp"); c.passive = flag(p, d, "harmPassive"); c.announce = flag(p, d, "announce");
            return c;
        }
        private static double num(Properties p, Properties d, String k, double lo, double hi) {
            String s = p.getProperty(k, d.getProperty(k)).strip();
            try { double v = Double.parseDouble(s); if (v >= lo && v <= hi) return v; } catch (NumberFormatException ignored) { }
            throw new IllegalArgumentException(k + "=" + s);
        }
        private static boolean flag(Properties p, Properties d, String k) {
            return switch (p.getProperty(k, d.getProperty(k)).strip().toLowerCase(Locale.ROOT)) { case "true" -> true; case "false" -> false; default -> throw new IllegalArgumentException(k); };
        }
    }

    // --- state ------------------------------------------------------------------------------------
    private static final class State {
        final MinecraftServer server;
        final Path save, settings;
        final Map<UUID, Knight> knights = new HashMap<>();
        final Set<UUID> greeted = new HashSet<>();
        Config cfg;
        long time;
        boolean dirty;
        State(MinecraftServer s) {
            server = s; settings = s.getServerDirectory().resolve("config/lancer-server.properties"); save = s.getWorldPath(LevelResource.ROOT).resolve("lancer.properties");
            String e = reload(); if (e != null) { log("설정 오류, 기본값 사용: %s", e); cfg = defaults(); }
            var p = new Properties();
            if (Files.exists(save)) try (var r = Files.newBufferedReader(save)) {
                p.load(r);
                for (String k : p.stringPropertyNames()) { String[] a = p.getProperty(k).split(","); var kn = new Knight(UUID.fromString(k)); kn.level = Math.clamp(Integer.parseInt(a[0]), 1, 100); kn.xp = Math.max(0, Integer.parseInt(a[1])); kn.member = a[2].equals("1"); kn.mp = Art.mana(kn.level); knights.put(kn.id, kn); }
            } catch (IOException | RuntimeException x) { log("저장 파일을 읽지 못했습니다: %s", x); }
        }
        static Config defaults() { try { var f = Files.createTempFile("sm", ".properties"); Files.writeString(f, Config.TEMPLATE); var c = Config.read(f); Files.delete(f); return c; } catch (IOException e) { throw new IllegalStateException(e); } }
        String reload() { try { cfg = Config.read(settings); return null; } catch (IOException | IllegalArgumentException e) { return e.getMessage(); } }
        void write() {
            dirty = false; var b = new StringBuilder("# uuid=level,xp,member\n");
            for (var k : knights.values()) b.append(k.id).append('=').append(k.level).append(',').append(k.xp).append(',').append(k.member ? 1 : 0).append('\n');
            try { var tmp = save.resolveSibling(save.getFileName() + ".tmp"); Files.writeString(tmp, b); Files.move(tmp, save, StandardCopyOption.REPLACE_EXISTING); }
            catch (IOException e) { log("저장 실패: %s", e); }
        }
    }
    private static final class Knight {
        final UUID id;
        boolean member, wielding;
        int level = 1, xp;
        double mp = 110;
        int aura;                              // ticks left
        int veins,chainDash,art,ageArt,duration; long charge=-1,chainUntil,dodgeUntil;
        Vec3 from,to; ServerLevel zone; double height,strength,scale;
        boolean boosted; float facing;
        
        int technique; final long[] ready = new long[3];
        long dashReady, ultReady, guardReady;
        int step, age, combo, chainLeft, seed; // attack in progress
        final Set<Integer> struck = new HashSet<>();
        final Vector3f lastHilt = new Vector3f(), lastTip = new Vector3f();
        boolean waved, counter;
        int queued;
        Dash dash;
        Cast cast;
        ServerPlayer body;
        final Rig.Pose pose = new Rig.Pose();
        final Matrix4f[] bones = Rig.matrices();
        Knight(UUID id) { this.id = id; }
        int rank() { return Art.rank(level); }
        boolean busy() { return cast != null || dash != null || art!=0 || charge>=0; }
    }
    private static final class Dash { String steps; Vec3 from, to; int age; final Set<Integer> struck = new HashSet<>(); }
    private static final class Cast {
        final int id = (int) (System.nanoTime() & 0x7fffff); int age; Vec3 origin; float yaw; int seed; boolean test; int hits, moved; ResourceKey<Level> world; final Set<Integer> struck = new HashSet<>();
        long nanos, started; double worst;
    }

    static void log(String f, Object... a) { System.out.println("[Lancer] " + String.format(Locale.ROOT, f, a)); }
    private static State state(MinecraftServer s) { return STATES.computeIfAbsent(s, State::new); }
    private static Knight knight(State s, ServerPlayer p) { return s.knights.computeIfAbsent(p.getUUID(), Knight::new); }

    // --- the sword as an item: a vanilla sword with marks, so a world survives removing the mod ------
    static int swordRank(ItemStack s) {
        CustomData d = s.isEmpty() ? null : s.get(DataComponents.CUSTOM_DATA);
        return d == null ? 0 : d.copyTag().getIntOr(KEY, 0);
    }
    static ItemStack forge(int rank) {
        var s = new ItemStack(rank == 1 ? Items.IRON_SWORD : rank == 2 ? Items.DIAMOND_SWORD : Items.NETHERITE_SWORD); dress(s, rank); return s;
    }
    private static Component line(String text, int color) { return Component.literal(text).withStyle(x -> x.withItalic(false).withColor(color)); }
    private static void dress(ItemStack s, int rank) {
        var tag = new CompoundTag(); tag.putInt(KEY, rank); CustomData.set(DataComponents.CUSTOM_DATA, s, tag);
        s.set(DataComponents.CUSTOM_NAME, line(Art.SWORD[rank], rank == 1 ? 0xDCE3EA : rank == 2 ? 0x4FB4FF : 0x75E8FF)); s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("lancer", "sword_" + rank)); s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        var lore = new ArrayList<Component>(); lore.add(line("좌클릭  제국 창술 5연격", 0x9FB4C8));
        lore.add(line(rank == 1 ? "우클릭  받아치기" : "우클릭  뇌룡빙의", 0x9FB4C8));
        if (rank >= 2) lore.add(line("Shift + 우클릭  축지용보", 0x9FB4C8));
        if (rank >= 4) lore.add(line("R  뇌룡빙의 · 천룡멸세", 0x75E8FF));
        s.set(DataComponents.LORE, new ItemLore(lore));
    }
    private static void promote(ServerPlayer p, int rank) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) { int r = swordRank(inv.getItem(i)); if (r > 0 && r != rank) inv.setItem(i, forge(rank)); }
    }

    // --- commands ---------------------------------------------------------------------------------
    public static void register(Commands commands) {
        commands.getDispatcher().register(Commands.literal("arsenal")
            .then(Commands.literal("join").executes(c -> {
                var src=c.getSource();
                if(player(src)==null)return 0;
                int a=join(src), b=swordmaster.Order.join(src);
                ok(src,"검과 창을 바꿔 들면 직업이 전환됩니다. B 키로 스킬을 확인하세요.");
                return a+b;
            })));
        commands.getDispatcher().register(Commands.literal("lancer")
            .then(Commands.literal("join").executes(c -> join(c.getSource())))
            .then(Commands.literal("leave").executes(c -> leave(c.getSource())))
            .then(Commands.literal("status").executes(c -> status(c.getSource())))
            .then(Commands.literal("cancel").executes(c -> { var p = player(c.getSource()); if (p == null) return 0; var s = state(p.level().getServer()); var k = knight(s, p); if (k.cast == null) return no(c.getSource(), "시전 중이 아닙니다."); end(s, k, p, "cancel"); return 1; }))
            .then(Commands.literal("test").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> { var p = player(c.getSource()); if (p == null) return 0; String e = ultimate(state(p.level().getServer()), p, true); return e == null ? 1 : no(c.getSource(), e); }))
            .then(Commands.literal("level").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("value", IntegerArgumentType.integer(1, 100)).executes(c -> setLevel(c.getSource(), IntegerArgumentType.getInteger(c, "value")))))
            .then(Commands.literal("reload").requires(Commands.hasPermission(Commands.LEVEL_ADMINS)).executes(c -> { String e = state(c.getSource().getServer()).reload(); if (e != null) return no(c.getSource(), "설정 오류: " + e); ok(c.getSource(), "설정을 다시 읽었습니다."); return 1; })));
    }
    private static ServerPlayer player(CommandSourceStack s) { var p = s.getPlayer(); if (p == null) no(s, "플레이어로 실행하세요."); return p; }
    private static int no(CommandSourceStack s, String m) { s.sendFailure(Component.literal("[창신] " + m)); return 0; }
    private static void ok(CommandSourceStack s, String m) { s.sendSuccess(() -> Component.literal("[창신] " + m), false); }
    public static int join(CommandSourceStack src) {
        var p = player(src); if (p == null) return 0;
        var s = state(src.getServer()); var k = knight(s, p); k.member = true; s.write();
        boolean has = false; var inv = p.getInventory(); for (int i = 0; i < inv.getContainerSize(); i++) has |= swordRank(inv.getItem(i)) > 0;
        if (!has && !inv.add(forge(k.rank()))) p.drop(forge(k.rank()), false);
        promote(p, k.rank()); ok(src, Art.TITLE[k.rank()] + "의 길에 들어섰습니다. 창을 손에 들면 시작됩니다."); me(s, k, p); return 1;
    }
    private static int leave(CommandSourceStack src) {
        var p = player(src); if (p == null) return 0;
        var s = state(src.getServer()); var k = knight(s, p); if (k.cast != null) end(s, k, p, "leave"); k.art=0;k.charge=-1;k.zone=null;k.member = false; k.aura = 0; k.step = 0; k.dash = null; s.write(); ok(src, "창을 내려놓았습니다. 레벨은 보관됩니다."); me(s, k, p); look(k, p); return 1;
    }
    private static int status(CommandSourceStack src) {
        var p = player(src); if (p == null) return 0;
        var s = state(src.getServer()); var k = knight(s, p); if (!k.member) return no(src, "/lancer join 으로 직업을 선택하세요.");
        ok(src, String.format(Locale.ROOT, "%s Lv.%d  XP %d/%d  MP %.0f/%d  천룡멸세 %d초  축지용보 %d초", Art.TITLE[k.rank()], k.level, k.xp, Art.need(k.level), k.mp, Art.mana(k.level), Math.max(0, (k.ultReady - s.time + 19) / 20), Math.max(0, (k.dashReady - s.time + 19) / 20))); return 1;
    }
    private static int setLevel(CommandSourceStack src, int v) {
        var p = player(src); if (p == null) return 0;
        var s = state(src.getServer()); var k = knight(s, p); int old = k.rank(); k.level = v; k.xp = 0; k.mp = Art.mana(v); s.write(); promote(p, k.rank()); if (k.rank() != old) Wire.to(p, "n", k.rank(), v); me(s, k, p); look(k, p); ok(src, Art.TITLE[k.rank()] + " Lv." + v); return 1;
    }

    // --- requests ---------------------------------------------------------------------------------
    /** Runs on a network thread. */
    public static void inbound(ServerGamePacketListenerImpl from, ServerboundCustomPayloadPacket packet) {
        String[] a = Wire.open(packet.payload()); if (a == null) return;
        ServerPlayer p = from.player; MinecraftServer server = p.level().getServer();
        server.execute(() -> {
            if (p.isRemoved() || server.getPlayerList().getPlayer(p.getUUID()) != p) return;
            var s = state(server); var k = knight(s, p); if (!k.member || !able(p)) return;
            switch (a[0]) {
                case "atk" -> { if (wields(p) && !k.busy()) { if (k.step == 0 || k.age * .05f >= Art.CUTS[k.step].chain() - .06f) swing(s, k, p); else k.queued = 6; } }
                case "aura" -> aura(s, k, p);
                case "draw" -> {if(!k.busy() && wields(p)&& k.step==0 && k.rank()>=2 && s.time>=k.ready[1]){k.charge=s.time;me(s,k,p);}}
                case "drop" -> k.charge=-1;
                case "fan" -> {if(k.charge>=0){long held=s.time-k.charge;k.charge=-1;skill(s,k,p,1,Math.min(1,held/40.));}}
                case "cross","orbit" -> skill(s,k,p,a[0].equals("cross")?0:2,1);
                case "dash" -> dash(s, k, p);
                case "ult" -> { String e = ultimate(s, p, false); if (e != null) p.sendSystemMessage(Component.literal(e), true); }
                default -> { }
            }
        });
    }
    private static boolean able(ServerPlayer p) { return p.isAlive() && !p.isSpectator() && !p.isSleeping(); }
    private static boolean wields(ServerPlayer p) { return swordRank(p.getMainHandItem()) > 0; }

    private static void swing(State s, Knight k, ServerPlayer p) {
        if (k.dash != null) return;
        k.combo = k.combo >= 5 ? 1 : k.combo + 1; start(k, p, k.combo, false);
    }
    private static void start(Knight k, ServerPlayer p, int step, boolean counter) {
        start(k,p,step,counter,0);
    }
    private static void start(Knight k, ServerPlayer p,int step,boolean counter,int skill){
        k.technique=skill; k.step = step; k.age = 0; k.queued = 0; k.struck.clear(); k.waved = false; k.counter = counter; k.seed = p.getRandom().nextInt(1 << 20); k.chainLeft = 0;
        Rig.blade(Rig.clips.get(Art.motion(step,k.technique)), Math.max(0, Art.CUTS[step].from()), p.getXRot(), Art.REACH, k.pose, k.bones, k.lastHilt, k.lastTip); Wire.around(p, 160, "a", k.id, step, k.seed,k.technique);
    }
    private static void aura(State s, Knight k, ServerPlayer p) {
        if (!wields(p) || k.busy()) return;
        if (k.rank() < 2) { if (s.time < k.guardReady) return; k.guardReady = s.time + 50; me(s,k,p); k.combo = 0; start(k, p, Art.GUARD, false); return; }
        if (k.aura > 0) { k.aura = 0; look(k, p); me(s, k, p); return; }
        if (k.mp < 10) { p.sendSystemMessage(Component.literal("MP가 부족합니다."), true); return; }
        k.aura = s.cfg.auraTicks; k.combo = 0; start(k, p, Art.GUARD, false); look(k, p); me(s, k, p);
    }
    private static void dash(State s, Knight k, ServerPlayer p) {
        if (!wields(p) || k.busy() || k.rank() < 2 || s.time < k.dashReady || p.isPassenger() || p.isFallFlying()) return;
        if (k.mp < s.cfg.dashMana) { p.sendSystemMessage(Component.literal("MP가 부족합니다."), true); return; }
        Vec3 dir = Vec3.directionFromRotation(0, p.getYRot()), at = p.position(); double gone = 0;
        var heights=new StringBuilder();
        while (gone < Art.DASH_DISTANCE) {                    // walk the body forward, a closed door or a wall ends it
            Vec3 next = at.add(dir.scale(.25)); AABB box = p.getDimensions(p.getPose()).makeBoundingBox(next).deflate(.01);
            if (!p.level().hasChunkAt(net.minecraft.core.BlockPos.containing(next))) break;
            if (!p.level().noBlockCollision(p, box)) {
                double up = 0; for (double h : new double[]{.5, .6, 1.0}) if (p.level().noBlockCollision(p, box.move(0, h, 0)) && p.level().noBlockCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(at.add(0, h, 0)).deflate(.01))) { up = h; break; }
                if (up == 0) break; next = next.add(0, up, 0);
            } else for (int i = 0; i < 4 && p.onGround(); i++) { if (!p.level().noBlockCollision(p, box.move(0, -.25 * (i + 1), 0))) { next = next.add(0, -.25 * i, 0); break; } }
            if(!p.level().getWorldBorder().isWithinBounds(net.minecraft.core.BlockPos.containing(next)))break;
            heights.append((char)('a'+Math.round((next.y-at.y)*10)));at=next;gone+=.25;
        }
        if (gone < 1) return;
        k.mp -= s.cfg.dashMana; if(s.time>=k.chainUntil)k.chainDash=0;
        k.chainDash++;k.chainUntil=s.time+30;k.dodgeUntil=s.time+5;
        boolean threat=false;
        for(Entity e:p.level().getEntities(p,p.getBoundingBox().inflate(3.8)))if(e instanceof Mob mob&&mob.getTarget()==p&&mob.swinging){threat=true;break;}
        if(threat){k.veins=Math.min(5,k.veins+1);k.dodgeUntil=0;}
        k.dashReady=s.time+(k.chainDash>=3?s.cfg.dashCooldown:Art.DASH_TICKS);
        if(k.chainDash>=3)k.chainDash=0; k.step = 0; k.combo = 0; k.dash = new Dash(); k.dash.from = p.position(); k.dash.to = at; k.dash.steps=heights.toString(); p.resetFallDistance();
        Wire.around(p, 160, "d", k.id, k.dash.from.x, k.dash.from.y, k.dash.from.z, at.x, at.y, at.z, p.getRandom().nextInt(1 << 20),k.dash.steps); me(s, k, p);
    }
    private static String ultimate(State s, ServerPlayer p, boolean test) {
        var k = knight(s, p);
        if (!k.member) return "/lancer join 으로 직업을 선택하세요.";
        if (!test && k.level < 20) return "창신(Lv.20)부터 천룡멸세을 쓸 수 있습니다.";
        if (!wields(p)) return "창을 손에 들어야 합니다.";
        if (k.busy()) return "이미 기술을 쓰는 중입니다.";
        if (!test && s.time < k.ultReady) return "천룡멸세 재사용까지 " + (k.ultReady - s.time + 19) / 20 + "초";
        if (!test && k.mp < s.cfg.ultMana) return "MP가 부족합니다.";
        if (!p.onGround() || p.isInWater() || p.isPassenger() || p.isFallFlying()) return "지면에 서 있어야 합니다.";
        var c = new Cast(); c.origin = p.position(); c.yaw = p.getYRot(); c.seed = p.getRandom().nextInt(1 << 20); c.test = test; c.world = p.level().dimension(); c.started = System.nanoTime(); k.cast = c; k.step = 0; k.combo = 0; k.aura = 0;
        if (!test) { k.ultReady = s.time + s.cfg.ultCooldown; k.mp -= s.cfg.ultMana; }
        root(p, true); sync(k, p); look(k, p); me(s, k, p); log("event=cast id=%d test=%b", c.id, test); return null;
    }
    private static final Identifier ROOTED = Identifier.fromNamespaceAndPath("lancer", "rooted"), PLATE = Identifier.fromNamespaceAndPath("lancer", "plate");
    private static void root(ServerPlayer p, boolean on) {
        for (var a : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) { var i = p.getAttribute(a); if (i == null) continue; i.removeModifier(ROOTED); if (on) i.addTransientModifier(new AttributeModifier(ROOTED, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)); }
        var kb = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE); if (kb != null) { kb.removeModifier(ROOTED); if (on) kb.addTransientModifier(new AttributeModifier(ROOTED, 1, AttributeModifier.Operation.ADD_VALUE)); }
    }
    private static void sync(Knight k, ServerPlayer p) { var c = k.cast; Wire.around(p, 352, "u", k.id, c.id, c.age, c.origin.x, c.origin.y, c.origin.z, c.yaw, c.seed, c.test); }
    private static void end(State s, Knight k, ServerPlayer p, String why) {
        var c = k.cast; if (c == null) return; k.cast = null;
        if (p != null) { root(p, false); Wire.around(p, 512, "x", k.id, c.id, why); me(s, k, p); }
        double real = (System.nanoTime() - c.started) * 1e-9; log("event=end id=%d reason=%s age=%d hits=%d real=%.2fs tps=%.2f work_avg_us=%.1f work_max_us=%.1f", c.id, why, c.age, c.hits, real, c.age / Math.max(real, .05), c.nanos / 1000.0 / Math.max(1, c.age), c.worst / 1000);
    }
    private static void look(Knight k, ServerPlayer p) { Wire.around(p, 352, "p", k.id, k.rank(), k.level, (k.member && k.wielding ? 1 : 0) | (k.aura > 0 ? 2 : 0)); }
    private static void me(State s, Knight k, ServerPlayer p) { Wire.to(p, "me", k.member ? k.rank() : 0, k.level, k.xp, Art.need(k.level), (int) k.mp, Art.mana(k.level), k.aura, Math.max(0, k.dashReady - s.time), Math.max(0, k.ultReady - s.time),Math.max(0,k.ready[0]-s.time),Math.max(0,k.ready[1]-s.time),Math.max(0,k.ready[2]-s.time),s.cfg.dashMana,s.cfg.ultMana,s.cfg.dashCooldown,s.cfg.ultCooldown,s.cfg.auraTicks,Math.max(0,k.guardReady-s.time),k.veins,k.charge<0?0:1+s.time-k.charge,s.time<k.chainUntil?k.chainDash:0); }

    // --- every tick -------------------------------------------------------------------------------
    public static void tick(MinecraftServer server) {
        if (server.getPlayerList().getPlayers().isEmpty() && !STATES.containsKey(server)) return;
        var s = state(server); if (!server.tickRateManager().runsNormally() || server.isPaused()) return;
        s.time++;
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            var k = knight(s, p);
            if (k.body != p) { k.art=0;k.charge=-1;k.zone=null;k.veins=0;k.chainDash=0; k.body = p; k.step = 0; k.dash = null; if (k.cast != null) end(s, k, p, "body"); root(p, false); }
            if (!k.member) { if (s.cfg.announce && p.tickCount > 60 && s.greeted.add(k.id)) p.sendSystemMessage(Component.literal("[창신] ").withStyle(x -> x.withColor(0x4FB4FF)).append(Component.literal("창의 길을 걷겠습니까?  ").withStyle(x -> x.withColor(0xDCE3EA))).append(Component.literal("[창술사로 시작하기]").withStyle(x -> x.withColor(0x75E8FF).withUnderlined(true).withClickEvent(new ClickEvent.RunCommand("/lancer join"))))); continue; }
            try { one(s, k, p); } catch (RuntimeException e) { e.printStackTrace(); if (k.cast != null) end(s, k, p, "error"); k.step = 0; k.dash = null; }
        }
        for (var k : s.knights.values()) if (k.body != null && k.body.isRemoved() && server.getPlayerList().getPlayer(k.id) == null) { if (k.cast != null) end(s, k, null, "left"); k.body = null; k.aura = 0; s.dirty = true; }
        if (s.dirty && s.time % 200 == 0) s.write();
    }
    private static void one(State s, Knight k, ServerPlayer p) {
        boolean w = wields(p) && able(p);
        if (w != k.wielding) {
            k.wielding = w; if (!w) { k.aura = 0; k.step = 0; k.combo = 0; if (k.cast != null) end(s, k, p, able(p) ? "sword" : "interrupted"); }
            var a = p.getAttribute(Attributes.ARMOR); if (a != null) { a.removeModifier(PLATE); if (w) a.addTransientModifier(new AttributeModifier(PLATE, 6 + 4 * k.rank(), AttributeModifier.Operation.ADD_VALUE)); } look(k, p);
        }
        if (s.time % 40 == 0) look(k, p);
        if(!w||k.zone!=null&&k.zone!=p.level()){k.art=0;k.charge=-1;k.zone=null;}
        if(k.charge>=0&&s.time-k.charge>200)k.charge=-1;
        if (k.aura > 0) { k.mp -= .2; if (--k.aura == 0 || k.mp <= 0) { k.aura = 0; k.mp = Math.max(0, k.mp); look(k, p); } } else k.mp = Math.min(Art.mana(k.level), k.mp + (k.step == 0 ? .2 : .1));
        if(k.art!=0)perform(s,k,p);
        if(k.art==0&&k.zone!=null)k.zone=null;
        if (k.cast != null) {
            long t = System.nanoTime(); String why = cast(s, k, p); long d = System.nanoTime() - t; if (k.cast != null) { k.cast.nanos += d; k.cast.worst = Math.max(k.cast.worst, d); } if (why != null) end(s, k, p, why);
        } else if (k.dash != null) flash(s, k, p);
        else if (k.step > 0) edge(s, k, p);
        else if (k.chainLeft > 0 && --k.chainLeft == 0) k.combo = 0;
        if (s.time % 10 == 0) me(s, k, p);
    }
    /** Sweeps the animated blade through this tick in eight slices. */
    private static void edge(State s, Knight k, ServerPlayer p) {
        var cut = Art.CUTS[k.step]; var clip = Rig.clips.get(Art.motion(k.step,k.technique)); float speed=k.aura>0?1.25f:1;float t0=k.age*.05f*speed,t1=t0+.05f*speed;k.age++;
        if (k.step != Art.GUARD && t1 > cut.from() && t0 < cut.to()) {
            float reach = k.aura > 0 || k.technique>0 ? Art.AURA_REACH : Art.REACH; Vec3 o = p.position(); double a = -Math.toRadians(p.getYRot()), cs = Math.cos(a), sn = Math.sin(a);
            var near = p.level().getEntities(p, p.getBoundingBox().inflate(5.8)); var h = new Vector3f(); var e = new Vector3f(); float hand = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? -1 : 1;
            for (int i = 0; i < 8; i++) {
                float t = t0 + (t1-t0) * (i + 1) / 8; if (t < cut.from() || t > cut.to()) continue;
                Rig.blade(clip, t, p.getXRot(), reach, k.pose, k.bones, h, e); h.x *= hand; e.x *= hand; Vec3 A = o.add(cs * h.x + sn * h.z, h.y, -sn * h.x + cs * h.z), B = o.add(cs * e.x + sn * e.z, e.y, -sn * e.x + cs * e.z), body = new Vec3(o.x, A.y, o.z);
                for (Entity q : near) {
                    if (k.struck.contains(q.getId())) continue; AABB box = q.getBoundingBox().inflate(.22);
                    if (!box.contains(B) && box.clip(A, B).isEmpty() && box.clip(body, A).isEmpty()) continue;
                    LivingEntity v = victim(q); if (v == null || !foe(s, p, v, true) || !p.hasLineOfSight(v)) continue;
                    k.struck.add(q.getId()); k.struck.add(v.getId()); Vec3 at = box.clip(A, B).orElse(box.getCenter());
                    boolean point=box.getCenter().distanceTo(A)>.68*A.distanceTo(B);
                    if(hurt(s, k, p, q, v, power(s, k) * (point?1.50:1) * cut.factor() * (k.counter ? 1.5 : 1), at, k.step, (point?16:0)|(k.counter ? 2 : 0), k.step == 5 ? .75 : k.step == 3 ? .55 : .30)){
                        k.veins=Math.min(5,k.veins+(point?2:1));me(s,k,p);
                        if(point&&k.aura>0){
                            Wire.around(p,100,"bolt",at.x,at.y,at.z);
                            if(v.isAlive())hurt(s,k,p,q,v,power(s,k)*.32,at,8,0,0);
                        }
                    }
                }
            }
        }
        float now=t1; if (k.queued > 0) k.queued--;
        if (k.queued > 0 && now >= cut.chain()) { swing(s, k, p); return; }
        if (now >= clip.length() - .02f) { k.step = 0; k.chainLeft = 9; k.counter = false; }
    }
    private static double power(State s, Knight k) { return s.cfg.base[Math.min(3,k.rank())] * (1 + s.cfg.perLevel * (k.level - 1)) * (k.aura > 0 ? s.cfg.aura : 1); }
    private static LivingEntity victim(Entity e) { return e instanceof LivingEntity l ? l : e instanceof EnderDragonPart part ? part.parentMob : null; }
    private static boolean foe(State s, ServerPlayer p, LivingEntity v, boolean direct) {
        if (v == p || !v.isAlive() || v.isRemoved() || v.isInvulnerable() || v.isSpectator() || p.isAlliedTo(v)) return false;
        if (v instanceof ServerPlayer o) return s.cfg.pvp && p.level().isPvpAllowed() && !o.isCreative() && p.canHarmPlayer(o);
        if (v instanceof OwnableEntity pet && pet.getOwnerReference() != null) return false;
        return direct || s.cfg.passive || v instanceof Enemy || v instanceof Mob m && m.getTarget() == p;
    }
    private static boolean hurt(State s, Knight k, ServerPlayer p, Entity part, LivingEntity v, double damage, Vec3 at, int step, int flags, double push) {
        ServerLevel level = p.level(); if (v instanceof EnderDragon || v.getMaxHealth() >= 150) damage *= step == 7 ? s.cfg.boss : 1;
        v.invulnerableTime = 0; DamageSource src = level.damageSources().playerAttack(p); boolean ok = part instanceof EnderDragonPart d ? d.hurtServer(level, src, (float) damage) : v.hurtServer(level, src, (float) damage); if (!ok) return false;
        if (push > 0) { Vec3 d = v.position().subtract(p.position()); v.knockback(push, -d.x, -d.z, src, (float) damage); }
        boolean dead = !v.isAlive(); if (dead) { flags |= 1; gain(s, k, p, (int) Math.round(v.getMaxHealth() * .5 + 5)); }
        Wire.around(p, 128, "h", k.id, v.getId(), at.x, at.y, at.z, step, flags); return true;
    }
    private static void gain(State s, Knight k, ServerPlayer p, int xp) {
        k.xp += xp; s.dirty = true; int old = k.rank(), l = k.level;
        while (k.level < 100 && k.xp >= Art.need(k.level)) { k.xp -= Art.need(k.level); k.level++; }
        if (k.level != l) { k.mp = Art.mana(k.level); Wire.to(p, "n", k.rank(), k.level); if (k.rank() != old) { promote(p, k.rank()); look(k, p); } s.write(); } me(s, k, p);
    }
    private static final int[] WAIT={120,200,320};
    private static void skill(State s,Knight k,ServerPlayer p,int id,double strength){
        if(!wields(p)||k.busy()||k.step!=0||k.rank()<2||s.time<k.ready[id])return;
        if(id==2&&(!p.onGround()||p.isPassenger()||p.isInWater()))return;
        k.art=id+1;k.ageArt=0;k.zone=p.level();k.from=p.position();k.facing=p.getYRot();
        k.boosted=k.veins==5;if(k.boosted)k.veins=0;
        k.scale=power(s,k)*(k.boosted?1.65:1)*(k.aura>0?1.28:1);
        k.strength=strength;k.height=0;k.ready[id]=s.time+WAIT[id];k.combo=0;
        var aim=p.getLookAngle();var eye=p.getEyePosition();
        k.duration=id==0?40:id==1?36:56;
        if(id==2){
            for(double y=.25;y<=13;y+=.25){
                if(!p.level().noBlockCollision(p,p.getBoundingBox().move(0,y,0))||p.getY()+y+2>p.level().getMaxY())break;
                k.height=y;
            }
            k.to=k.from.add(0,k.height,0);
        }else{
            double len=id==0?32:48+102*strength;
            k.to=eye.add(aim.scale(len));
            var hit=p.level().clip(new ClipContext(eye,k.to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(hit.getType()!=HitResult.Type.MISS)k.to=hit.getLocation();
        }
        Wire.around(p,256,"art",k.id,k.art,k.from.x,k.from.y,k.from.z,k.to.x,k.to.y,k.to.z,k.strength,k.boosted,k.aura>0,k.facing);
        me(s,k,p);
    }
    private static void strike(State s,Knight k,ServerPlayer p,Vec3 a,Vec3 b,double radius,double damage,double push,boolean once){
        var area=new AABB(a,b).inflate(radius);
        for(Entity e:p.level().getEntities(p,area)){
            LivingEntity v=victim(e);
            if(v==null||!foe(s,p,v,false)||once&&k.struck.contains(v.getId()))continue;
            var box=e.getBoundingBox().inflate(radius);
            if(!box.contains(a)&&!box.contains(b)&&box.clip(a,b).isEmpty())continue;
            if(!p.hasLineOfSight(v))continue;
            if(once)k.struck.add(v.getId());
            hurt(s,k,p,e,v,k.scale*damage,v.getBoundingBox().getCenter(),8,0,push);
        }
    }
    private static void perform(State s,Knight k,ServerPlayer p){
        int i=++k.ageArt;
        Vec3 base=k.from.add(0,1.35,0);
        if(i==1)k.struck.clear();
        if(k.art==1){
            if(i*12/40!=(i-1)*12/40){
                boolean last=i==40;
                strike(s,k,p,base,k.to,last?3.2:1.6,last?1.9:.34,last?.8:0,false);
            }
        }else if(k.art==2){
            if(i>4&&i<=18)strike(s,k,p,base.lerp(k.to,(i-5)/14.),base.lerp(k.to,(i-4)/14.),1.38,1.2+1.9*k.strength,0,true);
            if(i==20){
                for(int id:k.struck)if(p.level().getEntity(id) instanceof LivingEntity v&&foe(s,p,v,false)&&p.hasLineOfSight(v)){
                    var pt=v.getBoundingBox().getCenter();
                    hurt(s,k,p,v,v,k.scale*(.22+.48*k.strength),pt,8,0,.15);
                    Wire.around(p,150,"bolt",pt.x,pt.y,pt.z);
                }
            }
            if(i==21){
                double r=6+14*k.strength;
                for(Entity e:p.level().getEntities(p,new AABB(k.to,k.to).inflate(r))){
                    if(!(e instanceof LivingEntity v)||!foe(s,p,v,false)||v.distanceToSqr(k.to)>r*r)continue;
                    if(p.level().clip(new ClipContext(k.to.lerp(base,.012),v.getEyePosition(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
                    hurt(s,k,p,v,v,k.scale*(1+2*k.strength),v.getBoundingBox().getCenter(),8,0,.7);
                }
            }
        }else{
            double y=k.height*Art.flight(i*.05);Vec3 goal=k.from.add(0,y,0);
            if(p.isPassenger()||p.position().distanceToSqr(goal)>20||!p.level().noBlockCollision(p,p.getBoundingBox().expandTowards(goal.subtract(p.position())).deflate(.001))){
                k.art=0;k.zone=null;p.resetFallDistance();return;
            }
            if(i<=48)p.connection.teleport(new PositionMoveRotation(goal,Vec3.ZERO,0,0),Relative.ROTATION);
            p.resetFallDistance();
            if(i==1||i==14||i==23||i==32||i==42||i==48){
                double r=i==48?35:20;
                for(Entity e:p.level().getEntities(p,new AABB(k.from,k.from).inflate(r,21,r))){
                    if(!(e instanceof LivingEntity v)||!foe(s,p,v,false)||!p.hasLineOfSight(v))continue;
                    if(v.position().subtract(k.from).horizontalDistance()>r)continue;
                    if(i==1)k.struck.add(v.getId());
                    if(i!=48&&!k.struck.contains(v.getId()))continue;
                    if(v instanceof Mob && i<48){
                        Vec3 pull=goal.subtract(v.position()).scale(.075);
                        v.setDeltaMovement(pull.x,i==42?-1.8:i==1?Math.min(1.6,k.height*.13):Math.clamp(pull.y+.34,-.3,1.1),pull.z);
                    }
                    hurt(s,k,p,v,v,k.scale*(i==48?2.8:.48),v.getBoundingBox().getCenter(),8,0,i==48?.82:0);
                }
            }
        }
        if(i>=k.duration){k.art=0;k.zone=null;k.struck.clear();me(s,k,p);}
    }
    private static void flash(State s, Knight k, ServerPlayer p) {
        var d = k.dash; d.age++; double u = Math.min(1, d.age / (double) Art.DASH_TICKS); if(d.age>Art.DASH_TICKS){p.resetFallDistance();k.dash=null;return;}
        Vec3 a=Art.dashAt(d.from,d.to,d.steps,(d.age-1.)/Art.DASH_TICKS), b=Art.dashAt(d.from,d.to,d.steps,u);
        for (Entity q : p.level().getEntities(p, new AABB(a,b).inflate(Art.DASH_HALF+.1, .6, Art.DASH_HALF+.1).expandTowards(0, 2.6, 0))) {
            if (d.struck.contains(q.getId()) || q.getBoundingBox().inflate(Art.DASH_HALF, 1.45, Art.DASH_HALF).clip(a.add(0, 1, 0), b.add(0, 1, 0)).isEmpty() && !q.getBoundingBox().inflate(Art.DASH_HALF,1.45,Art.DASH_HALF).contains(b.add(0,1,0)))continue;
            Vec3 ab=b.subtract(a),center=q.getBoundingBox().getCenter();
            Vec3 nearest=a.add(ab.scale(Math.clamp(center.subtract(a).dot(ab)/Math.max(1e-6,ab.lengthSqr()),0.,1.))).add(0,1,0);
            if(p.level().clip(new ClipContext(nearest,center,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            LivingEntity v = victim(q); if (v == null || !foe(s, p, v, false)) continue; d.struck.add(q.getId()); d.struck.add(v.getId()); hurt(s, k, p, q, v, power(s, k) * s.cfg.dash, q.getBoundingBox().getCenter(), 9, 0, .25);
        }
        p.resetFallDistance();
    }
    private static String cast(State s, Knight k, ServerPlayer p) {
        var c = k.cast; if (!able(p)) return "interrupted"; if (!p.level().dimension().equals(c.world)) return "dimension";
        double off = p.position().subtract(c.origin).horizontalDistance();
        if (off > 12) return "moved"; if (off > .9) { if (++c.moved > 20) return "moved"; p.connection.teleport(new PositionMoveRotation(new Vec3(c.origin.x, p.getY(), c.origin.z), Vec3.ZERO, 0, 0), Relative.ROTATION); }
        c.age++; p.resetFallDistance(); if (c.age % 10 == 0) sync(k, p); if (c.age >= Art.CAST) return "complete";
        if(c.age<60 && c.age%5==0)for(Entity e:p.level().getEntities(p,p.getBoundingBox().inflate(48)))
            if(e instanceof Mob mob&&foe(s,p,mob,false))mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS,12,3,false,false));
        if (c.age == Art.IMPACT) sever(s, k, p, c);
        return null;
    }
    /** One impact, on the frame the blade seats. */
    private static void sever(State s, Knight k, ServerPlayer p, Cast c) {
        double far = s.cfg.range; Vec3 o = c.origin.add(0, Art.PLANE, 0), f = Vec3.directionFromRotation(0, c.yaw);
        for (Entity q : p.level().getEntities(p, new AABB(o, o).inflate(s.cfg.range + 2, 14, s.cfg.range + 2))) {
            if (c.struck.contains(q.getId())) continue; AABB b = q.getBoundingBox(); Vec3 d = b.getCenter().subtract(o); double along = d.x * f.x + d.z * f.z, side = Math.abs(d.x * -f.z + d.z * f.x), dist = Math.sqrt(along * along + side * side);
            if (dist-b.getXsize()/2>far||b.minY>o.y+13||b.maxY<o.y-13) continue;
            LivingEntity v = victim(q); if (v == null || !foe(s, p, v, false)) continue; c.struck.add(q.getId()); c.struck.add(v.getId());
            if (hurt(s, k, p, q, v, s.cfg.ult * (1 + s.cfg.perLevel * Math.max(0, k.level - 10)), new Vec3(b.getCenter().x, Math.clamp(o.y, b.minY, b.maxY), b.getCenter().z), 7, 4, .9)) c.hits++;
        }
        if (c.age == Art.IMPACT) log("event=impact id=%d age=%d", c.id, c.age);
    }

    /** Called before a player takes damage. True swallows the hit. */
    public static boolean shield(ServerPlayer p, ServerLevel level, DamageSource src, float amount) {
        var s = STATES.get(level.getServer()); if (s == null) return false; var k = s.knights.get(p.getUUID()); if (k == null || !k.member || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (k.cast != null) return s.cfg.guarded; if(k.art==3&&src.is(net.minecraft.world.damagesource.DamageTypes.FALL))return true;
        if (k.dash != null) {if(s.time<=k.dodgeUntil&&src.getEntity() instanceof LivingEntity){k.veins=Math.min(5,k.veins+1);k.dodgeUntil=0;me(s,k,p);}return true;}
        if (k.step == Art.GUARD && k.age <= Art.GUARD_TICKS && src.getDirectEntity() instanceof LivingEntity foe && foe != p) {
            Vec3 d = foe.position().subtract(p.position()); double face = Math.toDegrees(Math.atan2(-d.x, d.z)); if (Math.abs(Math.IEEEremainder(face - p.getYRot(), 360)) > 100) return false;
            k.combo = 2; start(k, p, 2, true); log("event=parry damage=%.1f from=%s", amount, foe.getType().toShortString()); return true;                   // the parry flows into a rising cut
        }
        return false;
    }
    /** For the test bench. */
    static int[] peek(MinecraftServer server, UUID id) { var s = STATES.get(server); var k = s == null ? null : s.knights.get(id); return k == null ? null : new int[]{k.level, k.xp, (int) k.mp, k.aura, k.step, k.cast == null ? -1 : k.cast.age}; }
    public static void stop(MinecraftServer server) { var s = STATES.remove(server); if (s != null) s.write(); }
}
