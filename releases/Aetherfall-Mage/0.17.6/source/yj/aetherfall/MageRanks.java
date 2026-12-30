/*
 * Decompiled with CFR 0.152.
 */
package yj.aetherfall;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import genesis.Authority;
import java.math.BigInteger;
import java.util.StringJoiner;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import yj.aetherfall.Aetherfall;
import yj.aetherfall.Combat;
import yj.aetherfall.Grimoire;
import yj.aetherfall.Growth;
import yj.aetherfall.Mage;
import yj.aetherfall.MageNet;

final class MageRanks {
    MageRanks() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> stats() {
        return (LiteralArgumentBuilder)Commands.literal((String)"stats").executes(c -> MageRanks.apply(((CommandSourceStack)c.getSource()).getPlayerOrException(), "stats", "", ""));
    }

    static LiteralArgumentBuilder<CommandSourceStack> grant() {
        return (LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal((String)"grant").requires((Predicate)Commands.hasPermission((PermissionCheck)Commands.LEVEL_GAMEMASTERS))).then(Commands.argument((String)"player", (ArgumentType)EntityArgument.player()).then(Commands.argument((String)"points", (ArgumentType)StringArgumentType.word()).executes(c -> MageRanks.apply(EntityArgument.getPlayer((CommandContext)c, (String)"player"), "grant", "", StringArgumentType.getString((CommandContext)c, (String)"points")))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> invest() {
        LiteralArgumentBuilder result = Commands.literal((String)"invest");
        for (Growth.Stat stat : Growth.Stat.values()) {
            result.then(Commands.literal((String)stat.name()).then(Commands.argument((String)"points", (ArgumentType)StringArgumentType.word()).executes(c -> MageRanks.apply(((CommandSourceStack)c.getSource()).getPlayerOrException(), "invest", stat.name(), StringArgumentType.getString((CommandContext)c, (String)"points")))));
        }
        return result;
    }

    static LiteralArgumentBuilder<CommandSourceStack> refund() {
        return (LiteralArgumentBuilder)Commands.literal((String)"refund").executes(c -> MageRanks.apply(((CommandSourceStack)c.getSource()).getPlayerOrException(), "refund", "", ""));
    }

    static boolean locked(ServerPlayer p) {
        return Authority.busy(p) || Mage.worlds.values().stream().anyMatch(f -> f.inBattle(p.getUUID()));
    }

    static void show(ServerPlayer p, Grimoire.Book b, boolean open, String note) {
        Growth g = b.growth;
        StringJoiner values = new StringJoiner(" ");
        values.add(g.free.toString());
        for (Growth.Stat s : Growth.Stat.values()) {
            values.add(g.get(s).toString());
        }
        if (values.length() > 32000) {
            p.sendSystemMessage((Component)Component.literal((String)"\ub9e4\uc6b0 \ud070 \uc218\uce58\ub294 \uba85\ub839\uc5b4\ub85c \uad00\ub9ac\ud574 \uc8fc\uc138\uc694."));
            return;
        }
        Aetherfall.send(p, new MageNet.Ranks(open, values.toString(), note, g.stored, MageRanks.locked(p)));
    }

    static void reward(ServerPlayer p, boolean elite) {
        if (Combat.score(p, "job", new int[0]) != 2) {
            return;
        }
        Grimoire.Book b = Mage.books.get(p.getUUID());
        int n = Mage.rules.i(elite ? "growth.eliteKill" : "growth.kill");
        if (b == null || n <= 0) {
            return;
        }
        b.growth.free = b.growth.free.add(BigInteger.valueOf(n));
        b.earned += (long)n;
    }

    static int apply(ServerPlayer p, String op, String stat, String input) {
        if (Combat.score(p, "job", new int[0]) != 2) {
            return MageRanks.error(p, "\ub9c8\ubc95\uc0ac \uc804\uc6a9\uc785\ub2c8\ub2e4");
        }
        Grimoire.Book b = Mage.books.computeIfAbsent(p.getUUID(), Mage::restore);
        Growth g = b.growth;
        if (!op.equals("stats")) {
            if (!op.equals("grant") && MageRanks.locked(p)) {
                return MageRanks.error(p, "\uc804\ud22c\uc640 \ub0a8\uc740 \ub9c8\ubc95\uc774 \ub05d\ub09c \ub4a4 \ub2e4\uc2dc \uc2dc\ub3c4\ud558\uc138\uc694");
            }
            if (op.equals("refund")) {
                g.refund();
                b.mana = Math.min(b.mana, b.capacity());
                Mage.worlds.values().forEach(f -> f.impact.clear(p.getUUID()));
            } else {
                if (!input.matches("[0-9]+")) {
                    return MageRanks.error(p, "\uc591\uc758 \uc815\uc218\ub9cc \uc785\ub825\ud558\uc138\uc694");
                }
                BigInteger n = new BigInteger(input);
                if (n.signum() <= 0) {
                    return MageRanks.error(p, "1\uc810 \uc774\uc0c1 \uc785\ub825\ud558\uc138\uc694");
                }
                if (op.equals("grant")) {
                    g.free = g.free.add(n);
                } else if (!g.invest(Growth.Stat.valueOf(stat), n)) {
                    return MageRanks.error(p, "\uc804\uc6a9 \ud3ec\uc778\ud2b8 \ubd80\uc871");
                }
            }
            Mage.persist(p.getUUID(), b);
            Mage.status(p, "", "", true);
        }
        Object note = switch (op) {
            case "invest" -> Growth.Stat.valueOf((String)stat).title + " +" + input;
            case "refund" -> "\ubaa8\ub4e0 \uc804\uc6a9 \ud3ec\uc778\ud2b8\ub97c \ud68c\uc218\ud588\uc2b5\ub2c8\ub2e4.";
            case "grant" -> "\uc804\uc6a9 \ud3ec\uc778\ud2b8 +" + input;
            default -> "";
        };
        MageRanks.show(p, b, op.equals("stats"), (String)note);
        if (!((String)note).isEmpty()) {
            p.sendOverlayMessage((Component)Component.literal((String)note));
        }
        if (!ServerPlayNetworking.canSend((ServerPlayer)p, MageNet.Ranks.TYPE)) {
            p.sendSystemMessage((Component)Component.literal((String)g.describe()));
        }
        return 1;
    }

    private static int error(ServerPlayer p, String message) {
        Grimoire.Book b = Mage.books.get(p.getUUID());
        if (b != null) {
            MageRanks.show(p, b, false, message);
        }
        p.sendSystemMessage((Component)Component.literal((String)message));
        return 0;
    }
}

