/*
 * Decompiled with CFR 0.152.
 */
package genesis;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.BufferedReader;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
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
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import yj.aetherfall.Impact;
import yj.aetherfall.Mage;

public final class Authority {
    private static final int DURATION = 300;
    private static final int IMPACT = 220;
    private static final double RISE = 3.0;
    private static final String PREFIX = "@pg1|";
    private static final Map<MinecraftServer, Session> SESSIONS = Collections.synchronizedMap(new WeakHashMap());

    private Authority() {
    }

    public static void register(Commands commands) {
        commands.getDispatcher().register((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal((String)"genesis").then(Mage.fillCommand())).then(Commands.literal((String)"cast").executes(c -> Mage.ultimate(((CommandSourceStack)c.getSource()).getPlayer())))).then(((LiteralArgumentBuilder)Commands.literal((String)"test").requires((Predicate)Commands.hasPermission((PermissionCheck)Commands.LEVEL_GAMEMASTERS))).executes(c -> Authority.start((CommandSourceStack)c.getSource(), true, 0.0)))).then(Commands.literal((String)"cancel").executes(c -> Authority.cancel((CommandSourceStack)c.getSource())))).then(Commands.literal((String)"status").executes(c -> Authority.status((CommandSourceStack)c.getSource())))).then(((LiteralArgumentBuilder)Commands.literal((String)"reload").requires((Predicate)Commands.hasPermission((PermissionCheck)Commands.LEVEL_ADMINS))).executes(c -> Authority.reload((CommandSourceStack)c.getSource()))));
    }

    private static Session session(CommandSourceStack src) {
        return SESSIONS.computeIfAbsent(src.getServer(), Session::new);
    }

    private static int error(CommandSourceStack src, String message) {
        src.sendFailure((Component)Component.literal((String)("GENESIS  \u00b7  " + message)));
        return 0;
    }

    private static int reload(CommandSourceStack src) {
        String err = Authority.session(src).load();
        if (err != null) {
            return Authority.error(src, "\uc124\uc815 \uc624\ub958 \u00b7 " + err);
        }
        src.sendSuccess(() -> Component.literal((String)"GENESIS  \u00b7  \ub2e4\uc74c \uc2dc\uc804\ubd80\ud130 \uc0c8 \uc124\uc815\uc744 \uc801\uc6a9\ud569\ub2c8\ub2e4."), true);
        return 1;
    }

    private static int status(CommandSourceStack src) {
        Session state = Authority.session(src);
        if (state.cfg == null) {
            return Authority.error(src, "genesis-server.properties\ub97c \ud655\uc778\ud558\uc138\uc694.");
        }
        ServerPlayer player = src.getPlayer();
        long remaining = player == null ? 0L : (long)Authority.cooldown(player);
        String message = String.format(Locale.ROOT, "GENESIS  \u00b7  \uc2dc\uc804 %d/%d  \u00b7  \uc7ac\uc0ac\uc6a9 %d\ucd08  \u00b7  \uc2dc\uac01 %d m  \u00b7  \uacf5\uaca9 %.1f m  \u00b7  \ud53c\ud574 %s  \u00b7  PvP %s", state.active.size(), state.cfg.maxConcurrent, Math.max(0L, (remaining + 19L) / 20L), state.cfg.visualRadius, state.cfg.attackRadius, state.cfg.damage < 0.0 ? "\uc8fc\ubb38\ub825 \ube44\ub840" : String.format(Locale.ROOT, "%.1f", state.cfg.damage), state.cfg.pvp && src.getLevel().isPvpAllowed() ? "ON" : "OFF");
        src.sendSuccess(() -> Component.literal((String)message), false);
        return 1;
    }

    public static int castCharged(ServerPlayer p, double damage) {
        return Authority.start(p.createCommandSourceStack(), false, damage);
    }

    public static int cooldown(ServerPlayer p) {
        return Mage.cooldown(p);
    }

    public static boolean busy(ServerPlayer p) {
        return Authority.session((CommandSourceStack)p.createCommandSourceStack()).active.containsKey(p.getUUID());
    }

    private static int start(CommandSourceStack src, boolean demo, double damage) {
        ServerPlayer p = src.getPlayer();
        if (p == null) {
            return Authority.error(src, "\ud50c\ub808\uc774\uc5b4\ub85c \uc2e4\ud589\ud558\uc138\uc694.");
        }
        Session state = Authority.session(src);
        Config cfg = state.cfg;
        if (cfg == null) {
            return Authority.error(src, "genesis-server.properties\ub97c \ud655\uc778\ud558\uc138\uc694.");
        }
        if (cfg.operatorOnly && !Commands.hasPermission((PermissionCheck)Commands.LEVEL_GAMEMASTERS).test((PermissionSetSupplier)src)) {
            return Authority.error(src, "\uac8c\uc784 \uad00\ub9ac\uc790 \uad8c\ud55c\uc774 \ud544\uc694\ud569\ub2c8\ub2e4.");
        }
        UUID id = p.getUUID();
        if (state.active.containsKey(id)) {
            return Authority.error(src, "\uc774\ubbf8 \uc2dc\uc804 \uc911\uc785\ub2c8\ub2e4.");
        }
        if (state.active.size() >= cfg.maxConcurrent) {
            return Authority.error(src, "\ub3d9\uc2dc \uc2dc\uc804 \uc81c\ud55c\uc5d0 \ub3c4\ub2ec\ud588\uc2b5\ub2c8\ub2e4.");
        }
        long wait = Authority.cooldown(p);
        if (!demo && wait > 0L) {
            return Authority.error(src, (wait + 19L) / 20L + "\ucd08 \ud6c4 \ub2e4\uc2dc \uc2dc\uc804\ud560 \uc218 \uc788\uc2b5\ub2c8\ub2e4.");
        }
        if (!Authority.able(p) || p.isFallFlying() || p.isSwimming() || p.getDeltaMovement().y < -0.5) {
            return Authority.error(src, "\uc548\uc815\ub41c \ubc1c\ud310\uc774 \uc788\ub294 \uacf3\uc5d0\uc11c \uc2dc\uc804\ud558\uc138\uc694.");
        }
        if (!Authority.loaded(p.level(), p.position()) || !p.level().noBlockCollision((Entity)p, p.getBoundingBox().expandTowards(0.0, 3.0, 0.0))) {
            return Authority.error(src, "\uba38\ub9ac \uc704\ub85c \ucd5c\uc18c 3\ube14\ub85d\uc758 \uc5ec\uc720 \uacf5\uac04\uc774 \ud544\uc694\ud569\ub2c8\ub2e4.");
        }
        Cast cast = new Cast(p, cfg, demo, damage);
        AttributeInstance gravity = p.getAttribute(Attributes.GRAVITY);
        if (gravity == null || gravity.hasModifier(cast.lift.id())) {
            return Authority.error(src, "\uc911\ub825 \uc18d\uc131\uc774 \uc774\ubbf8 \uc0ac\uc6a9 \uc911\uc785\ub2c8\ub2e4.");
        }
        gravity.addTransientModifier(cast.lift);
        state.active.put(id, cast);
        cast.broadcast(src.getServer(), false);
        Authority.log("event=start id=%s test=%b radius=%d attack=%.2f damage=%.1f", cast.id, demo, cfg.visualRadius, cfg.attackRadius, cast.damage);
        return 1;
    }

    private static int cancel(CommandSourceStack src) {
        ServerPlayer player = src.getPlayer();
        if (player == null) {
            return Authority.error(src, "\ud50c\ub808\uc774\uc5b4\ub85c \uc2e4\ud589\ud558\uc138\uc694.");
        }
        Cast cast = Authority.session((CommandSourceStack)src).active.remove(player.getUUID());
        if (cast == null) {
            return Authority.error(src, "\uc9c4\ud589 \uc911\uc778 \uc2dc\uc804\uc774 \uc5c6\uc2b5\ub2c8\ub2e4.");
        }
        cast.end(src.getServer(), "command");
        return 1;
    }

    private static boolean able(ServerPlayer player) {
        return player != null && !player.isRemoved() && player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isPassenger() && !player.isVehicle() && !player.isChangingDimension() && player.connection.isAcceptingMessages();
    }

    private static boolean loaded(ServerLevel level, Vec3 point) {
        return level.getChunkSource().getChunkNow((int)Math.floor(point.x) >> 4, (int)Math.floor(point.z) >> 4) != null;
    }

    public static void tick(MinecraftServer server) {
        boolean running;
        Session state = SESSIONS.get(server);
        if (state == null) {
            return;
        }
        boolean bl = running = server.tickRateManager().runsNormally() && !server.isPaused();
        if (state.active.isEmpty()) {
            return;
        }
        for (Cast cast : List.copyOf(state.active.values())) {
            String reason;
            if (state.active.get(cast.owner) != cast) continue;
            long before = System.nanoTime();
            try {
                reason = cast.advance(server, running);
            }
            catch (RuntimeException failure) {
                Authority.log("event=error id=%s failure=%s", cast.id, failure);
                failure.printStackTrace();
                reason = "error";
            }
            cast.workNanos += System.nanoTime() - before;
            if (reason == null || !state.active.remove(cast.owner, cast)) continue;
            cast.end(server, reason);
        }
    }

    private static void log(String template, Object ... args) {
        System.out.println("[GENESIS] " + String.format(Locale.ROOT, template, args));
    }

    private static final class Session {
        final Path file;
        final Map<UUID, Cast> active = new HashMap<UUID, Cast>();
        Config cfg;

        Session(MinecraftServer server) {
            this.file = server.getServerDirectory().resolve("config/genesis-server.properties");
            this.load();
        }

        String load() {
            try {
                this.cfg = Config.read(this.file);
                return null;
            }
            catch (IOException | IllegalArgumentException e) {
                Authority.log("config_error file=%s error=%s", this.file, e);
                return e.getMessage();
            }
        }
    }

    private record Config(int visualRadius, double attackRadius, double damage, double knockback, int cooldownSeconds, boolean pvp, boolean hostilesOnly, boolean operatorOnly, int maxConcurrent) {
        static final String TEMPLATE = "# GENESIS / Minecraft Java 26.2\nvisualRadius=200\nattackRadius=24\n# \ud53c\ud574\ub294 mage_rules.properties\uc758 ultimate.damage\uc5d0 \uc2dc\uc804\uc790\uc758 \uc8fc\ubb38\ub825\uc744 \uacf1\ud574 \uc815\ud569\ub2c8\ub2e4.\n# \uae30\ubcf8 \ud53c\ud574\ub97c \uc7ac\uc815\uc758\ud558\ub824\uba74 \uc544\ub798 \uc904\uc758 #\uc744 \uc9c0\uc6b0\uc138\uc694. \uc8fc\ubb38\ub825\uacfc \ucda9\uc804, \uacfc\ubd80\ud558 \ubc30\uc728\uc774 \uc801\uc6a9\ub429\ub2c8\ub2e4. 0\uc774\uba74 \ud53c\ud574 \uc5c6\uc774 \uc5f0\ucd9c\ub9cc \ub098\uc635\ub2c8\ub2e4.\n#damage=100\nknockback=1.6\ncooldownSeconds=5\ncooldownFromEnd=true\npvp=false\nhostilesOnly=true\noperatorOnly=false\nmaxConcurrent=2\n";

        static Config read(Path file) throws IOException {
            if (Files.notExists(file, new LinkOption[0])) {
                Files.createDirectories(file.getParent(), new FileAttribute[0]);
                Files.writeString(file, (CharSequence)TEMPLATE, StandardOpenOption.CREATE_NEW);
            }
            Properties p = new Properties();
            try (BufferedReader reader = Files.newBufferedReader(file);){
                p.load(reader);
            }
            return new Config(Config.integer(p, "visualRadius", 150, 250), Config.number(p, "attackRadius", 0, 128), Config.fixed(p), Config.number(p, "knockback", 0, 4), Config.cooldownSeconds(p), Config.flag(p, "pvp"), Config.flag(p, "hostilesOnly"), Config.flag(p, "operatorOnly"), Config.integer(p, "maxConcurrent", 1, 8));
        }

        private static int cooldownSeconds(Properties p) {
            int seconds = Config.integer(p, "cooldownSeconds", 0, 86400);
            return seconds == 90 && !p.containsKey("cooldownFromEnd") ? 5 : seconds;
        }

        private static double fixed(Properties p) {
            String s = p.getProperty("damage", "").strip();
            return s.isEmpty() || s.equals("36") ? -1.0 : Config.number(p, "damage", 0, 2048);
        }

        private static int integer(Properties p, String key, int min, int max) {
            double n = Config.number(p, key, min, max);
            if (n != (double)((int)n)) {
                throw new IllegalArgumentException(key);
            }
            return (int)n;
        }

        private static double number(Properties p, String key, int min, int max) {
            double n;
            try {
                n = Double.parseDouble(p.getProperty(key, ""));
            }
            catch (NumberFormatException e) {
                throw new IllegalArgumentException(key);
            }
            if (!Double.isFinite(n) || n < (double)min || n > (double)max) {
                throw new IllegalArgumentException(key);
            }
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
        final Impact.Spell spell;
        final Set<UUID> viewers = new HashSet<UUID>();
        final AttributeModifier lift = new AttributeModifier(Identifier.fromNamespaceAndPath((String)"genesis", (String)"ascension"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        final long[] samples = new long[300];
        long firstTick;
        long workNanos;
        int age;
        int hits;
        int resyncs;

        Cast(ServerPlayer p, Config config, boolean demo, double damage) {
            this.owner = p.getUUID();
            this.original = new WeakReference<ServerPlayer>(p);
            this.dimension = p.level().dimension();
            this.center = p.position();
            this.yaw = p.getYRot();
            this.cfg = config;
            this.demo = demo;
            Impact.Spell spell = this.spell = demo ? null : Mage.ultimateSpell(p, damage);
            this.damage = demo ? 0.0 : damage * (config.damage < 0.0 ? Mage.ultimateBase() : config.damage);
        }

        String advance(MinecraftServer server, boolean running) {
            boolean drifted;
            ServerPlayer p = server.getPlayerList().getPlayer(this.owner);
            if (p == null || p != this.original.get()) {
                return "left";
            }
            if (!Authority.able(p)) {
                return "interrupted";
            }
            if (!p.level().dimension().equals(this.dimension)) {
                return "dimension";
            }
            if (!Authority.loaded(p.level(), this.center)) {
                return "unloaded";
            }
            if (!running) {
                return null;
            }
            if (this.age == 0) {
                this.firstTick = System.nanoTime();
            }
            long[] times = server.getTickTimesNanos();
            this.samples[this.age++] = times[Math.floorMod(server.getTickCount(), times.length)];
            Vec3 goal = this.center.add(0.0, Cast.height(this.age), 0.0);
            Vec3 delta = goal.subtract(p.position());
            if (delta.horizontalDistanceSqr() > 2.25 || Math.abs(delta.y) > 4.5) {
                return "moved";
            }
            boolean bl = drifted = Math.abs(delta.y) > 1.6;
            if (drifted && this.resyncs >= 12) {
                return "moved";
            }
            if (!p.level().noBlockCollision((Entity)p, p.getBoundingBox().expandTowards(delta))) {
                return "obstructed";
            }
            if (this.age == 300) {
                p.connection.teleport(new PositionMoveRotation(this.center, Vec3.ZERO, 0.0f, 0.0f), Relative.ROTATION);
                return "complete";
            }
            if (drifted) {
                ++this.resyncs;
                p.connection.teleport(new PositionMoveRotation(goal, new Vec3(0.0, Cast.height(this.age + 1) - Cast.height(this.age), 0.0), 0.0f, 0.0f), Relative.ROTATION);
                p.resetFallDistance();
                Authority.log("event=resync id=%s age=%d drift=%.2f", this.id, this.age, -delta.y);
            } else {
                this.move(p, delta);
            }
            if (this.age % 10 == 0 && this.age != 220) {
                this.broadcast(server, false);
            }
            if (this.age == 220) {
                if (!this.demo && this.cfg.attackRadius > 0.0 && this.damage > 0.0) {
                    this.strike(p);
                }
                this.broadcast(server, false);
                Authority.log("event=impact id=%s age=%d test=%b hits=%d", this.id, this.age, this.demo, this.hits);
            }
            return null;
        }

        private static double ease(double x) {
            x = Math.clamp(x, 0.0, 1.0);
            return x * x * (3.0 - 2.0 * x);
        }

        private static double height(int age) {
            return 3.0 * (Cast.ease((double)age / 40.0) - Cast.ease((double)(age - 220) / 80.0));
        }

        private void move(ServerPlayer p, Vec3 delta) {
            p.connection.resetFlyingTicks();
            p.resetFallDistance();
            if (this.age > 43 && this.age < 220 && this.age % 10 != 0 && delta.lengthSqr() < 9.0E-4) {
                return;
            }
            Vec3 next = delta.scale(0.18).add(0.0, Cast.height(this.age + 1) - Cast.height(this.age), 0.0);
            if (next.lengthSqr() < 8.0E-6) {
                next = Vec3.ZERO;
            }
            p.setDeltaMovement(next);
            p.connection.send((Packet)new ClientboundSetEntityMotionPacket((Entity)p));
        }

        private boolean valid(ServerPlayer p, LivingEntity target) {
            OwnableEntity pet;
            if (target == p || !target.isAlive() || target.isRemoved() || target.isInvulnerable() || target.isSpectator() || p.isAlliedTo((Entity)target) || target.distanceToSqr(this.center) > this.cfg.attackRadius * this.cfg.attackRadius) {
                return false;
            }
            if (target instanceof ServerPlayer) {
                ServerPlayer other = (ServerPlayer)target;
                return this.cfg.pvp && p.level().isPvpAllowed() && !other.isCreative() && p.canHarmPlayer((Player)other);
            }
            return !(!(target instanceof Mob) || this.cfg.hostilesOnly && !(target instanceof Enemy) || target instanceof OwnableEntity && (pet = (OwnableEntity)target).getOwnerReference() != null);
        }

        private void strike(ServerPlayer p) {
            ServerLevel level = p.level();
            AABB bounds = new AABB(this.center, this.center).inflate(this.cfg.attackRadius);
            DamageSource source = level.damageSources().indirectMagic((Entity)p, (Entity)p);
            for (Entity entity : level.getEntities((Entity)p, bounds)) {
                LivingEntity target;
                if (!(entity instanceof LivingEntity) || !this.valid(p, target = (LivingEntity)entity) || !Mage.strike(p, target, source, this.damage, this.spell)) continue;
                ++this.hits;
                if (this.cfg.knockback <= 0.0 || !target.isAlive()) continue;
                Vec3 direction = target.position().subtract(this.center);
                double force = this.cfg.knockback * (1.0 - 0.65 * direction.length() / this.cfg.attackRadius);
                double horizontal = Math.max(0.001, direction.horizontalDistance());
                target.push(force * direction.x / horizontal, Math.min(0.85, 0.32 * force), force * direction.z / horizontal);
                target.hurtMarked = true;
            }
        }

        private static ClientboundSystemChatPacket packet(String body) {
            MutableComponent title = Component.literal((String)(body.startsWith("x|") ? "" : "\ucc3d\uc138 \uc774\uc804")).withStyle(style -> style.withInsertion(Authority.PREFIX + body));
            return new ClientboundSystemChatPacket((Component)title, true);
        }

        void broadcast(MinecraftServer server, boolean stop) {
            ClientboundSystemChatPacket remove = Cast.packet("x|" + this.id);
            ClientboundSystemChatPacket sync = stop ? null : Cast.packet("s|" + this.id + "|" + this.age + "|" + this.center.x + "|" + this.center.y + "|" + this.center.z + "|" + this.yaw + "|" + this.cfg.visualRadius + "|" + String.valueOf(this.owner));
            HashSet<UUID> present = new HashSet<UUID>();
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (!other.connection.isAcceptingMessages()) continue;
                UUID listener = other.getUUID();
                if (!stop && other.level().dimension().equals(this.dimension) && other.distanceToSqr(this.center) <= (double)this.cfg.visualRadius * (double)this.cfg.visualRadius) {
                    other.connection.send((Packet)sync);
                    present.add(listener);
                    continue;
                }
                if (!this.viewers.contains(listener)) continue;
                other.connection.send((Packet)remove);
            }
            this.viewers.clear();
            this.viewers.addAll(present);
        }

        void end(MinecraftServer server, String reason) {
            ServerPlayer current;
            ServerPlayer player = (ServerPlayer)this.original.get();
            if (player != null) {
                this.clear(player);
            }
            if ((current = server.getPlayerList().getPlayer(this.owner)) != null && current != player) {
                this.clear(current);
            }
            this.broadcast(server, true);
            if (!this.demo && this.age >= 220) {
                Mage.complete(current, this.cfg.cooldownSeconds);
            }
            double seconds = this.age > 1 ? (double)(System.nanoTime() - this.firstTick) / 1.0E9 : 0.0;
            Arrays.sort(this.samples, 0, this.age);
            double mean = this.age > 0 ? Arrays.stream(this.samples, 0, this.age).average().orElse(0.0) / 1000000.0 : 0.0;
            double p95 = this.age > 0 ? (double)this.samples[(int)Math.ceil(0.95 * (double)this.age) - 1] / 1000000.0 : 0.0;
            Authority.log("event=%s id=%s reason=%s ticks=%d wall_seconds=%.4f tps=%.3f mean_mspt=%.4f p95_mspt=%.4f mean_cast_us=%.2f hits=%d", reason.equals("complete") ? "finish" : "cancel", this.id, reason, this.age, seconds, seconds > 0.0 ? (double)(this.age - 1) / seconds : 0.0, mean, p95, (double)this.workNanos / (1000.0 * (double)Math.max(1, this.age)), this.hits);
        }

        private void clear(ServerPlayer p) {
            AttributeInstance gravity = p.getAttribute(Attributes.GRAVITY);
            if (gravity != null && this.lift.equals((Object)gravity.getModifier(this.lift.id()))) {
                gravity.removeModifier(this.lift);
            }
            p.resetFallDistance();
        }
    }
}

