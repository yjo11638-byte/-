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
    PayloadTypeRegistry.clientboundPlay().register(Ranks.TYPE, Ranks.CODEC);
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
            if (f != null) { f.w.cancel(p.getUUID(), true); f.impact.clear(p.getUUID()); }
            var b = books.get(p.getUUID());
            if (b != null) {
              b.mode = false;
              b.surge = 0;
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
    CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> registerMage(dispatcher));
    // Some integrated class packs replace the Commands constructor. Check the dispatcher
    // that is actually in use, including newly built data-pack dispatchers.
    ServerLifecycleEvents.SERVER_STARTED.register(Mage::ensureCommands);
    ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((s, resources, success) -> {
      if (success && ensureCommands(s))
        for (var p : s.getPlayerList().getPlayers()) s.getCommands().sendCommands(p);
    });
  }

  static boolean ensureCommands(MinecraftServer server) {
    var commands=server.getCommands();
    var dispatcher=commands.getDispatcher();
    var root=dispatcher.getRoot();
    var mage=root.getChild("mage");
    var ultimate=root.getChild("genesis");
    boolean needMage=mage==null || mage.getChild("stats")==null || mage.getChild("fill")==null;
    boolean needGenesis=ultimate==null || ultimate.getChild("fill")==null;
    if(needMage)registerMage(dispatcher);
    if(needGenesis)genesis.Authority.register(commands);
    if(needMage||needGenesis)System.out.println("[Mage] Installed missing command branches mage="+needMage+" genesis="+needGenesis);
    return needMage||needGenesis;
  }

  static void registerMage(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher) {
    dispatcher.register(
                literal("mage")
                    .then(fillCommand())
                    .then(MageRanks.stats())
                    .then(MageRanks.grant())
                    .then(MageRanks.invest())
                    .then(MageRanks.refund())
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
                                })));
  }

  public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> fillCommand() {
    return literal("fill").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
        .executes(ctx -> fill(ctx.getSource().getPlayerOrException()))
        .then(argument("player",net.minecraft.commands.arguments.EntityArgument.player())
            .executes(ctx -> fill(net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx,"player"))));
  }

  static int fill(ServerPlayer p) {
    if (!p.isAlive() || Combat.score(p,"job") != 2 || genesis.Authority.busy(p)) {
      p.sendSystemMessage(Component.literal("생존 중인 마법사가 시전을 마친 뒤에 충전할 수 있습니다."));
      return 0;
    }
    var b=books.computeIfAbsent(p.getUUID(), Mage::restore);
    b.charge=rules.required;
    persist(p.getUUID(),b);
    status(p,"제네시스 완충 · "+b.charge+"점","",true);
    p.sendSystemMessage(Component.literal("제네시스 "+b.charge+" / "+rules.required+"  ·  일식의눈 전투 모드에서 7번"));
    return 1;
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
        out.writeInt(5);
        out.writeDouble(b.mana);
        out.writeInt(b.charge);
        out.writeBoolean(b.ignore);
        for (int k = 1; k <= 6; k++) {
          out.writeInt(b.cd[k]);
          out.writeInt(b.total[k]);
        }
        b.growth.save(out);
        out.writeInt(b.surge);
        out.writeInt(b.ultimateCd);
        out.writeInt(b.ultimateTotal);
        out.writeInt(b.lock);
        for (double v : b.progress) out.writeDouble(v);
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
        int version = in.readInt();
        if (version != 4 && version != 5) throw new IOException("Unexpected ledger version");
        double mana = in.readDouble();
        b.charge = Math.clamp(in.readInt(), 0, rules.required);
        b.ignore = in.readBoolean();
        for (int k = 1; k <= 6; k++) {
          b.cd[k] = in.readInt();
          b.total[k] = in.readInt();
        }
        if (version == 4) {
          Path copy = save.resolve(id + ".v4.bak");
          try {
            if (!Files.exists(copy)) Files.copy(f, copy);
          } catch (IOException e) {
            System.err.println("Mage v4 backup " + id + " " + e);
          }
        }
        if (version == 5) {
          b.growth.load(in);
          b.surge = in.readInt();
          b.ultimateCd = in.readInt();
          b.ultimateTotal = in.readInt();
          b.lock = in.readInt();
          for (int i = 0; i < b.progress.length; i++) b.progress[i] = in.readDouble();
        }
        b.mana = Math.clamp(mana, 0, b.capacity());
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
    // The stats command is also usable without a wand. A read-only refresh must
    // not attach the player to a battlefield or change their combat mode.
    if (code.equals("N") || code.equals("M")) {
      if (inputs.merge(id, 1, Integer::sum) <= 4 && Combat.score(p, "job") == 2 && p.isAlive())
        MageRanks.show(p,books.computeIfAbsent(id, Mage::restore),code.equals("M"),"");
      return;
    }
    if (!equipped(p)) {
      if (code.equals("T")) p.sendOverlayMessage(Component.literal("마법사 직업과 전용 무기가 필요합니다"));
      return;
    }
    if (inputs.merge(id, 1, Integer::sum) > 4) return;
    Grimoire.Book b = books.computeIfAbsent(id, Mage::restore);
    Battlefield f = world(p);
    f.w.users.put(id, b);
    b.power = power(p);
    switch (code) {
      case "T" -> {
        b.mode = !b.mode;
        String on = "재귀영창  ·  전투 모드  ·  주문력 " + Math.round(100 * b.power);
        status(p, b.mode ? on : "전투 모드 종료", "", true);
      }
      case "I" -> {
        b.ignore = !b.ignore;
        status(p, b.ignore ? "타인 전개물 무시" : "타인 전개물 허용", "", false);
      }
      case "7" -> ultimate(p);
      default -> {
        if (!Grimoire.valid(code) || !b.mode) return;
        String err = genesis.Authority.busy(p) ? "창세 이전 진행 중" : f.w.cast(id, b, code);
          if (err.isEmpty()) f.gesture(p, code);
        status(p, err, err.isEmpty() ? "" : code, false);
      }
    }
  }

  /** Level, intelligence and weapon rank of the caster. */
  static double power(ServerPlayer p) {
    var b = books.get(p.getUUID());
    return (b == null ? 1 : b.growth.power) * rules.power(
        Combat.score(p, "lv"), Combat.score(p, "int"), Armory.tier(p.getMainHandItem()));
  }

  public static int ultimate(ServerPlayer p) {
    if (!equipped(p)) return 0;
    var b = books.get(p.getUUID());
    if (b == null || !b.mode || b.charge < rules.required) {
      p.sendOverlayMessage(Component.literal("전투 모드 · 창세 이전 " + rules.required + "점 필요"));
      return 0;
    }
    if (genesis.Authority.busy(p)) return 0;
    // Snapshot the 50-point multiplier before clearing this generation.
    double damage = b.boost() * power(p) * (1 - rules.d("resist.magic"));
    if (genesis.Authority.castCharged(p, damage) != 1) return 0;
    b.consume();
    if (b.surge > 0) b.surge();
    persist(p.getUUID(), b);
    status(p, "", "", false);
    return 1;
  }

  public static double ultimateBase() { return rules.d("ultimate.damage"); }

  public static int cooldown(ServerPlayer p) {
    var b = books.get(p.getUUID());
    return b == null ? 0 : b.ultimateCd;
  }

  public static Impact.Spell ultimateSpell(ServerPlayer p, double scale) {
    var b = books.get(p.getUUID());
    return new Impact.Spell(scale, b != null && b.surge > 0);
  }

  public static boolean strike(ServerPlayer p, net.minecraft.world.entity.LivingEntity target,
      net.minecraft.world.damagesource.DamageSource source, double damage, Impact.Spell spell) {
    return world(p).impact.hit(p, target, source, damage, spell, 1 << 6);
  }

  public static void complete(ServerPlayer p, int seconds) {
    if (p == null) return;
    var b = books.get(p.getUUID());
    if (b == null) return;
    b.ultimateCd = b.ultimateTotal = seconds * 20;
    afterglow(p);
    persist(p.getUUID(), b);
  }

  /** What stays after the light has gone. Called when an ultimate has struck and is over. */
  public static void afterglow(ServerPlayer p) {
    var b = p == null ? null : books.get(p.getUUID());
    if (b == null || !p.isAlive() || Combat.score(p, "job") != 2) return;
    b.surge();
    status(p, b.surge > 0 ? "마력 과부하 " + (b.surge + 19) / 20 + "초  ·  " + rules.surge() : "", "", false);
  }

  /** The factor for what a player, or a servant of a player, does to an enemy that has been weakened. */
  public static float frailty(ServerLevel l, net.minecraft.world.entity.LivingEntity m, net.minecraft.world.damagesource.DamageSource source) {
    Battlefield f = worlds.get(l);
    if (f == null || f.w.weak.isEmpty() || source.is(Battlefield.WOUND) || !friend(source.getEntity())) return 1;
    return (float) f.w.frailty(m.getUUID());
  }

  private static boolean friend(net.minecraft.world.entity.Entity e) {
    if (e == null) return false;
    var tags = e.entityTags();
    return e instanceof ServerPlayer
        || e instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwner() instanceof net.minecraft.world.entity.player.Player
        || tags.contains("afSummon") || tags.contains("afMinion") || tags.contains("afSummoned");
  }

  /** Health that an enemy has really lost. What came back is not kept again. */
  static void wounded(net.minecraft.world.entity.LivingEntity m, net.minecraft.world.damagesource.DamageSource source, float lost) {
    if (!(lost > 0) || !(m.level() instanceof ServerLevel l) || source.is(Battlefield.WOUND)) return;
    Battlefield f = worlds.get(l);
    if (f != null) f.w.wounded(m.getUUID(), lost);
  }

  public static boolean frozen(ServerLevel l, UUID id) {
    Battlefield f = worlds.get(l);
    return f != null && f.w.frozen.containsKey(id);
  }

  static void status(ServerPlayer p, String msg, String retry, boolean rulesSync) {
    var b = books.get(p.getUUID());
    if (b == null || p.isRemoved()) return;
    int[] cd = Arrays.copyOf(b.cd, 8), total = Arrays.copyOf(b.total, 8);
    for (int k = 1; k <= 6; k++) {
      cd[k] = b.remaining(k, cd[k]);
      total[k] = b.remaining(k, total[k]);
    }
    cd[7] = b.ultimateCd;
    total[7] = b.ultimateTotal;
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
            b.mana, b.capacity(), b.regen(),
            b.charge,
            cd,
            total,
            (BitSet) b.used.clone(),
            rulesSync ? rules.wire : "",
            msg,
            retry,
            next,
            b.surge);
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
      b.bonus = mage ? rules.d("mana.regenPerWis") / 20 * Math.max(0, Combat.score(p, "wis")) : 0;
      if (s.tickRateManager().runsNormally() && !s.isPaused()) b.tick();
      if (!equipped(p) && b.mode) {
        b.mode = false;
        status(p, "", "", false);
      }
      if (mage) {
        if (Combat.score(p, "mp") != (int) b.mana) Combat.score(p, "mp", (int) b.mana);
        if (Combat.score(p, "max") != (int)b.capacity()) Combat.score(p, "max", (int)b.capacity());
        if (b.earned>0 && ticks%10==0) {
          String message="전용 포인트 +"+b.earned+"  ·  /mage stats";
          b.earned=0;
          p.sendOverlayMessage(Component.literal(message));
          MageRanks.show(p,b,false,message);
          persist(id,b);
        }
        boolean first = known.add(id);
        if (first || ticks % 4 == 0 && b.mode) status(p, "", "", first);
      } else if (known.remove(id)) {
        // A job change must not carry mana, pending echoes or an aura to another class.
        f.leave(id);
        b.surge = 0;
        int original = 100 + 5 * Combat.score(p, "vit");
        if (Combat.score(p, "max") == (int)b.capacity()) Combat.score(p, "max", original);
        if (Combat.score(p, "mp") > original) Combat.score(p, "mp", original);
        persist(id,b);
      }
      if (ticks % 400 == 0) persist(id, b);
    }
    genesis.Authority.tick(s);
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
