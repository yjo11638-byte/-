package yj.aetherfall;

import static com.mojang.brigadier.arguments.StringArgumentType.*;
import static net.minecraft.commands.Commands.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.math.BigInteger;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class MageRanks {
  static LiteralArgumentBuilder<CommandSourceStack> stats() {
    return literal("stats").executes(c -> apply(c.getSource().getPlayerOrException(), "stats", "", ""));
  }

  static LiteralArgumentBuilder<CommandSourceStack> grant() {
    return literal("grant").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
        .then(argument("player", EntityArgument.player()).then(argument("points", word())
            .executes(c -> apply(EntityArgument.getPlayer(c,"player"), "grant", "", getString(c,"points")))));
  }

  static LiteralArgumentBuilder<CommandSourceStack> invest() {
    var result = literal("invest");
    for (var stat : Growth.Stat.values())
      result.then(literal(stat.name()).then(argument("points",word())
          .executes(c -> apply(c.getSource().getPlayerOrException(),"invest",stat.name(),getString(c,"points")))));
    return result;
  }

  static LiteralArgumentBuilder<CommandSourceStack> refund() {
    return literal("refund").executes(c -> apply(c.getSource().getPlayerOrException(),"refund","",""));
  }

  static int apply(ServerPlayer p, String op, String stat, String input) {
    if (Combat.score(p,"job") != 2) return error(p,"마법사 전용입니다");
    var b = Mage.books.computeIfAbsent(p.getUUID(), Mage::restore);
    Growth g = b.growth;
    if (!op.equals("stats")) {
      if (!op.equals("grant") && (genesis.Authority.busy(p) ||
          Mage.worlds.values().stream().anyMatch(f -> f.inBattle(p.getUUID()))))
        return error(p,"전투와 남은 마법이 끝난 뒤 다시 시도하세요");
      if (op.equals("refund")) {
        g.refund();
        b.mana = Math.min(b.mana, b.capacity());
        Mage.worlds.values().forEach(f -> f.impact.clear(p.getUUID()));
      } else {
        if (!input.matches("[0-9]+")) return error(p,"양의 정수만 입력하세요");
        var n = new BigInteger(input);
        if (n.signum() <= 0) return error(p,"1점 이상 입력하세요");
        if (op.equals("grant")) g.free = g.free.add(n);
        else if (!g.invest(Growth.Stat.valueOf(stat), n)) return error(p,"전용 포인트 부족");
      }
      Mage.persist(p.getUUID(), b);
      Mage.status(p,"","",true);
    }
    p.sendSystemMessage(Component.literal(g.describe()));
    return 1;
  }

  private static int error(ServerPlayer p, String message) {
    p.sendSystemMessage(Component.literal(message));
    return 0;
  }
}
