package yj.aetherfall;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /aetherfall for whoever runs the world: hand out gear, move the story, call a star. */
public final class Rule {
   private Rule() {
   }

   private interface Deed {
      void run(ServerPlayer player, CommandContext<CommandSourceStack> context);
   }

   private static com.mojang.brigadier.Command<CommandSourceStack> does(String said, Deed deed) {
      return context -> {
         deed.run(context.getSource().getPlayerOrException(), context);
         context.getSource().sendSuccess(() -> Component.literal(said), false);
         return 1;
      };
   }

   public static void register(CommandDispatcher<CommandSourceStack> to) {
      to.register(Commands.literal("aetherfall").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
         .then(Commands.literal("gear").then(Commands.argument("set", IntegerArgumentType.integer(1, 5)).then(Commands.argument("grade", IntegerArgumentType.integer(1, 5))
            .executes(does("장비 한 벌을 지급했습니다", (player, c) -> {
               for (int part = 0; part < 4; part++) {
                  Gear.give(player, Gear.make(player.getRandom(), IntegerArgumentType.getInteger(c, "set") - 1, part, IntegerArgumentType.getInteger(c, "grade") - 1));
               }
            })))))
         .then(Commands.literal("essence").then(Commands.argument("count", IntegerArgumentType.integer(1, 99))
            .executes(does("별의 정수를 지급했습니다", (player, c) -> {
               Gear.give(player, Gear.essence(IntegerArgumentType.getInteger(c, "count")));
               Gear.give(player, Saga.shards(Math.min(64, IntegerArgumentType.getInteger(c, "count"))));
            }))))
         .then(Commands.literal("light").then(Commands.argument("amount", IntegerArgumentType.integer(1, 20000))
            .executes(does("별빛을 모았습니다", (player, c) -> Saga.light(player, IntegerArgumentType.getInteger(c, "amount"))))))
         .then(Commands.literal("story").then(Commands.argument("step", IntegerArgumentType.integer(1, Saga.STORY.length + 1))
            .executes(does("이야기를 옮겼습니다", (player, c) -> {
               CompoundTag page = Saga.page(player);
               int step = IntegerArgumentType.getInteger(c, "step") - 1;
               page.putInt("step", step);
               page.putInt("told", step - 1);
               page.putInt("map", step - 1);
               page.putInt("count", 0);
               Saga.touch(player);
            }))))
         .then(Commands.literal("tier").then(Commands.argument("tier", IntegerArgumentType.integer(1, Saga.TIERS))
            .executes(does("세계 단계를 열었습니다", (player, c) -> {
               CompoundTag page = Saga.page(player);
               int tier = IntegerArgumentType.getInteger(c, "tier");
               page.putInt("open", Math.max(tier, page.getIntOr("open", 1)));
               Saga.handle(player, 10, tier, 0);
            }))))
         .then(Commands.literal("tale").then(Commands.argument("tale", IntegerArgumentType.integer(1, Lore.ALL.length)).then(Commands.argument("step", IntegerArgumentType.integer(1, 12))
            .executes(does("마을 이야기를 옮겼습니다", (player, c) -> Tales.jump(player, IntegerArgumentType.getInteger(c, "tale") - 1, IntegerArgumentType.getInteger(c, "step") - 1))))))
         .then(Commands.literal("town").then(Commands.argument("town", IntegerArgumentType.integer(1, Towns.KEYS.length))
            .executes(does("마을로 이동했습니다", (player, c) -> {
               Towns.Site site = Towns.site(IntegerArgumentType.getInteger(c, "town") - 1);
               if (site != null) {
                  int[] at = site.plan().ints("spawn");
                  Waystone.stand(player, site.town(), at[0], at[1], at[2], at[3], 0);
               }
            }))))
         .then(Commands.literal("rebuild").executes(context -> {
            context.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("이 월드의 마을 일곱 곳을 새로 짓습니다. 마을 안 상자에 넣어 둔 물건은 사라집니다. 계속하려면 /aetherfall rebuild confirm 을 입력하세요."), false);
            return 1;
         }).then(Commands.literal("confirm").executes(does("준비했습니다. 월드를 나갔다가 다시 들어오면 마을이 새로 지어집니다", (player, c) -> Rebuild.ask(c.getSource().getServer())))))
         .then(Commands.literal("boss").then(Commands.argument("boss", IntegerArgumentType.integer(0, Foes.ALL.length - 1))
            .executes(does("보스의 싸움터로 이동했습니다", (player, c) -> Arena.visit(player, IntegerArgumentType.getInteger(c, "boss"))))))
         .then(Commands.literal("guard").then(Commands.argument("on", com.mojang.brigadier.arguments.BoolArgumentType.bool())
            .executes(does("마을 보호를 바꿨습니다", (player, c) -> Towns.guard(c.getSource().getServer(), com.mojang.brigadier.arguments.BoolArgumentType.getBool(c, "on"))))))
         .then(Commands.literal("art").then(Commands.argument("which", IntegerArgumentType.integer(1, 12)).executes(context -> {
            net.minecraft.world.phys.Vec3 at = context.getSource().getPosition();
            for (net.minecraft.world.entity.Mob boss : context.getSource().getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, net.minecraft.world.phys.AABB.ofSize(at, 96, 48, 96), mob -> Foes.number(mob) >= 0)) {
               String said = Arts.show(boss, Foes.number(boss), IntegerArgumentType.getInteger(context, "which") - 1);
               if (!said.isEmpty()) {
                  context.getSource().sendSuccess(() -> Component.literal(said), false);
                  return 1;
               }
            }
            return 0;
         })))
         .then(Commands.literal("star").executes(context -> {
            ServerPlayer player = context.getSource().getPlayerOrException();
            if (Omen.fall(player.level(), player, 24)) {
               context.getSource().sendSuccess(() -> Component.literal("별이 떨어집니다"), false);
               return 1;
            }
            context.getSource().sendFailure(Component.literal("별이 떨어질 자리가 없거나 이미 떨어진 별이 있습니다"));
            return 0;
         })));
   }
}