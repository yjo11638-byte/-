package genesis;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Minecraft Java 26.2. Both entry points run on the logical server. */
public final class Authority {
    private Authority() {}
    private static final int DURATION = 300;
    /** 11.0 s. The client shows it as Cue.BANG. */
    private static final int IMPACT = 220;
    private static final double RISE = 3.0;
    private static final String PREFIX = "@pg1|";
    // No strong references back to an integrated server after a world is closed.
    private static final Map<MinecraftServer, Session> SESSIONS =
        Collections.synchronizedMap(new WeakHashMap<>());

    public static void register(Commands commands) {
        commands.getDispatcher().register(Commands.literal("genesis")
            .then(yj.aetherfall.Mage.fillCommand())
            .then(Commands.literal("cast").executes(c -> yj.aetherfall.Mage.ultimate(c.getSource().getPlayer())))
            .then(Commands.literal("test").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(c -> start(c.getSource(), true, 0)))
            .then(Commands.literal("cancel").executes(c -> cancel(c.getSource())))
            .then(Commands.literal("status").executes(c -> status(c.getSource())))
            .then(Commands.literal("reload").requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
                .executes(c -> reload(c.getSource()))));
    }

    /** A damage below zero means that the caster's job decides it. */
    private record Config(int visualRadius, double attackRadius, double damage,
                          double knockback, int cooldownSeconds, boolean pvp,
                          boolean hostilesOnly, boolean operatorOnly, int maxConcurrent) {
        static final String TEMPLATE = """
            # GENESIS / Minecraft Java 26.2
            visualRadius=200
            attackRadius=30
            # 0.15까지의 기본값은 24였습니다. 다시 24로 쓰려면 아래 줄을 그대로 두고 위의 숫자만 바꾸세요.
            rangeVersion=16
            # 피해는 mage_rules.properties의 ultimate.damage에 시전자의 주문력을 곱해 정합니다.
            # 기본 피해를 재정의하려면 아래 줄의 #을 지우세요. 주문력과 충전, 과부하 배율이 적용됩니다. 0이면 피해 없이 연출만 나옵니다.
            #damage=100
            knockback=1.6
            cooldownSeconds=5
            cooldownFromEnd=true
            pvp=false
            hostilesOnly=true
            operatorOnly=false
            maxConcurrent=2
            """;

        static Config read(Path file) throws IOException {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, TEMPLATE, StandardOpenOption.CREATE_NEW);
            }
            Properties p = new Properties();
            try (var reader = Files.newBufferedReader(file)) { p.load(reader); }
            return new Config(integer(p,"visualRadius",150,250), radius(p),
                fixed(p), number(p,"knockback",0,4),
                cooldownSeconds(p), flag(p,"pvp"), flag(p,"hostilesOnly"),
                flag(p,"operatorOnly"), integer(p,"maxConcurrent",1,8));
        }
        private static int cooldownSeconds(Properties p) {
            int seconds = integer(p,"cooldownSeconds",0,86400);
            // Legacy templates had 90 seconds from the start of the animation.
            return seconds == 90 && !p.containsKey("cooldownFromEnd") ? 5 : seconds;
        }
        /** Releases before mage.16 wrote attackRadius=24 into every file. It grows with the areas of the six spells. */
        private static double radius(Properties p) {
            double blocks = number(p,"attackRadius",0,128);
            return blocks == 24 && !p.containsKey("rangeVersion") ? 30 : blocks;
        }
        /** Releases before mage.5 wrote damage=36 into every file, so that value is no owner's choice. */
        private static double fixed(Properties p) {
            String s = p.getProperty("damage", "").strip();
            return s.isEmpty() || s.equals("36") ? -1 : number(p, "damage", 0, 2048);
        }
        private static int integer(Properties p, String key, int min, int max) {
            double n = number(p, key, min, max);
            if (n != (int)n) throw new IllegalArgumentException(key);
            return (int)n;
        }
        private static double number(Properties p, String key, int min, int max) {
            double n;
            try { n = Double.parseDouble(p.getProperty(key, "")); }
            catch (NumberFormatException e) { throw new IllegalArgumentException(key); }
            if (!Double.isFinite(n) || n < min || n > max) throw new IllegalArgumentException(key);
            return n;
        }
        private static boolean flag(Properties p, String key) {
            return switch (p.getProperty(key, "").strip().toLowerCase(Locale.ROOT)) {
                case "true" -> true;
                case "false" -> false;
                default -> throw new IllegalArgumentException(key);
            };
        }
    }

    private static final class Session {
        final Path file;
        final Map<UUID, Cast> active = new HashMap<>();
        Config cfg;
        Session(MinecraftServer server) {
            file = server.getServerDirectory().resolve("config/genesis-server.properties");
            load();
        }
        String load() {
            try {
                cfg = Config.read(file);
                return null;
            } catch (IOException | IllegalArgumentException e) {
                log("config_error file=%s error=%s", file, e);
                return e.getMessage();
            }
        }
    }

    private static Session session(CommandSourceStack src) {
        return SESSIONS.computeIfAbsent(src.getServer(), Session::new);
    }
    private static int error(CommandSourceStack src, String message) {
        src.sendFailure(Component.literal("GENESIS  ·  " + message));
        return 0;
    }
    private static int reload(CommandSourceStack src) {
        String err = session(src).load();
        if (err != null) return error(src, "설정 오류 · " + err);
        src.sendSuccess(() -> Component.literal("GENESIS  ·  다음 시전부터 새 설정을 적용합니다."), true);
        return 1;
    }
    private static int status(CommandSourceStack src) {
        Session state = session(src);
        if (state.cfg == null) return error(src, "genesis-server.properties를 확인하세요.");
        ServerPlayer player = src.getPlayer();
        long remaining = player == null ? 0 : cooldown(player);
        String message = String.format(Locale.ROOT,
            "GENESIS  ·  시전 %d/%d  ·  재사용 %d초  ·  시각 %d m  ·  공격 %.1f m  ·  피해 %s  ·  PvP %s",
            state.active.size(), state.cfg.maxConcurrent, Math.max(0, (remaining + 19) / 20),
            state.cfg.visualRadius, state.cfg.attackRadius,
            state.cfg.damage < 0 ? "주문력 비례" : String.format(Locale.ROOT, "%.1f", state.cfg.damage),
            state.cfg.pvp && src.getLevel().isPvpAllowed() ? "ON" : "OFF");
        src.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }
    // /genesis test, reload and operator privileges remain separate from the charged job skill.
    public static int castCharged(ServerPlayer p, double damage){return start(p.createCommandSourceStack(),false,damage);}
    public static int cooldown(ServerPlayer p){
        return yj.aetherfall.Mage.cooldown(p);
    }
    public static boolean busy(ServerPlayer p){return session(p.createCommandSourceStack()).active.containsKey(p.getUUID());}
    private static int start(CommandSourceStack src, boolean demo, double damage) {
        ServerPlayer p = src.getPlayer();
        if (p == null) return error(src, "플레이어로 실행하세요.");
        Session state = session(src);
        Config cfg = state.cfg;
        if (cfg == null) return error(src, "genesis-server.properties를 확인하세요.");
        if (cfg.operatorOnly && !Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(src))
            return error(src, "게임 관리자 권한이 필요합니다.");
        UUID id = p.getUUID();
        if (state.active.containsKey(id)) return error(src, "이미 시전 중입니다.");
        if (state.active.size() >= cfg.maxConcurrent) return error(src, "동시 시전 제한에 도달했습니다.");
        long wait = cooldown(p);
        if (!demo && wait > 0) return error(src, (wait + 19) / 20 + "초 후 다시 시전할 수 있습니다.");
        if (!able(p) || p.isFallFlying() || p.isSwimming() || p.getDeltaMovement().y < -0.5)
            return error(src, "안정된 발판이 있는 곳에서 시전하세요.");
        if (!loaded(p.level(), p.position()) ||
                !p.level().noBlockCollision(p, p.getBoundingBox().expandTowards(0, RISE, 0)))
            return error(src, "머리 위로 최소 3블록의 여유 공간이 필요합니다.");
        Cast cast = new Cast(p, cfg, demo, damage);
        AttributeInstance gravity = p.getAttribute(Attributes.GRAVITY);
        if (gravity == null || gravity.hasModifier(cast.lift.id()))
            return error(src, "중력 속성이 이미 사용 중입니다.");
        gravity.addTransientModifier(cast.lift);
        state.active.put(id, cast);
        cast.broadcast(src.getServer(), false);
        log("event=start id=%s test=%b radius=%d attack=%.2f damage=%.1f", cast.id, demo, cfg.visualRadius,
            cfg.attackRadius, cast.damage);
        return 1;
    }
    private static int cancel(CommandSourceStack src) {
        ServerPlayer player = src.getPlayer();
        if (player == null) return error(src, "플레이어로 실행하세요.");
        Cast cast = session(src).active.remove(player.getUUID());
        if (cast == null) return error(src, "진행 중인 시전이 없습니다.");
        cast.end(src.getServer(), "command");
        return 1;
    }
    private static boolean able(ServerPlayer player) {
        return player != null && !player.isRemoved() && player.isAlive() && !player.isSpectator()
            && !player.isSleeping() && !player.isPassenger() && !player.isVehicle()
            && !player.isChangingDimension() && player.connection.isAcceptingMessages();
    }
    private static boolean loaded(ServerLevel level, Vec3 point) {
        return level.getChunkSource().getChunkNow((int)Math.floor(point.x) >> 4,
            (int)Math.floor(point.z) >> 4) != null;
    }

    /** Called at the end of MinecraftServer.tickServer, after the vanilla time sample. */
    public static void tick(MinecraftServer server) {
        Session state = SESSIONS.get(server);
        if (state == null) return;
        boolean running = server.tickRateManager().runsNormally() && !server.isPaused();
        if (state.active.isEmpty()) return;
        // An on-hit advancement or function can itself cancel a cast or start another one.
        for (Cast cast : List.copyOf(state.active.values())) {
            if (state.active.get(cast.owner) != cast) continue;
            String reason;
            long before = System.nanoTime();
            try {
                reason = cast.advance(server, running);
            } catch (RuntimeException failure) {
                log("event=error id=%s failure=%s", cast.id, failure);
                failure.printStackTrace();
                reason = "error";
            }
            cast.workNanos += System.nanoTime() - before;
            if (reason != null && state.active.remove(cast.owner, cast)) cast.end(server, reason);
        }
    }

    private static final class Cast {
        final String id = UUID.randomUUID().toString();
        final UUID owner;
        final WeakReference<ServerPlayer> original;
        final ResourceKey<Level> dimension;
        final Vec3 center;
        final float yaw;
        final Config cfg;
        final boolean demo;
        final double damage;
        final yj.aetherfall.Impact.Spell spell;
        final Set<UUID> viewers = new HashSet<>();
        final AttributeModifier lift = new AttributeModifier(
            Identifier.fromNamespaceAndPath("genesis", "ascension"), -1.0,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        final long[] samples = new long[DURATION];
        long firstTick, workNanos;
        int age, hits, resyncs;

        Cast(ServerPlayer p, Config config, boolean demo, double damage) {
            this.owner = p.getUUID();
            this.original = new WeakReference<>(p);
            this.dimension = p.level().dimension();
            this.center = p.position();
            this.yaw = p.getYRot();
            this.cfg = config;
            this.demo = demo;
            this.spell = demo ? null : yj.aetherfall.Mage.ultimateSpell(p, damage);
            this.damage = demo ? 0 : damage * (config.damage < 0 ? yj.aetherfall.Mage.ultimateBase() : config.damage);
        }
        String advance(MinecraftServer server, boolean running) {
            ServerPlayer p = server.getPlayerList().getPlayer(owner);
            if (p == null || p != original.get()) return "left";
            if (!able(p)) return "interrupted";
            if (!p.level().dimension().equals(dimension)) return "dimension";
            if (!loaded(p.level(), center)) return "unloaded";
            if (!running) return null;
            if (age == 0) firstTick = System.nanoTime();
            long[] times = server.getTickTimesNanos();
            samples[age++] = times[Math.floorMod(server.getTickCount(), times.length)];
            Vec3 goal = center.add(0, height(age), 0);
            Vec3 delta = goal.subtract(p.position());
            if (delta.horizontalDistanceSqr() > 2.25 || Math.abs(delta.y) > 4.5) return "moved";
            boolean drifted = Math.abs(delta.y) > 1.6;
            if (drifted && resyncs >= 12) return "moved";
            if (!p.level().noBlockCollision(p, p.getBoundingBox().expandTowards(delta))) return "obstructed";
            if (age == DURATION) {
                p.connection.teleport(new PositionMoveRotation(center, Vec3.ZERO, 0, 0), Relative.ROTATION);
                return "complete";
            }
            if (drifted) {
                // A frozen client replays its queued motion and overshoots. Put it back on the curve.
                resyncs++;
                p.connection.teleport(new PositionMoveRotation(goal, new Vec3(0, height(age+1) - height(age), 0), 0, 0), Relative.ROTATION);
                p.resetFallDistance();
                log("event=resync id=%s age=%d drift=%.2f", id, age, -delta.y);
            } else move(p, delta);
            if (age % 10 == 0 && age != IMPACT) broadcast(server, false);
            if (age == IMPACT) {
                // This snapshot is also the authorization for the burst: picture, sound and damage are one moment.
                if (!demo && cfg.attackRadius > 0 && damage > 0) strike(p);
                broadcast(server, false);
                log("event=impact id=%s age=%d test=%b hits=%d", id, age, demo, hits);
            }
            return null;
        }

        private static double ease(double x) {
            x = Math.clamp(x, 0.0, 1.0);
            return x*x*(3 - 2*x);
        }
        private static double height(int age) {
            return RISE * (ease(age / 40.0) - ease((age - IMPACT) / (double)(DURATION - IMPACT)));
        }
        private void move(ServerPlayer p, Vec3 delta) {
            // Feed forward the next curve segment. Soft correction keeps head tracking free.
            p.connection.resetFlyingTicks();
            p.resetFallDistance();
            if (age > 43 && age < IMPACT && age % 10 != 0 && delta.lengthSqr() < .0009) return;
            Vec3 next = delta.scale(.18).add(0, height(age+1) - height(age), 0);
            if (next.lengthSqr() < .000008) next = Vec3.ZERO;
            p.setDeltaMovement(next);
            p.connection.send(new ClientboundSetEntityMotionPacket(p));
        }
        private boolean valid(ServerPlayer p, LivingEntity target) {
            if (target == p || !target.isAlive() || target.isRemoved() || target.isInvulnerable()
                || target.isSpectator() || p.isAlliedTo(target)
                || target.distanceToSqr(center) > cfg.attackRadius * cfg.attackRadius) return false;
            if (target instanceof ServerPlayer other)
                return cfg.pvp && p.level().isPvpAllowed() && !other.isCreative() && p.canHarmPlayer(other);
            return target instanceof Mob && (!cfg.hostilesOnly || target instanceof Enemy)
                && !(target instanceof OwnableEntity pet && pet.getOwnerReference() != null);
        }
        private void strike(ServerPlayer p) {
            ServerLevel level = p.level();
            AABB bounds = new AABB(center, center).inflate(cfg.attackRadius);
            var source = level.damageSources().indirectMagic(p, p);
            for (Entity entity : level.getEntities(p, bounds)) {
                if (!(entity instanceof LivingEntity target) || !valid(p, target)) continue;
                if (!yj.aetherfall.Mage.strike(p, target, source, damage, spell)) continue;
                hits++;
                if (cfg.knockback <= 0 || !target.isAlive()) continue;
                Vec3 direction = target.position().subtract(center);
                double force = cfg.knockback * (1 - .65 * direction.length() / cfg.attackRadius);
                double horizontal = Math.max(.001, direction.horizontalDistance());
                target.push(force*direction.x/horizontal, Math.min(.85, .32*force), force*direction.z/horizontal);
                target.hurtMarked = true;
            }
        }
        private static ClientboundSystemChatPacket packet(String body) {
            // A vanilla spectator gets a short title. The client mod reads only the style metadata.
            var title = Component.literal(body.startsWith("x|") ? "" : "창세 이전")
                .withStyle(style -> style.withInsertion(PREFIX + body));
            return new ClientboundSystemChatPacket(title, true);
        }
        void broadcast(MinecraftServer server, boolean stop) {
            var remove = packet("x|" + id);
            var sync = stop ? null : packet("s|" + id + "|" + age + "|" + center.x + "|" + center.y
                + "|" + center.z + "|" + yaw + "|" + cfg.visualRadius + "|" + owner);
            Set<UUID> present = new HashSet<>();
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (!other.connection.isAcceptingMessages()) continue;
                UUID listener = other.getUUID();
                if (!stop && other.level().dimension().equals(dimension)
                        && other.distanceToSqr(center) <= (double)cfg.visualRadius*cfg.visualRadius) {
                    other.connection.send(sync);
                    present.add(listener);
                } else if (viewers.contains(listener)) other.connection.send(remove);
            }
            viewers.clear();
            viewers.addAll(present);
        }
        void end(MinecraftServer server, String reason) {
            ServerPlayer player = original.get();
            if (player != null) clear(player);
            ServerPlayer current = server.getPlayerList().getPlayer(owner);
            if (current != null && current != player) clear(current);
            broadcast(server, true);
            if (!demo && age >= IMPACT) yj.aetherfall.Mage.complete(current, cfg.cooldownSeconds);
            double seconds = age > 1 ? (System.nanoTime() - firstTick) / 1e9 : 0;
            Arrays.sort(samples, 0, age);
            double mean = age > 0 ? Arrays.stream(samples,0,age).average().orElse(0) / 1e6 : 0;
            double p95 = age > 0 ? samples[(int)Math.ceil(.95 * age)-1] / 1e6 : 0;
            log("event=%s id=%s reason=%s ticks=%d wall_seconds=%.4f tps=%.3f mean_mspt=%.4f " +
                "p95_mspt=%.4f mean_cast_us=%.2f hits=%d", reason.equals("complete") ? "finish" : "cancel",
                id, reason, age, seconds, seconds > 0 ? (age-1)/seconds : 0, mean, p95,
                workNanos / (1000.0 * Math.max(1,age)), hits);
        }
        private void clear(ServerPlayer p) {
            AttributeInstance gravity = p.getAttribute(Attributes.GRAVITY);
            if (gravity != null && lift.equals(gravity.getModifier(lift.id()))) gravity.removeModifier(lift);
            p.resetFallDistance();
        }
    }

    private static void log(String template, Object... args) {
        System.out.println("[GENESIS] " + String.format(Locale.ROOT, template, args));
    }
}
