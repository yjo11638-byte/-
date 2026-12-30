/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import genesis.Authority;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileAttribute;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.storage.LevelResource;
import yj.aetherfall.Aetherfall;
import yj.aetherfall.ArcaneWorld;
import yj.aetherfall.Armory;
import yj.aetherfall.Battlefield;
import yj.aetherfall.Combat;
import yj.aetherfall.Four;
import yj.aetherfall.Grimoire;
import yj.aetherfall.Impact;
import yj.aetherfall.MageNet;
import yj.aetherfall.MageRanks;

public final class Mage {
    static final Map<ServerLevel, Battlefield> worlds = new IdentityHashMap<ServerLevel, Battlefield>();
    static final Map<UUID, Grimoire.Book> books = new HashMap<UUID, Grimoire.Book>();
    static final Map<UUID, ServerLevel> dimensions = new HashMap<UUID, ServerLevel>();
    static final Map<UUID, Integer> inputs = new HashMap<UUID, Integer>();
    static final Set<UUID> known = new HashSet<UUID>();
    static Grimoire rules;
    static Path save;
    static int ticks;

    static void install() {
        PayloadTypeRegistry.serverboundPlay().register(MageNet.Input.TYPE, MageNet.Input.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MageNet.Status.TYPE, MageNet.Status.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MageNet.Ranks.TYPE, MageNet.Ranks.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MageNet.Frame.TYPE, MageNet.Frame.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MageNet.Input.TYPE, (m, c) -> Mage.input(c.player(), m.code()));
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            Mage.clear();
            ticks = 0;
            rules = Grimoire.load(server.getServerDirectory().resolve("config"));
            save = server.getWorldPath(LevelResource.ROOT).resolve("aetherfall/mage");
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> books.forEach(Mage::persist));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Mage.clear());
        ServerLevelEvents.UNLOAD.register((s, l) -> worlds.remove(l));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer) {
                Grimoire.Book b;
                ServerPlayer p = (ServerPlayer)entity;
                Battlefield f = worlds.get(p.level());
                if (f != null) {
                    f.w.cancel(p.getUUID(), true);
                    f.impact.clear(p.getUUID());
                }
                if ((b = books.get(p.getUUID())) != null) {
                    b.mode = false;
                    b.surge = 0;
                    known.remove(p.getUUID());
                }
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(Mage::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((listener, s) -> {
            UUID id = listener.player.getUUID();
            worlds.values().forEach(f -> f.leave(id));
            Grimoire.Book b = books.remove(id);
            if (b != null) {
                Mage.persist(id, b);
            }
            dimensions.remove(id);
            known.remove(id);
            inputs.remove(id);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> Mage.registerMage((CommandDispatcher<CommandSourceStack>)dispatcher));
        ServerLifecycleEvents.SERVER_STARTED.register(Mage::ensureCommands);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((s, resources, success) -> {
            if (success && Mage.ensureCommands(s)) {
                for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                    s.getCommands().sendCommands(p);
                }
            }
        });
    }

    static boolean ensureCommands(MinecraftServer server) {
        boolean needGenesis;
        Commands commands = server.getCommands();
        CommandDispatcher dispatcher = commands.getDispatcher();
        RootCommandNode root = dispatcher.getRoot();
        CommandNode mage = root.getChild("mage");
        CommandNode ultimate = root.getChild("genesis");
        boolean needMage = mage == null || mage.getChild("stats") == null || mage.getChild("fill") == null;
        boolean bl = needGenesis = ultimate == null || ultimate.getChild("fill") == null;
        if (needMage) {
            Mage.registerMage((CommandDispatcher<CommandSourceStack>)dispatcher);
        }
        if (needGenesis) {
            Authority.register(commands);
        }
        if (needMage || needGenesis) {
            System.out.println("[Mage] Installed missing command branches mage=" + needMage + " genesis=" + needGenesis);
        }
        return needMage || needGenesis;
    }

    static void registerMage(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal((String)"mage").then(Mage.fillCommand())).then(MageRanks.stats())).then(MageRanks.grant())).then(MageRanks.invest())).then(MageRanks.refund())).then(Commands.literal((String)"mode").executes(ctx -> {
            Mage.input(((CommandSourceStack)ctx.getSource()).getPlayerOrException(), "T");
            return 1;
        }))).then(Commands.literal((String)"cast").then(Commands.argument((String)"code", (ArgumentType)StringArgumentType.word()).executes(ctx -> {
            String code = StringArgumentType.getString((CommandContext)ctx, (String)"code");
            if (Grimoire.valid(code) || code.equals("7")) {
                Mage.input(((CommandSourceStack)ctx.getSource()).getPlayerOrException(), code);
                return 1;
            }
            return 0;
        })))).then(((LiteralArgumentBuilder)Commands.literal((String)"equip").requires((Predicate)Commands.hasPermission((PermissionCheck)Commands.LEVEL_GAMEMASTERS))).executes(ctx -> {
            ServerPlayer p = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
            if (Combat.score(p, "lv", new int[0]) < 1) {
                p.sendSystemMessage((Component)Component.literal((String)"\ucd08\uae30\ud654 \ud6c4 \ub2e4\uc2dc \uc2e4\ud589\ud558\uc138\uc694"));
                return 0;
            }
            Combat.score(p, "job", 2);
            Combat.score(p, "equip", 1);
            p.sendSystemMessage((Component)Component.literal((String)"\ud14c\uc2a4\ud2b8\uc6a9 \ub9c8\ubc95\uc0ac \uc804\uc9c1 \u00b7 \uc9c0\uae09\ub41c \uc77c\uc2dd\uc758\ub208\uc744 \ub4e4\uace0 V"));
            return 1;
        })));
    }

    public static LiteralArgumentBuilder<CommandSourceStack> fillCommand() {
        return (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal((String)"fill").requires((Predicate)Commands.hasPermission((PermissionCheck)Commands.LEVEL_GAMEMASTERS))).executes(ctx -> Mage.fill(((CommandSourceStack)ctx.getSource()).getPlayerOrException()))).then(Commands.argument((String)"player", (ArgumentType)EntityArgument.player()).executes(ctx -> Mage.fill(EntityArgument.getPlayer((CommandContext)ctx, (String)"player"))));
    }

    static int fill(ServerPlayer p) {
        if (!p.isAlive() || Combat.score(p, "job", new int[0]) != 2 || Authority.busy(p)) {
            p.sendSystemMessage((Component)Component.literal((String)"\uc0dd\uc874 \uc911\uc778 \ub9c8\ubc95\uc0ac\uac00 \uc2dc\uc804\uc744 \ub9c8\uce5c \ub4a4\uc5d0 \ucda9\uc804\ud560 \uc218 \uc788\uc2b5\ub2c8\ub2e4."));
            return 0;
        }
        Grimoire.Book b = books.computeIfAbsent(p.getUUID(), Mage::restore);
        b.charge = Mage.rules.required;
        Mage.persist(p.getUUID(), b);
        Mage.status(p, "\uc81c\ub124\uc2dc\uc2a4 \uc644\ucda9 \u00b7 " + b.charge + "\uc810", "", true);
        p.sendSystemMessage((Component)Component.literal((String)("\uc81c\ub124\uc2dc\uc2a4 " + b.charge + " / " + Mage.rules.required + "  \u00b7  \uc77c\uc2dd\uc758\ub208 \uc804\ud22c \ubaa8\ub4dc\uc5d0\uc11c 7\ubc88")));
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
        if (save == null) {
            return;
        }
        try {
            Files.createDirectories(save, new FileAttribute[0]);
            Path tmp = save.resolve(String.valueOf(id) + ".new");
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(tmp, new OpenOption[0]));){
                out.writeInt(5);
                out.writeDouble(b.mana);
                out.writeInt(b.charge);
                out.writeBoolean(b.ignore);
                for (int k = 1; k <= 6; ++k) {
                    out.writeInt(b.cd[k]);
                    out.writeInt(b.total[k]);
                }
                b.growth.save(out);
                out.writeInt(b.surge);
                out.writeInt(b.ultimateCd);
                out.writeInt(b.ultimateTotal);
                out.writeInt(b.lock);
                for (double v : b.progress) {
                    out.writeDouble(v);
                }
                out.write(b.used.toByteArray());
            }
            Files.move(tmp, save.resolve(String.valueOf(id) + ".dat"), StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException e) {
            System.err.println("Mage save " + String.valueOf(id) + " " + String.valueOf(e));
        }
    }

    static Grimoire.Book restore(UUID id) {
        Grimoire.Book b = new Grimoire.Book(rules);
        Path f = save.resolve(String.valueOf(id) + ".dat");
        if (Files.exists(f, new LinkOption[0])) {
            try (DataInputStream in = new DataInputStream(Files.newInputStream(f, new OpenOption[0]));){
                int version = in.readInt();
                if (version != 4 && version != 5) {
                    throw new IOException("Unexpected ledger version");
                }
                double mana = in.readDouble();
                b.charge = Math.clamp((long)in.readInt(), 0, Mage.rules.required);
                b.ignore = in.readBoolean();
                for (int k = 1; k <= 6; ++k) {
                    b.cd[k] = in.readInt();
                    b.total[k] = in.readInt();
                }
                if (version == 4) {
                    Path copy = save.resolve(String.valueOf(id) + ".v4.bak");
                    try {
                        if (!Files.exists(copy, new LinkOption[0])) {
                            Files.copy(f, copy, new CopyOption[0]);
                        }
                    }
                    catch (IOException e) {
                        System.err.println("Mage v4 backup " + String.valueOf(id) + " " + String.valueOf(e));
                    }
                }
                if (version == 5) {
                    b.growth.load(in);
                    b.surge = in.readInt();
                    b.ultimateCd = in.readInt();
                    b.ultimateTotal = in.readInt();
                    b.lock = in.readInt();
                    for (int i = 0; i < b.progress.length; ++i) {
                        b.progress[i] = in.readDouble();
                    }
                }
                b.mana = Math.clamp(mana, 0.0, b.capacity());
                b.used.or(BitSet.valueOf(in.readNBytes(200)));
            }
            catch (IOException e) {
                System.err.println("Mage read " + String.valueOf(id) + " " + String.valueOf(e));
                return new Grimoire.Book(rules);
            }
        }
        return b;
    }

    static boolean equipped(ServerPlayer p) {
        return p != null && p.isAlive() && !p.isSpectator() && Combat.score(p, "job", new int[0]) == 2 && Aetherfall.id(p.getMainHandItem()) == 2 && Armory.tier(p.getMainHandItem()) <= Armory.rank(p, 2);
    }

    static Battlefield world(ServerPlayer p) {
        UUID id = p.getUUID();
        ServerLevel old = dimensions.put(id, p.level());
        if (old != null && old != p.level()) {
            if (worlds.containsKey(old)) {
                worlds.get(old).leave(id);
            }
            known.remove(id);
        }
        Battlefield f = worlds.computeIfAbsent(p.level(), l -> new Battlefield((ServerLevel)l, rules));
        f.heroes.put(id, p);
        return f;
    }

    static void input(ServerPlayer p, String code) {
        UUID id = p.getUUID();
        if (code.equals("N") || code.equals("M")) {
            if (inputs.merge(id, 1, Integer::sum) <= 4 && Combat.score(p, "job", new int[0]) == 2 && p.isAlive()) {
                MageRanks.show(p, books.computeIfAbsent(id, Mage::restore), code.equals("M"), "");
            }
            return;
        }
        if (!Mage.equipped(p)) {
            if (code.equals("T")) {
                p.sendOverlayMessage((Component)Component.literal((String)"\ub9c8\ubc95\uc0ac \uc9c1\uc5c5\uacfc \uc804\uc6a9 \ubb34\uae30\uac00 \ud544\uc694\ud569\ub2c8\ub2e4"));
            }
            return;
        }
        if (inputs.merge(id, 1, Integer::sum) > 4) {
            return;
        }
        Grimoire.Book b = books.computeIfAbsent(id, Mage::restore);
        Battlefield f = Mage.world(p);
        f.w.users.put(id, b);
        b.power = Mage.power(p);
        switch (code) {
            case "T": {
                b.mode = !b.mode;
                String on = "\uc7ac\uadc0\uc601\ucc3d  \u00b7  \uc804\ud22c \ubaa8\ub4dc  \u00b7  \uc8fc\ubb38\ub825 " + Math.round(100.0 * b.power);
                Mage.status(p, (String)(b.mode ? on : "\uc804\ud22c \ubaa8\ub4dc \uc885\ub8cc"), "", true);
                break;
            }
            case "I": {
                b.ignore = !b.ignore;
                Mage.status(p, b.ignore ? "\ud0c0\uc778 \uc804\uac1c\ubb3c \ubb34\uc2dc" : "\ud0c0\uc778 \uc804\uac1c\ubb3c \ud5c8\uc6a9", "", false);
                break;
            }
            case "7": {
                Mage.ultimate(p);
                break;
            }
            default: {
                String err;
                if (!Grimoire.valid(code) || !b.mode) {
                    return;
                }
                String string = err = Authority.busy(p) ? "\ucc3d\uc138 \uc774\uc804 \uc9c4\ud589 \uc911" : f.w.cast(id, b, code);
                if (err.isEmpty()) {
                    f.gesture(p, code);
                }
                Mage.status(p, err, err.isEmpty() ? "" : code, false);
            }
        }
    }

    static double power(ServerPlayer p) {
        Grimoire.Book b = books.get(p.getUUID());
        return (b == null ? 1.0 : b.growth.power) * rules.power(Combat.score(p, "lv", new int[0]), Combat.score(p, "int", new int[0]), Armory.tier(p.getMainHandItem()));
    }

    public static int castAfterPromotion(ServerPlayer p) {
        if (!Mage.equipped(p)) {
            return 0;
        }
        Grimoire.Book b = books.get(p.getUUID());
        if (b == null || !b.mode || b.charge < Mage.rules.required) {
            p.sendOverlayMessage((Component)Component.literal((String)("\uc804\ud22c \ubaa8\ub4dc \u00b7 \ucc3d\uc138 \uc774\uc804 " + Mage.rules.required + "\uc810 \ud544\uc694")));
            return 0;
        }
        if (Authority.busy(p)) {
            return 0;
        }
        double damage = b.boost() * Mage.power(p) * (1.0 - rules.d("resist.magic"));
        if (Authority.castCharged(p, damage) != 1) {
            return 0;
        }
        b.consume();
        if (b.surge > 0) {
            b.surge();
        }
        Mage.persist(p.getUUID(), b);
        Mage.status(p, "", "", false);
        return 1;
    }

    public static double ultimateBase() {
        return rules.d("ultimate.damage");
    }

    public static int cooldown(ServerPlayer p) {
        Grimoire.Book b = books.get(p.getUUID());
        return b == null ? 0 : b.ultimateCd;
    }

    public static Impact.Spell ultimateSpell(ServerPlayer p, double scale) {
        Grimoire.Book b = books.get(p.getUUID());
        return new Impact.Spell(scale, b != null && b.surge > 0);
    }

    public static boolean strike(ServerPlayer p, LivingEntity target, DamageSource source, double damage, Impact.Spell spell) {
        return Mage.world((ServerPlayer)p).impact.hit(p, target, source, damage, spell, 64);
    }

    public static void complete(ServerPlayer p, int seconds) {
        if (p == null) {
            return;
        }
        Grimoire.Book b = books.get(p.getUUID());
        if (b == null) {
            return;
        }
        b.ultimateCd = b.ultimateTotal = seconds * 20;
        Mage.afterglow(p);
        Mage.persist(p.getUUID(), b);
    }

    public static void afterglow(ServerPlayer p) {
        Grimoire.Book b;
        Grimoire.Book book = b = p == null ? null : books.get(p.getUUID());
        if (b == null || !p.isAlive() || Combat.score(p, "job", new int[0]) != 2) {
            return;
        }
        b.surge();
        Mage.status(p, (String)(b.surge > 0 ? "\ub9c8\ub825 \uacfc\ubd80\ud558 " + (b.surge + 19) / 20 + "\ucd08  \u00b7  " + rules.surge() : ""), "", false);
    }

    public static boolean frozen(ServerLevel l, UUID id) {
        Battlefield f = worlds.get(l);
        return f != null && f.w.frozen.containsKey(id);
    }

    static void status(ServerPlayer p, String msg, String retry, boolean rulesSync) {
        Grimoire.Book b = books.get(p.getUUID());
        if (b == null || p.isRemoved()) {
            return;
        }
        int[] cd = Arrays.copyOf(b.cd, 8);
        int[] total = Arrays.copyOf(b.total, 8);
        for (int k = 1; k <= 6; ++k) {
            cd[k] = b.remaining(k, cd[k]);
            total[k] = b.remaining(k, total[k]);
        }
        cd[7] = b.ultimateCd;
        total[7] = b.ultimateTotal;
        int next = 0;
        Battlefield f = worlds.get(p.level());
        if (f != null) {
            for (ArcaneWorld.Cast c : f.w.casts) {
                if (!c.owner.equals(p.getUUID())) continue;
                for (ArcaneWorld.Event e : c.queue) {
                    if (e.trigger != ArcaneWorld.Trigger.DEPLOY || next != 0 && next <= e.at - f.w.now) continue;
                    next = Math.max(1, e.at - f.w.now);
                }
            }
        }
        MageNet.Status s = new MageNet.Status(b.mode, b.ignore, b.mana, b.capacity(), b.regen(), b.charge, cd, total, (BitSet)b.used.clone(), rulesSync ? Mage.rules.wire : "", msg, retry, next, b.surge);
        Aetherfall.send(p, s);
    }

    static void penalty(ServerPlayer p, Holder<Attribute> key, boolean on, double amount) {
        AttributeInstance attr = p.getAttribute(key);
        if (attr == null) {
            return;
        }
        Identifier id = Aetherfall.at("mage");
        if (!on) {
            if (attr.hasModifier(id)) {
                attr.removeModifier(id);
            }
            return;
        }
        if (!attr.hasModifier(id)) {
            attr.addTransientModifier(new AttributeModifier(id, -amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            if (p.getHealth() > p.getMaxHealth()) {
                p.setHealth(p.getMaxHealth());
            }
        }
    }

    static void tick(MinecraftServer s) {
        ++ticks;
        inputs.clear();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            UUID id2 = p.getUUID();
            boolean mage = Combat.score(p, "job", new int[0]) == 2;
            Grimoire.Book b = books.get(id2);
            if (!mage && b == null && worlds.isEmpty()) continue;
            if (mage || b != null) {
                Mage.penalty(p, (Holder<Attribute>)Attributes.MAX_HEALTH, mage, rules.d("mage.healthPenalty"));
                Mage.penalty(p, (Holder<Attribute>)Attributes.ARMOR, mage, rules.d("mage.armourPenalty"));
            }
            if (mage && b == null) {
                b = books.computeIfAbsent(id2, Mage::restore);
            }
            if (b == null) {
                if (!dimensions.containsKey(id2)) continue;
                Mage.world(p);
                continue;
            }
            Battlefield f = Mage.world(p);
            f.w.users.put(id2, b);
            Four.bonus(b, mage ? rules.d("mana.regenPerWis") / 20.0 * (double)Math.max(0, Combat.score(p, "wis", new int[0])) : 0.0, p);
            if (s.tickRateManager().runsNormally() && !s.isPaused()) {
                b.tick();
            }
            if (!Mage.equipped(p) && b.mode) {
                b.mode = false;
                Mage.status(p, "", "", false);
            }
            if (mage) {
                boolean first;
                if (Combat.score(p, "mp", new int[0]) != (int)b.mana) {
                    Combat.score(p, "mp", (int)b.mana);
                }
                if (Combat.score(p, "max", new int[0]) != (int)b.capacity()) {
                    Combat.score(p, "max", (int)b.capacity());
                }
                if (b.earned > 0L && ticks % 10 == 0) {
                    String message = "\uc804\uc6a9 \ud3ec\uc778\ud2b8 +" + b.earned + "  \u00b7  /mage stats";
                    b.earned = 0L;
                    p.sendOverlayMessage((Component)Component.literal((String)message));
                    MageRanks.show(p, b, false, message);
                    Mage.persist(id2, b);
                }
                if ((first = known.add(id2)) || ticks % 4 == 0 && b.mode) {
                    Mage.status(p, "", "", first);
                }
            } else if (known.remove(id2)) {
                f.leave(id2);
                b.surge = 0;
                int original = 100 + 5 * Combat.score(p, "vit", new int[0]);
                if (Combat.score(p, "max", new int[0]) == (int)b.capacity()) {
                    Combat.score(p, "max", original);
                }
                if (Combat.score(p, "mp", new int[0]) > original) {
                    Combat.score(p, "mp", original);
                }
                Mage.persist(id2, b);
            }
            if (ticks % 400 != 0) continue;
            Mage.persist(id2, b);
        }
        Authority.tick(s);
        for (Battlefield f : worlds.values()) {
            f.heroes.keySet().removeIf(id -> {
                ServerPlayer player = s.getPlayerList().getPlayer(id);
                if (player != null && player.level() == f.level) {
                    return false;
                }
                f.w.cancel((UUID)id, false);
                f.viewing.remove(id);
                return true;
            });
            f.tick();
            if (!Boolean.getBoolean("aetherfall.metrics") || ticks % 100 != 0) continue;
            System.out.printf(Locale.ROOT, "[Mage] tick=%d serverMSPT=%.3f magicMSPT=%.4f frames=%d payload=%d heapMiB=%d%n", ticks, (double)s.getAverageTickTimeNanos() / 1000000.0, (double)f.simNanos / 1.0E8, f.sent, f.bytes, Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory() >> 20);
            f.bytes = 0L;
            f.sent = 0L;
            f.simNanos = 0L;
        }
    }

    public static int ultimate(ServerPlayer serverPlayer) {
        return Four.spell(serverPlayer);
    }
}

