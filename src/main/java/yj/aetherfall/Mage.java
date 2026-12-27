package yj.aetherfall;

import static com.mojang.brigadier.arguments.StringArgumentType.*;
import static net.minecraft.commands.Commands.*;
import static yj.aetherfall.MageNet.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.storage.LevelResource;

public final class Mage {
  static final Map<ServerLevel, Battlefield> worlds = new IdentityHashMap<>();
  static final Map<UUID, Grimoire.Book> books = new HashMap<>();
  static final Map<UUID, ServerLevel> dimensions = new HashMap<>();
  static final Map<UUID, Integer> inputs = new HashMap<>();
  static final Set<UUID> known = new HashSet<>();
  static Grimoire rules;
  static Path save;
  static int ticks;

  static void install() {
    PayloadTypeRegistry.serverboundPlay().register(Input.TYPE, Input.CODEC);
    PayloadTypeRegistry.clientboundPlay().register(Status.TYPE, Status.CODEC);
    PayloadTypeRegistry.clientboundPlay().register(Frame.TYPE, Frame.CODEC);
    ServerPlayNetworking.registerGlobalReceiver(Input.TYPE, (m, c) -> input(c.player(), m.code()));
    ServerLifecycleEvents.SERVER_STARTING.register(
        server -> {
          clear();
          ticks = 0;
          rules = Grimoire.load(server.getServerDirectory().resolve("config"));
          save = server.getWorldPath(LevelResource.ROOT).resolve("aetherfall/mage");
        });
    ServerLifecycleEvents.SERVER_STOPPING.register(server -> books.forEach(Mage::persist));
    ServerLifecycleEvents.SERVER_STOPPED.register(server -> clear());
    ServerLevelEvents.UNLOAD.register((s, l) -> worlds.remove(l));
    ServerLivingEntityEvents.AFTER_DEATH.register(
        (entity, source) -> {
          if (entity instanceof ServerPlayer p) {
            var f = worlds.get(p.level());
            if (f != null) f.w.cancel(p.getUUID(), true);
            var b = books.get(p.getUUID());
            if (b != null) {
              b.mode = false;
              known.remove(p.getUUID());
            }
          }
        });
    ServerTickEvents.END_SERVER_TICK.register(Mage::tick);
    ServerPlayConnectionEvents.DISCONNECT.register(
        (listener, s) -> {
          UUID id = listener.player.getUUID();
          worlds.values().forEach(f -> f.leave(id));
          var b = books.remove(id);
          if (b != null) persist(id, b);
          dimensions.remove(id);
          known.remove(id);
          inputs.remove(id);
        });
    CommandRegistrationCallback.EVENT.register(
        (dispatcher, access, env) ->
            dispatcher.register(
                literal("mage")
                    .then(
                        literal("mode")
                            .executes(
                                ctx -> {
                                  input(ctx.getSource().getPlayerOrException(), "T");
                                  return 1;
                                }))
                    .then(
                        literal("cast")
                            .then(
                                argument("code", word())
                                    .executes(
                                        ctx -> {
                                          String code = getString(ctx, "code");
                                          if (Grimoire.valid(code) || code.equals("7")) {
                                            input(ctx.getSource().getPlayerOrException(), code);
                                            return 1;
                                          }
                                          return 0;
                                        })))
                    .then(
                        literal("equip")
                            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                            .executes(
                                ctx -> {
                                  ServerPlayer p = ctx.getSource().getPlayerOrException();
                                  if (Combat.score(p, "lv") < 1) {
                                    p.sendSystemMessage(Component.literal("초기화 후 다시 실행하세요"));
                                    return 0;
                                  }
                                  Combat.score(p, "job", 2);
                                  Combat.score(p, "equip", 1);
                                  p.sendSystemMessage(
                                      Component.literal("테스트용 마법사 전직 · 지급된 일식의눈을 들고 V"));
                                  return 1;
                                }))));
  }

  static void clear() {
    worlds.clear();
    books.clear();
    dimensions.clear();
    known.clear();
    inputs.clear();
  }

  static void persist(UUID id, Grimoire.Book b) {
    if (save == null) return;
    try {
      Files.createDirectories(save);
      Path tmp = save.resolve(id + ".new");
      try (var out = new DataOutputStream(Files.newOutputStream(tmp))) {
        out.writeInt(4);
        out.writeDouble(b.mana);
        out.writeInt(b.charge);
        out.writeBoolean(b.ignore);
        for (int k = 1; k <= 6; k++) {
          out.writeInt(b.cd[k]);
          out.writeInt(b.total[k]);
        }
        out.write(b.used.toByteArray());
      }
      Files.move(tmp, save.resolve(id + ".dat"), StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException e) {
      System.err.println("Mage save " + id + " " + e);
    }
  }

  static Grimoire.Book restore(UUID id) {
    var b = rules.new Book();
    Path f = save.resolve(id + ".dat");
    if (Files.exists(f))
      try (var in = new DataInputStream(Files.newInputStream(f))) {
        if (in.readInt() != 4) throw new IOException("Unexpected ledger version");
        b.mana = Math.clamp(in.readDouble(), 0, rules.maximum);
        b.charge = Math.clamp(in.readInt(), 0, rules.required);
        b.ignore = in.readBoolean();
        for (int k = 1; k <= 6; k++) {
          b.cd[k] = in.readInt();
          b.total[k] = in.readInt();
        }
        b.used.or(BitSet.valueOf(in.readNBytes(200)));
      } catch (IOException e) {
        System.err.println("Mage read " + id + " " + e);
        return rules.new Book();
      }
    return b;
  }

  static boolean equipped(ServerPlayer p) {
    return p != null
        && p.isAlive()
        && !p.isSpectator()
        && Combat.score(p, "job") == 2
        && Aetherfall.id(p.getMainHandItem()) == 2
        && Armory.tier(p.getMainHandItem()) <= Armory.rank(p, 2);
  }

  static Battlefield world(ServerPlayer p) {
    UUID id = p.getUUID();
    ServerLevel old = dimensions.put(id, p.level());
    if (old != null && old != p.level()) {
      if (worlds.containsKey(old)) worlds.get(old).leave(id);
      known.remove(id);
    }
    Battlefield f = worlds.computeIfAbsent(p.level(), l -> new Battlefield(l, rules));
    f.heroes.put(id, p);
    return f;
  }

  static void input(ServerPlayer p, String code) {
    UUID id = p.getUUID();
    if (!equipped(p)) {
      if (code.equals("T")) p.sendOverlayMessage(Component.literal("마법사 직업과 전용 무기가 필요합니다"));
      return;
    }
    if (inputs.merge(id, 1, Integer::sum) > 4) return;
    Grimoire.Book b = books.computeIfAbsent(id, Mage::restore);
    Battlefield f = world(p);
    f.w.users.put(id, b);
    switch (code) {
      case "T" -> {
        b.mode = !b.mode;
        status(p, b.mode ? "재귀영창  ·  전투 모드" : "전투 모드 종료", "", true);
      }
      case "I" -> {
        b.ignore = !b.ignore;
        status(p, b.ignore ? "타인 전개물 무시" : "타인 전개물 허용", "", false);
      }
      case "7" -> ultimate(p);
      default -> {
        if (!Grimoire.valid(code) || !b.mode) return;
        String err = genesis.Authority.busy(p) ? "창세 이전 진행 중" : f.w.cast(id, b, code);
        status(p, err, err.isEmpty() ? "" : code, false);
      }
    }
  }

  public static int ultimate(ServerPlayer p) {
    if (!equipped(p)) return 0;
    var b = books.get(p.getUUID());
    if (b == null || !b.mode || b.charge < rules.required) {
      p.sendOverlayMessage(Component.literal("전투 모드 · 창세 이전 " + rules.required + "점 필요"));
      return 0;
    }
    if (genesis.Authority.castCharged(p) != 1) return 0;
    b.consume();
    persist(p.getUUID(), b);
    status(p, "", "", false);
    return 1;
  }

  public static boolean frozen(ServerLevel l, UUID id) {
    Battlefield f = worlds.get(l);
    return f != null && f.w.frozen.containsKey(id);
  }

  static void status(ServerPlayer p, String msg, String retry, boolean rulesSync) {
    var b = books.get(p.getUUID());
    if (b == null || p.isRemoved()) return;
    int[] cd = Arrays.copyOf(b.cd, 8), total = Arrays.copyOf(b.total, 8);
    cd[7] = genesis.Authority.cooldown(p);
    total[7] = cd[7];
    int next = 0;
    Battlefield f = worlds.get(p.level());
    if (f != null)
      for (var c : f.w.casts)
        if (c.owner.equals(p.getUUID()))
          for (var e : c.queue)
            if (e.trigger == ArcaneWorld.Trigger.DEPLOY && (next == 0 || next > e.at - f.w.now))
              next = Math.max(1, e.at - f.w.now);
    var s =
        new Status(
            b.mode,
            b.ignore,
            (float) b.mana,
            b.charge,
            cd,
            total,
            (BitSet) b.used.clone(),
            rulesSync ? rules.wire : "",
            msg,
            retry,
            next);
    Aetherfall.send(p, s);
  }

  static void penalty(
      ServerPlayer p, net.minecraft.core.Holder<Attribute> key, boolean on, double amount) {
    AttributeInstance attr = p.getAttribute(key);
    if (attr == null) return;
    var id = Aetherfall.at("mage");
    if (!on) {
      if (attr.hasModifier(id)) attr.removeModifier(id);
      return;
    }
    if (!attr.hasModifier(id)) {
      attr.addTransientModifier(
          new AttributeModifier(id, -amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
      if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }
  }

  static void tick(MinecraftServer s) {
    ticks++;
    inputs.clear();
    genesis.Authority.tick(s);
    for (ServerPlayer p : s.getPlayerList().getPlayers()) {
      UUID id = p.getUUID();
      boolean mage = Combat.score(p, "job") == 2;
      Grimoire.Book b = books.get(id);
      if (!mage && b == null && worlds.isEmpty()) continue;
      if (mage || b != null) {
        penalty(p, Attributes.MAX_HEALTH, mage, rules.d("mage.healthPenalty"));
        penalty(p, Attributes.ARMOR, mage, rules.d("mage.armourPenalty"));
      }
      if (mage && b == null) b = books.computeIfAbsent(id, Mage::restore);
      if (b == null) {
        if (dimensions.containsKey(id)) world(p);
        continue;
      }
      Battlefield f = world(p);
      f.w.users.put(id, b);
      b.tick();
      if (!equipped(p) && b.mode) {
        b.mode = false;
        status(p, "", "", false);
      }
      if (mage) {
        if (Combat.score(p, "mp") != (int) b.mana) Combat.score(p, "mp", (int) b.mana);
        if (Combat.score(p, "max") != rules.maximum) Combat.score(p, "max", rules.maximum);
        boolean first = known.add(id);
        if (first || ticks % 4 == 0 && b.mode) status(p, "", "", first);
      } else known.remove(id);
      if (ticks % 400 == 0) persist(id, b);
    }
    for (var f : worlds.values()) {
      f.heroes
          .keySet()
          .removeIf(
              id -> {
                var player = s.getPlayerList().getPlayer(id);
                if (player != null && player.level() == f.level) return false;
                f.w.cancel(id, false);
                f.viewing.remove(id);
                return true;
              });
      f.tick();
      if (Boolean.getBoolean("aetherfall.metrics") && ticks % 100 == 0) {
        System.out.printf(
            Locale.ROOT,
            "[Mage] tick=%d serverMSPT=%.3f magicMSPT=%.4f frames=%d payload=%d heapMiB=%d%n",
            ticks,
            s.getAverageTickTimeNanos() / 1e6,
            f.simNanos / 1e8,
            f.sent,
            f.bytes,
            (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20);
        f.simNanos = f.sent = f.bytes = 0;
      }
    }
  }
}
