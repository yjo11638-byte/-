package yj.aetherfall;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The journal of the adventure: story, bounties, dungeons, abilities, constellations, forge and collection. */
final class Chronicle extends Leaf {
   private static final int L = 68, T = 40, R = 412, B = 236;
   private static final String[] TABS = {"story", "tale", "bounty", "dungeon", "growth", "star", "forge", "codex"};
   private static final String[] NAMES = {"여정", "마을", "의뢰", "던전", "능력치", "별자리", "대장간", "도감"};
   private static final Identifier BACK = gui("journal"), TAB = gui("tab"), NODE = gui("node"), FACES = gui("faces"), LUMI = gui("lumi");
   private static int tab;
   private static int chapter = -1;
   private static int step = -1;
   private static int boss;
   private static int town = -1;
   private static int slot = -1;

   private int shownAt;
   private int sure = -1;
   private int sureAt;

   Chronicle() {
      super("모험 일지");
      shownAt = Motion.clock;
      chapter = -1;
      step = -1;
      ask(0, 0);
   }

   static void ask(int what, int a) {
      ask(what, a, 0);
   }

   static void ask(int what, int a, int b) {
      if (ClientPlayNetworking.canSend(Saga.Wish.TYPE)) {
         ClientPlayNetworking.send(new Saga.Wish(what, a, b));
      }
   }

   /** For the checks: opens a page directly. */
   static void turn(int to) {
      tab = Math.max(0, Math.min(TABS.length - 1, to));
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (AetherfallClient.BOOK.matches(event)) {
         onClose();
         return true;
      }
      return super.keyPressed(event);
   }

   @Override
   public boolean mouseScrolled(double x, double y, double across, double down) {
      if (down != 0) {
         go(Math.floorMod(tab - (int)Math.signum(down), TABS.length));
         return true;
      }
      return false;
   }

   private void go(int to) {
      tab = to;
      shownAt = Motion.clock;
      sure = -1;
   }

   // ---- small tools -----------------------------------------------------------------------------------------------

   private void face(GuiGraphicsExtractor g, int number, int x, int y, int s, boolean known) {
      g.fill(x, y, x + s, y + s, 0xFF050816);
      pic(g, FACES, x, y, s, s, number % 5 * 96, number / 5 * 96, 96, 96, 480, 384, known ? -1 : 0xFF6A7088);
   }

   private static int[] ints(String name, int size) {
      int[] out = Guide.page.getIntArray(name).orElse(new int[0]);
      return out.length >= size ? out : java.util.Arrays.copyOf(out, size);
   }

   private static int num(String name) {
      return Guide.page.getIntOr(name, 0);
   }

   private int count(java.util.function.Predicate<ItemStack> what) {
      int n = 0;
      var bag = Minecraft.getInstance().player.getInventory();
      for (int i = 0; i < bag.getContainerSize(); i++) {
         n += what.test(bag.getItem(i)) ? bag.getItem(i).getCount() : 0;
      }
      return n;
   }

   // ---- the page --------------------------------------------------------------------------------------------------

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
      super.extractRenderState(g, mouseX, mouseY, partial);
      if (Minecraft.getInstance().player == null) {
         return;
      }
      spots.clear();
      hint = null;
      shown = null;
      mx = ux(mouseX);
      my = uy(mouseY);
      float s = size();
      g.pose().pushMatrix();
      g.pose().translate(width * 0.5F, height * 0.5F);
      g.pose().scale(s, s);
      g.pose().translate(-W * 0.5F, -H * 0.5F);
      pic(g, BACK, 0, 0, W, H, 0, 0, W * 2, H * 2, W * 2, H * 2, -1);
      for (int i = 0; i < TABS.length; i++) {
         int y = 36 + i * 25;
         boolean here = i == tab, near = over(19, y, 26, 24);
         pic(g, TAB, 19, y, 26, 24, here || near ? 60 : 0, 0, 60, 60, 120, 60, -1);
         pic(g, gui("tab_" + TABS[i]), 24, y + 4, 16, 16, 0, 0, 32, 32, 32, 32, here || near ? -1 : 0xFFB0B4C4);
         if (here) {
            g.fill(47, y + 4, 49, y + 22, GOLD);
         }
         int to = i;
         spots.add(new Spot(19, y, 26, 24, () -> go(to)));
         if (near) {
            hint = List.of(Component.literal(NAMES[i]));
         }
         if (alert(i)) {
            g.fill(41, y + 1, 46, y + 6, 0xFFFF6A4A);
         }
      }
      fit(g, NAMES[tab], 68, 17, 100, GOLD, 1.3F);
      if (!Guide.known()) {
         mid(g, "일지를 펼치는 중…", 240, 130, SOFT);
      } else {
         switch (tab) {
            case 0 -> story(g);
            case 1 -> tale(g);
            case 2 -> bounty(g);
            case 3 -> dungeon(g);
            case 4 -> growth(g, mouseX, mouseY);
            case 5 -> star(g);
            case 6 -> forge(g);
            default -> codex(g);
         }
      }
      // the page darkens for a moment when it is turned
      int fresh = Motion.clock - shownAt;
      if (fresh < 4) {
         g.fill(63, 35, 416, 240, (int)(150 * (1 - (fresh + partial) / 5)) << 24 | 0x060A1C);
      }
      g.pose().popMatrix();
      if (shown != null && !shown.isEmpty()) {
         g.setTooltipForNextFrame(font, shown, mouseX, mouseY);
      } else if (hint != null) {
         g.setTooltipForNextFrame(font, hint, java.util.Optional.empty(), mouseX, mouseY);
      }
   }

   private boolean alert(int which) {
      return switch (which) {
         case 2 -> {
            boolean any = false;
            for (int i = 0; i < 3; i++) {
               int[] job = ints("b" + i, 4);
               any |= job[1] > 0 && job[2] >= job[1] && job[3] == 0;
            }
            yield any;
         }
         case 4 -> ints("score", 8)[6] > 0;
         case 5 -> num("points") - Stars.spent(num("stars")) > 0;
         default -> false;
      };
   }

   private void gift(GuiGraphicsExtractor g, int essence, int shards, int light, int emerald, int x, int y) {
      int at = x;
      for (int i = 0; i < 4; i++) {
         int n = new int[] {essence, shards, light, emerald}[i];
         if (n <= 0) {
            continue;
         }
         if (i == 2) {
            pic(g, NODE, at, y, 16, 16, 96, 0, 48, 48, 144, 96, -1);
            if (over(at, y, 16, 16)) {
               hint = List.of(Component.literal("별빛"), Component.literal("모이면 별자리 포인트가 됩니다").withColor(0x9AA8C8));
            }
         } else {
            item(g, i == 0 ? Gear.essence(1) : i == 1 ? Saga.shards(1) : new ItemStack(Items.EMERALD), at, y, 1);
         }
         String text = "×" + n;
         txt(g, text, at + 17, y + 5, TEXT);
         at += 23 + font.width(text);
      }
   }

   private void story(GuiGraphicsExtractor g) {
      int at = num("step");
      int now = Math.min(at, Saga.STORY.length - 1);
      if (chapter < 0) {
         chapter = Saga.STORY[now].chapter();
         step = now;
      }
      mid(g, Saga.CHAPTERS[chapter], 126, 44, GOLD);
      if (chapter > 0) {
         arrow(g, "◀", 68, 41, () -> flip(-1));
      }
      if (chapter < Saga.CHAPTERS.length - 1) {
         arrow(g, "▶", 172, 41, () -> flip(1));
      }
      int y = 60;
      for (int i = 0; i < Saga.STORY.length; i++) {
         Saga.Step one = Saga.STORY[i];
         if (one.chapter() != chapter) {
            continue;
         }
         boolean done = i < at, here = i == at, near = over(68, y, 116, 17);
         g.fill(68, y, 184, y + 17, step == i ? 0xC02A3E78 : near ? 0x90223262 : 0x700C1430);
         if (here) {
            g.fill(68, y, 70, y + 17, GOLD);
         }
         txt(g, done ? "✔" : here ? "✦" : "·", 74, y + 5, done ? GREEN : here ? GOLD : DIM);
         fit(g, done || here ? one.title() : "아직 알 수 없는 이야기", 85, y + 5, 96, done ? SOFT : here ? TEXT : DIM, 1);
         int pick = i;
         if (done || here) {
            spots.add(new Spot(68, y, 116, 17, () -> step = pick));
         }
         y += 19;
      }
      g.fill(190, 42, 191, 234, 0x60E8C36A);
      if (step < 0 || step > at || step >= Saga.STORY.length) {
         return;
      }
      Saga.Step one = Saga.STORY[step];
      boolean done = step < at;
      fit(g, one.title(), 200, 46, 206, GOLD, 1.5F);
      int row = 66;
      for (String say : one.say()) {
         row = wrap(g, say, 200, row, 208, SOFT, 4) + 3;
      }
      if (done) {
         row = wrap(g, "“" + one.done() + "”", 200, row + 2, 208, 0xFFBFE4FF, 3) + 2;
      }
      row = Math.max(row + 4, 146);
      g.fill(200, row, 408, row + 1, 0x40E8C36A);
      txt(g, one.task(), 200, row + 7, done ? GREEN : TEXT);
      int have = done ? one.need() : Math.min(one.need(), num("count"));
      bar(g, 201, row + 21, 168, 5, (double)have / one.need(), 0x59BCFF);
      txt(g, have + " / " + one.need(), 376, row + 19, BLUE);
      int[] gift = one.gift();
      gift(g, gift[0], gift[1], gift[2], 0, 200, row + 34);
      if (gift[3] >= 0) {
         ItemStack piece = new ItemStack(Gear.piece(gift[3], gift[4]));
         item(g, piece, 324, row + 34, 1);
         txt(g, Gear.GRADES[gift[5]], 343, row + 39, 0xFF000000 | Gear.GRADE_COLOR[gift[5]]);
      }
      if (done) {
         txt(g, "받음", 384, row + 39, GREEN);
      } else if (one.goal() == Saga.VISIT || one.goal() == Saga.SKY || one.goal() == Saga.BOSS && one.which() > 0 && one.which() < 18) {
         boolean given = num("map") >= at;
         button(g, given ? "지도를 받았어요" : "지도 받기", 200, row + 56, 96, !given, () -> ask(8, 0));
      } else if (one.goal() == Saga.BOSS || one.goal() == Saga.LORDS) {
         button(g, "던전 탭으로", 200, row + 56, 96, true, () -> go(2));
      }
      pic(g, LUMI, 366, row + 44, 44, 44, 0, 0, 112, 112, 112, 112, -1);
   }

   private void flip(int by) {
      chapter += by;
      step = -1;
      int at = num("step");
      for (int i = 0; i <= Math.min(at, Saga.STORY.length - 1); i++) {
         if (Saga.STORY[i].chapter() == chapter) {
            step = i;
         }
      }
   }

   private void arrow(GuiGraphicsExtractor g, String text, int x, int y, Runnable act) {
      txt(g, text, x + 2, y + 3, over(x, y, 14, 14) ? GOLD : SOFT);
      spots.add(new Spot(x, y, 14, 14, act));
   }

   /** The tales of the towns, what they gave, and the keepsakes the player carries. */
   private void tale(GuiGraphicsExtractor g) {
      var page = Guide.page;
      if (town < 0) {
         town = Street.tracked() >= 0 ? Street.tracked() : 0;
      }
      int heard = Tales.heard(page), tracked = Street.tracked();
      txt(g, "끝낸 이야기 " + heard + " / " + Tales.COUNT, 118, 21, SOFT);
      for (int row = 0; row < Lore.ROAD.length; row++) {
         int i = Lore.ROAD[row], y = 41 + row * 17, to = i;
         Lore.Tale one = Lore.ALL[i];
         boolean done = Tales.over(page, i), open = Tales.open(page, i), begun = Tales.step(page, i) > 0;
         g.fill(68, y, 184, y + 15, town == i ? 0xC02A3E78 : over(68, y, 116, 15) ? 0x90223262 : 0x700C1430);
         g.fill(68, y, 70, y + 15, 0xFF000000 | (open ? Towns.COLORS[one.town()] : 0x3A4668));
         txt(g, done && open ? "✔" : tracked == i ? "✦" : begun ? "›" : "·", 74, y + 4, done ? GREEN : tracked == i ? GOLD : SOFT);
         fit(g, open ? one.title() : "?  아직 열리지 않은 이야기", 85, y + 4, 96, done ? SOFT : open ? TEXT : DIM, 1);
         spots.add(new Spot(68, y, 116, 15, () -> town = to));
      }
      // what is worn
      int[] worn = Tales.worn(page);
      int room = Tales.room(page);
      txt(g, "지닌 유품", 68, 183, GOLD);
      for (int i = 0; i < 3; i++) {
         int x = 68 + i * 32, y = 196, which = i;
         boolean near = over(x, y, 26, 26);
         g.fill(x, y, x + 26, y + 26, i < room ? 0xFF0C1430 : 0xFF080B18);
         edge(g, x, y, 26, 26, worn[i] > 0 ? 0xFFE8C36A : near && i < room ? 0xFF8FA6E0 : 0xFF2A3558);
         if (worn[i] > 0) {
            item(g, new ItemStack(Tales.KEEPSAKES[worn[i] - 1]), x + 5, y + 5, 1);
            shown = null;
            spots.add(new Spot(x, y, 26, 26, () -> ask(20, which)));
            if (near) {
               int k = worn[i] - 1;
               hint = List.of(Component.literal(Tales.KEEPSAKE[k]).withColor(Towns.COLORS[k]), Component.literal(Tales.BLESSING[k]).withColor(0x9CD4FF), Component.literal("✦ " + Tales.POWER[k]).withColor(0xFFD98A), Component.literal("클릭하면 빼서 가방에 넣습니다").withColor(0x9AA8C8));
            }
         } else if (i >= room) {
            mid(g, "🔒", x + 13, y + 9, DIM);
            if (near) {
               hint = List.of(Component.literal("마을 이야기 " + (i == 1 ? 3 : Tales.COUNT) + "개를 끝내면 열립니다"));
            }
         } else if (near) {
            hint = List.of(Component.literal("빈 자리"), Component.literal("유품을 손에 들고 우클릭하면 지닙니다").withColor(0x9AA8C8));
         }
      }
      int meal = num("meal");
      if (meal > 0 && meal <= Tales.COUNT) {
         fit(g, "별미  " + Tales.FLAVOUR[meal - 1], 68, 226, 118, GREEN, 0.85F);
      }
      g.fill(190, 42, 191, 234, 0x60E8C36A);

      Lore.Tale one = Lore.ALL[town];
      int color = 0xFF000000 | FoeHud.mix(Towns.COLORS[one.town()], 0xFFFFFF, 0.2), at = Tales.step(page, town), many = one.steps().length;
      boolean done = Tales.over(page, town), open = Tales.open(page, town);
      fit(g, one.title(), 200, 45, 150, color, 1.5F);
      txt(g, Towns.NAMES[one.town()], 408 - font.width(Towns.NAMES[one.town()]), 49, SOFT);
      if (at == 0 || !open) {
         int y = wrap(g, one.rumour(), 200, 66, 208, SOFT, 3) + 4;
         if (open) {
            wrap(g, one.steps()[0].who() + "에게 말을 걸면 이야기가 시작됩니다.", 200, y, 208, TEXT, 2);
         }
      } else {
         // the road so far, a pearl for every part
         for (int i = 0; i < many; i++) {
            int x = 203 + i * 15;
            if (i > 0) {
               g.fill(x - 9, 69, x, 70, i <= at ? 0xFF8A6A34 : 0xFF2A3558);
            }
            g.fill(x, 66, x + 6, 73, i < at ? 0xFFE8C36A : i == at ? 0xFF8FD8FF : 0xFF2A3558);
         }
         if (done) {
            int end = Tales.row(page, "ends")[town] - 1;
            Lore.Step last = one.steps()[many - 1];
            int y = 80;
            if (end >= 0 && end < last.picks().length) {
               y = wrap(g, "나의 선택  “" + last.picks()[end].label() + "”", 200, y, 208, 0xFFBFE4FF, 2) + 3;
            }
            wrap(g, "루미  " + last.lumi(), 200, y, 208, SOFT, 3);
         } else {
            Lore.Step step = one.steps()[at];
            int part = Tales.row(page, "parts")[town], y = wrap(g, step.task(), 200, 80, 208, TEXT, 2) + 3;
            if (step.kind() == Lore.FIND) {
               for (int k = 0; k < step.clues().length; k++) {
                  boolean found = (part & 1 << k) != 0;
                  fit(g, found ? "✔  " + step.clues()[k] : "·  아직 찾지 못한 단서", 200, y + k * 11, 208, found ? 0xFFBFE4FF : DIM, 1);
                  if (found && over(200, y + k * 11, 208, 10)) {
                     hint = List.of(Component.literal(step.clues()[k]));
                  }
               }
            } else if (step.need() > 1) {
               int have = step.kind() == Lore.BRING ? count(stack -> stack.is(Tales.wanted(step))) : part;
               bar(g, 201, y + 3, 150, 5, (double)have / step.need(), Towns.COLORS[one.town()]);
               txt(g, Math.min(have, step.need()) + " / " + step.need(), 360, y + 1, BLUE);
            }
         }
      }
      g.fill(200, 139, 408, 140, 0x40E8C36A);
      if (one.boss() >= 0) {
         Foes.Kind kind = Foes.ALL[one.boss()];
         boolean met = at >= many - 2 || Tales.over(page, town);
         face(g, one.boss(), 200, 146, 34, met);
         edge(g, 199, 145, 36, 36, met ? 0xFFB08A48 : 0xFF2A3558);
         txt(g, "이야기의 끝에 기다리는 자", 242, 147, DIM);
         fit(g, met ? kind.name() : "？？？", 242, 158, 90, met ? 0xFF000000 | FoeHud.mix(kind.color(), 0xFFFFFF, 0.45) : SOFT, 1.1F);
         txt(g, "권장 Lv." + kind.level(), 242, 171, SOFT);
         for (int i = 0; i < 2; i++) {
            ItemStack gift = new ItemStack(i == 0 ? Tales.KEEPSAKES[town] : Tales.FOODS[town]);
            g.fill(350 + i * 30, 147, 376 + i * 30, 173, 0xFF0C1430);
            edge(g, 350 + i * 30, 147, 26, 26, 0xFF6A5A34);
            item(g, gift, 355 + i * 30, 152, 1);
         }
         fit(g, "보상", 350, 176, 50, DIM, 0.85F);
      } else {
         wrap(g, "일곱 마을의 이야기를 모두 끝내면 유품 자리가 세 개로 늘어납니다.", 200, 148, 208, SOFT, 2);
      }
      if (open && !done) {
         int to = town;
         button(g, tracked == town ? "안내 끄기" : "길 안내 켜기", 200, 210, 100, true, () -> ask(19, to));
      }
      if (Travel.inside() != one.town()) {
         int to = one.town();
         boolean led = num("goal") == to + 1;
         button(g, led ? "마을 표시 끄기" : "마을 방향 보기", 308, 210, 100, true, () -> ask(16, to));
      }
   }

   private void bounty(GuiGraphicsExtractor g) {      txt(g, "아침이 밝으면 새 의뢰가 도착합니다", 190, 21, SOFT);
      for (int i = 0; i < 3; i++) {
         int[] job = ints("b" + i, 4);
         int y = 44 + i * 64;
         boolean done = job[1] > 0 && job[2] >= job[1], paid = job[3] != 0;
         g.fill(70, y, 410, y + 58, 0x90101A3C);
         edge(g, 70, y, 340, 58, done && !paid ? 0xFFE8C36A : 0x604A5C90);
         if (job[1] <= 0) {
            continue;
         }
         pic(g, gui(job[0] == Saga.METEOR ? "meteor" : job[0] == Saga.FORGE ? "tab_forge" : job[0] == Saga.ANYBOSS || job[0] == Saga.DUNGEON ? "tab_dungeon" : "tab_bounty"), 78, y + 13, 32, 32, 0, 0, 32, 32, 32, 32, paid ? 0xFF70788C : -1);
         fit(g, Saga.errand(job[0]), 120, y + 8, 150, paid ? DIM : GOLD, 1.2F);
         txt(g, Saga.task(job[0], job[1]), 120, y + 22, paid ? DIM : TEXT);
         bar(g, 121, y + 36, 130, 5, (double)job[2] / job[1], done ? 0x6FE27A : 0x59BCFF);
         txt(g, job[2] + " / " + job[1], 120, y + 45, paid ? DIM : BLUE);
         int[] pay = Saga.pay(job[0]);
         gift(g, pay[0], pay[1], pay[2], pay[3], 264, y + 8);
         int which = i;
         button(g, paid ? "완료" : done ? "보상 받기" : "진행 중", 308, y + 33, 94, done && !paid, () -> ask(1, which));
      }
   }

   private void dungeon(GuiGraphicsExtractor g) {
      int[] kills = ints("kills", Foes.ALL.length);
      int beaten = 0;
      for (int i = 0; i < Foes.ALL.length; i++) {
         int x = 68 + i % 5 * 36, y = 42 + i / 5 * 36;
         beaten += kills[i] > 0 ? 1 : 0;
         face(g, i, x, y, 32, kills[i] > 0);
         edge(g, x - 1, y - 1, 34, 34, boss == i ? GOLD : over(x, y, 32, 32) ? 0xFF8FA6E0 : kills[i] > 0 ? 0xFF8A6A34 : 0xFF2A3558);
         int pick = i;
         spots.add(new Spot(x, y, 32, 32, () -> boss = pick));
      }
      txt(g, "토벌 " + beaten + " / " + Foes.ALL.length, 118, 21, SOFT);
      int tier = Math.max(1, num("tier")), open = Math.max(1, num("open"));
      txt(g, "세계 단계", 68, 192, GOLD);
      for (int i = 1; i <= Saga.TIERS; i++) {
         int x = 68 + (i - 1) * 24, to = i;
         boolean can = i <= open;
         g.fill(x, 204, x + 20, 220, i == tier ? 0xFF8A5A1C : 0xFF141E40);
         edge(g, x, 204, 20, 16, i == tier ? GOLD : can ? 0xFF6A7CB0 : 0xFF2A3558);
         mid(g, String.valueOf(i), x + 10, 208, i == tier ? 0xFFFFFFFF : can ? TEXT : DIM);
         if (can && i != tier) {
            spots.add(new Spot(x, 204, 20, 16, () -> ask(10, to)));
         }
         if (over(x, 204, 20, 16)) {
            hint = List.of(Component.literal("세계 " + i + "단계").withColor(0xFFE3A0), Component.literal(i == 1 ? "기본 난이도" : "보스 체력 +" + 60 * (i - 1) + "%, 적의 피해 +" + 25 * (i - 1) + "%, 더 좋은 전리품"),
               Component.literal(can ? "월드 전체에 적용됩니다" : (i - 1) + "단계에서 아스테리온을 쓰러뜨리면 열립니다").withColor(0x9AA8C8));
         }
      }
      fit(g, "단계가 높을수록 보스와 전리품이 좋아져요", 80, 225, 164, DIM, 0.85F);

      Foes.Kind kind = Foes.ALL[boss];
      int color = 0xFF000000 | FoeHud.mix(kind.color(), 0xFFFFFF, 0.45);
      g.fill(252, 42, 253, 234, 0x60E8C36A);
      face(g, boss, 262, 44, 56, kills[boss] > 0);
      edge(g, 261, 43, 58, 58, 0xFFB08A48);
      wrap(g, kind.name(), 326, 46, 84, color, 2);
      wrap(g, kind.place(), 326, 68, 84, SOFT, 2);
      txt(g, "Lv." + kind.level() + "   토벌 " + kills[boss], 326, 87, TEXT);
      boolean study = over(262, 44, 148, 58);
      fit(g, "기술 " + Book.ALL[boss].length + "개와 약점 보기", 326, 98, 84, study ? GOLD : BLUE, 0.85F);
      if (study) {
         List<Component> arts = new ArrayList<>();
         arts.add(Component.literal("약점  " + Flaws.TIPS[boss].name()).withColor(0xFFC94A));
         for (net.minecraft.util.FormattedCharSequence line : font.split(Component.literal(Flaws.TIPS[boss].how()), 210)) {
            StringBuilder words = new StringBuilder();
            line.accept((at, style, code) -> {
               words.appendCodePoint(code);
               return true;
            });
            arts.add(Component.literal(words.toString()).withColor(0xFFF0C8));
         }
         arts.add(Component.literal(kind.name() + "의 기술").withColor(kind.color()));
         for (Arts.Art art : Book.ALL[boss]) {
            // what a boss does in its rage is learnt by seeing it fall once
            boolean known = !art.rage() || kills[boss] > 0;
            net.minecraft.network.chat.MutableComponent line = Component.literal(art.grand() ? "★ " : art.rage() ? "◆ " : "·  ").append(known ? art.name() : "???");
            arts.add(line.withColor(art.grand() ? 0xFFC04A : art.rage() ? 0xFF7A5A : 0xE8ECF8)
               .append(Component.literal(known && !art.hint().isEmpty() ? "  " + art.hint() : "").withColor(0x9AA8C8)));
         }
         arts.add(Component.literal(kills[boss] > 0 ? "◆ 격노 기술   ★ 필살기" : "격노 기술은 한 번 쓰러뜨리면 밝혀집니다").withColor(0x7A86A8));
         hint = arts;
      }
      Gear.Kind set = Gear.KINDS[Gear.FROM[boss]];
      txt(g, "전리품  " + set.name() + " 세트", 262, 110, 0xFF000000 | set.color());
      for (int part = 0; part < 4; part++) {
         item(g, new ItemStack(Gear.piece(Gear.FROM[boss], part)), 262 + part * 24, 122, 1.25F);
      }
      item(g, Gear.essence(1), 362, 122, 1.25F);
      item(g, Saga.shards(1), 386, 122, 1.25F);
      int where = Saga.lairDimension(boss);
      txt(g, where == 0 ? "오버월드" : where == 1 ? "네더" : "추락한 하늘", 262, 150, SOFT);
      if (boss == 0) {
         button(g, "눈앞에 소환 (Lv.3)", 262, 164, 146, Journal.state[1] >= 3, () -> {
            ask(9, 107);
            onClose();
         });
      } else if (boss == 18) {
         button(g, "균열의 문 지도 사기", 262, 164, 146, true, () -> ask(9, 82));
      } else {
         button(g, "지도 사기  ·  에메랄드 4", 262, 164, 146, true, () -> ask(9, 40 + boss));
      }
      button(g, "부적 교환  ·  별의 파편 20", 262, 186, 146, count(Gear.SHARD) >= 20, () -> ask(9, 61 + boss));
      txt(g, "가진 파편 " + count(Gear.SHARD) + "   에메랄드 " + count(stack -> stack.is(Items.EMERALD)), 262, 210, SOFT);
      fit(g, boss == 18 ? "다섯 인장을 모으면 제단의 안개 문이 열립니다" : boss == 0 ? "언제든 도전할 수 있습니다" : "안개 문 너머에 있습니다. 승리 후 약 20분 쉽니다", 262, 224, 146, DIM, 0.9F);
   }

   private void growth(GuiGraphicsExtractor g, int mouseX, int mouseY) {
      int[] score = ints("score", 8), six = java.util.Arrays.copyOf(score, 6), raw = ints("sum", Gear.STATS);
      double[] gear = new double[Gear.STATS];
      for (int i = 0; i < gear.length; i++) {
         gear[i] = raw[i] / 10.0;
      }
      int level = Math.max(1, Journal.state[1]);
      double[] now = Stats.sheet(six, gear, level), next = null;
      txt(g, "Lv." + Journal.state[1] + (Journal.state[0] > 0 ? "  " + Paths.job(Journal.state[0], Math.max(1, Journal.state[12 + Journal.state[0]])) : ""), 128, 21, SOFT);
      txt(g, "남은 포인트  " + score[6], 82, 43, score[6] > 0 ? GOLD : SOFT);
      for (int i = 0; i < 6; i++) {
         int y = 56 + i * 25, which = i;
         boolean can = score[6] > 0 && six[i] < Stats.MOST;
         txt(g, Stats.NAMES[i], 70, y + 2, TEXT);
         txt(g, String.valueOf(six[i]), 96, y + 2, BLUE);
         // the bar bends where points begin to count for less
         int x = 112, wide = 48;
         g.fill(x - 1, y + 2, x + wide + 1, y + 10, 0xFF4A3A20);
         g.fill(x, y + 3, x + wide, y + 9, 0xFF0A1024);
         g.fill(x, y + 3, x + wide * Math.min(six[i], 20) / 60, y + 9, 0xFFFFC860);
         g.fill(x + wide / 3, y + 3, x + wide / 3 + wide * Math.max(0, Math.min(20, six[i] - 20)) / 60, y + 9, 0xFFD08A48);
         g.fill(x + wide * 2 / 3, y + 3, x + wide * 2 / 3 + wide * Math.max(0, Math.min(20, six[i] - 40)) / 60, y + 9, 0xFF9A5A3C);
         g.fill(x + wide / 3, y + 2, x + wide / 3 + 1, y + 10, 0xFF6A5430);
         g.fill(x + wide * 2 / 3, y + 2, x + wide * 2 / 3 + 1, y + 10, 0xFF6A5430);
         if (over(x, y, wide, 12)) {
            hint = List.of(Component.literal(Stats.NAMES[i] + " " + six[i] + " / " + Stats.MOST), Component.literal("20까지는 그대로, 40까지는 절반,").withColor(0x9AA8C8), Component.literal("그 뒤로는 4분의 1만 힘이 됩니다").withColor(0x9AA8C8));
         }
         fit(g, Stats.GIVES[i], 70, y + 13, 92, SOFT, 0.8F);
         button(g, "+1", 165, y, 20, can, () -> ask(13, which, 1));
         button(g, "+5", 187, y, 20, can, () -> ask(13, which, 5));
         for (int k = 0; k < 2; k++) {
            if (can && over(165 + k * 22, y, 20, 18)) {
               int[] then = six.clone();
               then[i] = Math.min(Stats.MOST, six[i] + Math.min(score[6], k == 0 ? 1 : 5));
               next = Stats.sheet(then, gear, level);
            }
         }
      }
      button(g, "능력치 초기화", 70, 210, 96, true, () -> ask(14, 0));
      g.fill(212, 42, 213, 234, 0x60E8C36A);
      // the figure is drawn in real screen coordinates
      g.fill(218, 44, 276, 138, 0x70060A1C);
      edge(g, 218, 44, 58, 94, 0x80B08A48);
      float s = size();
      int x0 = (int)(width * 0.5F + (219 - W * 0.5F) * s), x1 = (int)(width * 0.5F + (275 - W * 0.5F) * s), y0 = (int)(height * 0.5F + (45 - H * 0.5F) * s), y1 = (int)(height * 0.5F + (137 - H * 0.5F) * s);
      g.pose().pushMatrix();
      g.pose().identity();
      InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, (int)(37 * s), 0.0625F, mouseX, mouseY, Minecraft.getInstance().player);
      g.pose().popMatrix();
      double[] bare = Stats.sheet(six, new double[Gear.STATS], level);
      for (int i = 0; i < Stats.LINES; i++) {
         int y = 44 + i * 11;
         boolean grows = next != null && next[i] - now[i] > 0.01;
         String value = Stats.show(i, grows ? next[i] : now[i]);
         txt(g, Stats.LINE[i], 284, y, grows ? GREEN : TEXT);
         txt(g, value, 403 - font.width(value), y, grows ? GREEN : BLUE);
         if (now[i] - bare[i] > 0.01 && over(282, y - 1, 128, 11)) {
            hint = List.of(Component.literal("능력치  " + Stats.show(i, bare[i])).withColor(0xE4EBFA), Component.literal("장비와 별  +" + Stats.show(i, now[i] - bare[i]).replace("+", "")).withColor(0x8FD8FF));
         }
      }
      double[] more = {gear[Gear.BOSS], gear[Gear.LEECH], gear[Gear.MANA]};
      int row = 0;
      for (int i = 0; i < 3; i++) {
         if (more[i] > 0) {
            int which = new int[] {Gear.BOSS, Gear.LEECH, Gear.MANA}[i];
            fit(g, Gear.STAT[which] + " " + Gear.amount(which, more[i]), 218, 143 + row++ * 10, 60, SOFT, 0.75F);
         }
      }
      int[] sets = ints("sets", Gear.KINDS.length);
      int y = 202;
      boolean any = false;
      for (int i = 0; i < sets.length && y < 230; i++) {
         if (sets[i] >= 2) {
            fit(g, Gear.KINDS[i].name() + " " + sets[i] + "/4 · " + (sets[i] >= 4 ? Gear.KINDS[i].full() : Gear.KINDS[i].twice()), 218, y, 192, 0xFF000000 | Gear.KINDS[i].color(), 0.85F);
            y += 12;
            any = true;
         }
      }
      if (!any) {
         wrap(g, "같은 세트를 2개 이상 입으면 세트 효과가 깨어납니다.", 218, y + 2, 192, DIM, 2);
      }
   }
   private void star(GuiGraphicsExtractor g) {
      int bits = num("stars"), points = num("points"), left = points - Stars.spent(bits), light = num("light");
      txt(g, "포인트 " + left, 128, 21, left > 0 ? GOLD : SOFT);
      txt(g, "별빛 " + light + " / " + Stars.need(points), 186, 21, SOFT);
      bar(g, 286, 22, 118, 5, (double)light / Stars.need(points), 0xFFD27A);
      for (int i = 0; i < Stars.ALL.length; i++) {
         Stars.Star one = Stars.ALL[i];
         if (one.from() >= 0) {
            boolean on = Stars.lit(bits, i) && Stars.lit(bits, one.from());
            wire(g, one.from(), i, on ? 0xFF000000 | Stars.COLOR[one.sign()] : Stars.lit(bits, one.from()) ? 0xC05A74B8 : 0x70384878);
         }
      }
      for (int i = 0; i < Stars.SIGNS.length; i++) {
         Stars.Star first = Stars.ALL[i * 6];
         mid(g, Stars.SIGNS[i] + "의 별자리", sx(first.x()), sy(first.y()) + 11, 0xFF000000 | FoeHud.mix(Stars.COLOR[i], 0x404A70, 0.35));
      }
      for (int i = 0; i < Stars.ALL.length; i++) {
         Stars.Star one = Stars.ALL[i];
         boolean lit = Stars.lit(bits, i), open = Stars.open(bits, i);
         int s = one.great() ? 24 : 18, x = sx(one.x()) - s / 2, y = sy(one.y()) - s / 2, u = lit ? 96 : open ? 48 : 0;
         if (lit) {
            int glow = (int)(50 + 24 * Math.sin((Motion.clock + i * 9) * 0.08));
            g.fill(x + s / 4, y + s / 4, x + s * 3 / 4, y + s * 3 / 4, glow << 24 | Stars.COLOR[one.sign()]);
         }
         pic(g, NODE, x, y, s, s, u, one.great() ? 48 : 0, 48, 48, 144, 96, lit ? 0xFF000000 | FoeHud.mix(Stars.COLOR[one.sign()], 0xFFFFFF, 0.5) : -1);
         if (over(x, y, s, s)) {
            hint = List.of(Component.literal(one.name()).withColor(Stars.COLOR[one.sign()]), Component.literal(Stars.text(i)),
               Component.literal(lit ? "밝힌 별" : open ? "클릭해서 밝히기  ·  포인트 " + Stars.cost(i) : "이어진 별을 먼저 밝히세요").withColor(lit ? 0x9BF0A8 : open && left >= Stars.cost(i) ? 0xFFE3A0 : 0x9AA8C8));
         }
         if (open && left >= Stars.cost(i)) {
            int pick = i;
            spots.add(new Spot(x, y, s, s, () -> ask(2, pick)));
         }
      }
      if (bits != 0) {
         button(g, "처음부터 다시", 338, 217, 72, true, () -> ask(3, 0));
      }
   }

   private static int sx(int x) {
      return 66 + x * 346 / 100;
   }

   private static int sy(int y) {
      return 40 + y * 186 / 62;
   }

   private void wire(GuiGraphicsExtractor g, int a, int b, int color) {
      float x0 = sx(Stars.ALL[a].x()), y0 = sy(Stars.ALL[a].y()), x1 = sx(Stars.ALL[b].x()), y1 = sy(Stars.ALL[b].y());
      float far = (float)Math.hypot(x1 - x0, y1 - y0);
      g.pose().pushMatrix();
      g.pose().translate(x0, y0);
      g.pose().rotate((float)Math.atan2(y1 - y0, x1 - x0));
      g.fill(0, 0, (int)far, 1, color);
      g.pose().popMatrix();
   }

   private void forge(GuiGraphicsExtractor g) {
      var bag = Minecraft.getInstance().player.getInventory();
      int essence = count(Gear.DUST), shards = count(Gear.SHARD);
      item(g, Gear.essence(1), 282, 15, 1);
      txt(g, String.valueOf(essence), 301, 20, TEXT);
      item(g, Saga.shards(1), 336, 15, 1);
      txt(g, String.valueOf(shards), 355, 20, TEXT);
      txt(g, "입고 있는 장비", 80, 44, GOLD);
      int[] worn = {39, 38, 37, 36};
      for (int i = 0; i < 4; i++) {
         cell(g, bag.getItem(worn[i]), worn[i], 70 + i * 26, 56);
      }
      txt(g, "가방 속 장비", 70, 86, GOLD);
      int n = 0;
      for (int i = 0; i < 36 && n < 30; i++) {
         if (bag.getItem(i).getItem() instanceof Gear.Piece) {
            cell(g, bag.getItem(i), i, 70 + n % 5 * 26, 98 + n / 5 * 23);
            n++;
         }
      }
      if (n == 0) {
         wrap(g, "보스, 정예 몬스터, 떨어진 별에서 장비를 얻을 수 있어요.", 70, 100, 124, DIM, 4);
      }
      g.fill(204, 42, 205, 234, 0x60E8C36A);
      if (slot < 0) {
         for (int i = 0; i < 40 && slot < 0; i++) {
            int look = i < 4 ? worn[i] : i - 4;
            slot = bag.getItem(look).getItem() instanceof Gear.Piece ? look : -1;
         }
      }
      ItemStack stack = slot >= 0 && slot < bag.getContainerSize() ? bag.getItem(slot) : ItemStack.EMPTY;
      if (!(stack.getItem() instanceof Gear.Piece piece)) {
         mid(g, "다듬을 장비를 고르세요", 308, 128, SOFT);
         slot = -1;
         return;
      }
      int grade = Gear.grade(stack), plus = Gear.plus(stack), color = 0xFF000000 | Gear.GRADE_COLOR[grade];
      g.fill(214, 46, 250, 82, 0xA0060A1C);
      edge(g, 214, 46, 36, 36, color);
      item(g, stack, 216, 48, 2);
      fit(g, stack.getHoverName().getString(), 257, 48, 150, color, 1.2F);
      txt(g, Gear.GRADES[grade] + "  ·  " + Gear.KINDS[piece.set].name(), 257, 62, SOFT);
      for (int i = 0; i < Gear.MOST; i++) {
         g.fill(257 + i * 14, 75, 268 + i * 14, 79, i < plus ? 0xFFFFC860 : 0xFF1C2850);
      }
      int[] options = Gear.options(stack);
      int y = 90;
      txt(g, "최대 체력", 214, y, SOFT);
      compare(g, Gear.amount(Gear.HEALTH, Gear.health(grade, plus)), Gear.amount(Gear.HEALTH, Gear.health(grade, plus + 1)), plus, y);
      for (int i = 0; i + 1 < options.length; i += 2) {
         y += 12;
         txt(g, Gear.STAT[options[i]], 214, y, options[i + 1] >= 85 ? 0xFFFFD98A : TEXT);
         compare(g, Gear.amount(options[i], Gear.value(options[i], options[i + 1], plus)), Gear.amount(options[i], Gear.value(options[i], options[i + 1], plus + 1)), plus, y);
      }
      String[] names = {"강화", "승급", "옵션 재설정"};
      for (int what = 0; what < 3; what++) {
         int by = 156 + what * 21, deed = 4 + what;
         int[] price = Gear.price(stack, what);
         boolean able = what == 0 ? plus < Gear.MOST : what == 1 ? grade < 4 : grade > 0;
         boolean rich = Minecraft.getInstance().player.hasInfiniteMaterials() || essence >= price[0] && shards >= price[1];
         button(g, able ? names[what] : what == 2 ? "옵션 없음" : "최고 단계", 214, by, 80, able && rich, () -> ask(deed, slot));
         if (able) {
            item(g, Gear.essence(1), 300, by + 1, 1);
            txt(g, String.valueOf(price[0]), 317, by + 6, essence >= price[0] ? TEXT : RED);
            if (price[1] > 0) {
               item(g, Saga.shards(1), 334, by + 1, 1);
               txt(g, String.valueOf(price[1]), 351, by + 6, shards >= price[1] ? TEXT : RED);
            }
            String note = what == 0 ? "성공 " + Gear.LUCK[plus] + "%" : what == 1 ? "→ " + Gear.GRADES[grade + 1] : "";
            txt(g, note, 408 - font.width(note), by + 6, what == 1 ? 0xFF000000 | Gear.GRADE_COLOR[grade + 1] : SOFT);
         }
      }
      boolean asked = sure == slot && Motion.clock - sureAt < 80;
      button(g, asked ? "정말 분해할까요?" : "분해", 214, 219, 80, true, () -> {
         if (sure == slot && Motion.clock - sureAt < 80) {
            ask(7, slot);
            sure = -1;
         } else {
            sure = slot;
            sureAt = Motion.clock;
         }
      });
      item(g, Gear.essence(1), 300, 220, 1);
      txt(g, "+" + (Gear.SCRAP[grade] + plus), 317, 225, GREEN);
   }

   private void compare(GuiGraphicsExtractor g, String now, String next, int plus, int y) {
      txt(g, now, 326, y, BLUE);
      if (plus < Gear.MOST) {
         txt(g, "→ " + next, 364, y, GREEN);
      }
   }

   private void cell(GuiGraphicsExtractor g, ItemStack stack, int index, int x, int y) {
      boolean gear = stack.getItem() instanceof Gear.Piece;
      int color = gear ? 0xFF000000 | Gear.GRADE_COLOR[Gear.grade(stack)] : 0xFF2A3558;
      g.fill(x, y, x + 20, y + 20, slot == index && gear ? 0xFF2C3F7A : 0xFF0A1024);
      edge(g, x, y, 20, 20, slot == index && gear ? 0xFFFFFFFF : color);
      if (gear) {
         item(g, stack, x + 2, y + 2, 1);
         if (Gear.plus(stack) > 0) {
            fit(g, "+" + Gear.plus(stack), x + 10, y + 13, 12, GOLD, 0.75F);
         }
         spots.add(new Spot(x, y, 20, 20, () -> {
            slot = index;
            sure = -1;
         }));
      }
   }

   private void codex(GuiGraphicsExtractor g) {
      int found = num("found"), have = Integer.bitCount(found);
      txt(g, "모은 장비 " + have + " / 20", 128, 21, SOFT);
      boolean on = Guide.page.getBooleanOr("lumi", true);
      button(g, on ? "루미 숨기기" : "루미 부르기", 326, 15, 84, true, () -> ask(11, on ? 0 : 1));
      for (int set = 0; set < Gear.KINDS.length; set++) {
         Gear.Kind kind = Gear.KINDS[set];
         int y = 41 + set * 39;
         g.fill(68, y, 412, y + 37, 0x80101A3C);
         g.fill(68, y, 70, y + 37, 0xFF000000 | kind.color());
         for (int part = 0; part < 4; part++) {
            boolean known = (found >> set * 4 + part & 1) == 1;
            int x = 76 + part * 20;
            item(g, new ItemStack(Gear.piece(set, part)), x, y + 10, 1);
            if (!known) {
               g.nextStratum();
               g.fill(x, y + 10, x + 16, y + 26, 0xC80B1230);
            }
         }
         txt(g, kind.name(), 162, y + 3, 0xFF000000 | kind.color());
         fit(g, "Lv." + kind.level() + "  " + kind.place(), 166 + font.width(kind.name()), y + 4, 408 - 168 - font.width(kind.name()), DIM, 0.85F);
         fit(g, "(2) " + kind.twice(), 162, y + 15, 246, SOFT, 0.85F);
         fit(g, "(4) " + kind.full(), 162, y + 25, 246, SOFT, 0.85F);
         if (over(68, y, 344, 37) && shown == null) {
            hint = List.of(Component.literal(kind.name()).withColor(kind.color()), Component.literal(kind.story()).withColor(0xC8D0E0));
         }
      }
   }
}
