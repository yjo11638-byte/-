package yj.aetherfall;

import static com.mojang.brigadier.arguments.StringArgumentType.*;
import static net.minecraft.commands.Commands.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.math.BigInteger;
import java.util.StringJoiner;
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

  static boolean locked(ServerPlayer p) {
    return genesis.Authority.busy(p) || Mage.worlds.values().stream().anyMatch(f->f.inBattle(p.getUUID()));
  }

  static void show(ServerPlayer p, Grimoire.Book b, boolean open, String note) {
    var g=b.growth;
    var values=new StringJoiner(" ");
    values.add(g.free.toString());
    for(var s:Growth.Stat.values()) values.add(g.get(s).toString());
    if(values.length()>32000) {
      p.sendSystemMessage(Component.literal("매우 큰 수치는 명령어로 관리해 주세요."));
      return;
    }
    Aetherfall.send(p,new MageNet.Ranks(open,values.toString(),note,g.stored,locked(p)));
  }

  static void reward(ServerPlayer p, boolean elite) {
    if(Combat.score(p,"job")!=2) return;
    var b=Mage.books.get(p.getUUID());
    int n=Mage.rules.i(elite?"growth.eliteKill":"growth.kill");
    if(b==null || n<=0)return;
    b.growth.free=b.growth.free.add(BigInteger.valueOf(n));
    b.earned+=n;
  }

  static int apply(ServerPlayer p, String op, String stat, String input) {
    if (Combat.score(p,"job") != 2) return error(p,"마법사 전용입니다");
    var b = Mage.books.computeIfAbsent(p.getUUID(), Mage::restore);
    Growth g = b.growth;
    if (!op.equals("stats")) {
      if (!op.equals("grant") && locked(p))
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
    String note=switch(op) {
      case "invest" -> Growth.Stat.valueOf(stat).title+" +"+input;
      case "refund" -> "모든 전용 포인트를 회수했습니다.";
      case "grant" -> "전용 포인트 +"+input;
      default -> "";
    };
    show(p,b,op.equals("stats"),note);
    if(!note.isEmpty()) p.sendOverlayMessage(Component.literal(note));
    if(!net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p,MageNet.Ranks.TYPE))
      p.sendSystemMessage(Component.literal(g.describe()));
    return 1;
  }

  private static int error(ServerPlayer p, String message) {
    var b=Mage.books.get(p.getUUID());
    if(b!=null) show(p,b,false,message);
    p.sendSystemMessage(Component.literal(message));
    return 0;
  }
}
