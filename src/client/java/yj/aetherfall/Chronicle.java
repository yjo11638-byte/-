package yj.aetherfall;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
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
final class Chronicle extends Screen {
   private static final int W = 432, H = 256, L = 68, T = 40, R = 412, B = 236;
   private static final int TEXT = 0xFFE4EBFA, SOFT = 0xFF9AA8C8, GOLD = 0xFFFFE3A0, BLUE = 0xFF8FD8FF, GREEN = 0xFF9BF0A8, RED = 0xFFFF9A8A, DIM = 0xFF7C8AAE;
   private static final String[] TABS = {"story", "bounty", "dungeon", "growth", "star", "forge", "codex"};
   private static final String[] NAMES = {"여정", "의뢰", "던전", "능력치", "별자리", "대장간", "도감"};
   private static final Identifier BACK = gui("journal"), BUTTON = gui("button"), TAB = gui("tab"), NODE = gui("node"), FACES = gui("faces"), LUMI = gui("lumi");
   private static final String[] STATS = {"힘", "민첩", "지능", "체력", "행운", "지혜"};
   private static final String[] GIVES = {"검사 · 광전사 · 뇌창사의 피해", "궁수 · 암살자의 피해, 빠른 재사용", "마법사 · 사령술사 · 빙결술사의 피해", "성기사의 피해, 최대 체력 +2, MP +5", "치명타 확률 +3%", "사제의 피해와 회복, MP 회복"};
   private static int tab;
   private static int chapter = -1;
   private static int step = -1;
   private static int boss;
   private static int slot = -1;

   private final List<Spot> spots = new ArrayList<>();
   private double mx;
   private double my;
   private int shownAt;
   private List<Component> hint;
   private ItemStack shown;
   private int sure = -1;
   private int sureAt;

   private record Spot(int x, int y, int w, int h, Runnable act) {
      boolean inside(double px, double py) {
         return px >= x && px < x + w && py >= y && py < y + h;
      }
   }

   Chronicle() {
      super(Component.literal("모험 일지"));
      shownAt = Motion.clock;
      chapter = -1;
      step = -1;
      ask(0, 0);
   }

   private static Identifier gui(String name) {
      return Aetherfall.at("textures/gui/" + name + ".png");
   }

   static void ask(int what, int a) {
      if (ClientPlayNetworking.canSend(Saga.Wish.TYPE)) {
         ClientPlayNetworking.send(new Saga.Wish(what, a, 0));
      }
   }

   /** For the checks: opens a page directly. */
   static void turn(int to) {
      tab = Math.max(0, Math.min(TABS.length - 1, to));
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private float size() {
      return Math.min(1.35F, Math.min((width - 8F) / W, (height - 8F) / H));
   }

   private double ux(double x) {
      return (x - width * 0.5) / size() + W * 0.5;
   }

   private double uy(double y) {
      return (y - height * 0.5) / size() + H * 0.5;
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
   public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
      if (event.button() == 0) {
         double x = ux(event.x()), y = uy(event.y());
         for (Spot spot : List.copyOf(spots)) {
            if (spot.inside(x, y)) {
               Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F, 0.35F));
               spot.act.run();
               return true;
            }
         }
      }
      return super.mouseClicked(event, twice);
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

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int x, int y, float partial) {
      g.fill(0, 0, width, height, 0x90040610);
   }

   // ---- small tools -----------------------------------------------------------------------------------------------

   private void txt(GuiGraphicsExtractor g, String text, int x, int y, int color) {
      g.text(font, text, x, y, color, false);
   }

   private void mid(GuiGraphicsExtractor g, String text, int x, int y, int color) {
      g.text(font, text, x - font.width(text) / 2, y, color, false);
   }

   private void fit(GuiGraphicsExtractor g, String text, int x, int y, int wide, int color, float most) {
      float s = Math.min(most, (float)wide / Math.max(1, font.width(text)));
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(s, s);
      g.text(font, text, 0, 0, color, false);
      g.pose().popMatrix();
   }

   private int wrap(GuiGraphicsExtractor g, String text, int x, int y, int wide, int color, int most) {
      List<FormattedCharSequence> rows = font.split(Component.literal(text), wide);
      for (int i = 0; i < Math.min(most, rows.size()); i++) {
         g.text(font, rows.get(i), x, y + i * 10, color, false);
      }
      return y + Math.min(most, rows.size()) * 10;
   }

   private void pic(GuiGraphicsExtractor g, Identifier what, int x, int y, int w, int h, int u, int v, int sw, int sh, int tw, int th, int tint) {
      g.blit(RenderPipelines.GUI_TEXTURED, what, x, y, u, v, w, h, sw, sh, tw, th, tint);
   }

   private boolean over(int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private void button(GuiGraphicsExtractor g, String text, int x, int y, int w, boolean on, Runnable act) {
      int row = !on ? 2 : over(x, y, w, 18) ? 1 : 0, half = w / 2;
      pic(g, BUTTON, x, y, half, 18, 0, row * 36, half * 2, 36, 192, 108, -1);
      pic(g, BUTTON, x + half, y, w - half, 18, 192 - (w - half) * 2, row * 36, (w - half) * 2, 36, 192, 108, -1);
      int wide = font.width(text);
      if (wide > w - 10) {
         fit(g, text, x + 5, y + 6, w - 10, on ? GOLD : DIM, 1);
      } else {
         mid(g, text, x + w / 2, y + 5, on ? GOLD : DIM);
      }
      if (on) {
         spots.add(new Spot(x, y, w, 18, act));
      }
   }

   private void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, double part, int color) {
      g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF4A3A20);
      g.fill(x, y, x + w, y + h, 0xFF0A1024);
      int full = (int)Math.round(w * Math.max(0, Math.min(1, part)));
      if (full > 0) {
         g.fillGradient(x, y, x + full, y + h, 0xFF000000 | FoeHud.mix(color, 0xFFFFFF, 0.25), 0xFF000000 | FoeHud.mix(color, 0, 0.35));
      }
   }

   private void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float s) {
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(s, s);
      g.item(stack, 0, 0);
      g.pose().popMatrix();
      if (over(x, y, (int)(16 * s), (int)(16 * s))) {
         shown = stack;
      }
   }

   private void face(GuiGraphicsExtractor g, int number, int x, int y, int s, boolean known) {
      g.fill(x, y, x + s, y + s, 0xFF050816);
      pic(g, FACES, x, y, s, s, number % 5 * 96, number / 5 * 96, 96, 96, 480, 384, known ? -1 : 0xFF6A7088);
   }

   private void edge(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
      g.fill(x, y, x + w, y + 1, color);
      g.fill(x, y + h - 1, x + w, y + h, color);
      g.fill(x, y + 1, x + 1, y + h - 1, color);
      g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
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
         int y = 40 + i * 28;
         boolean here = i == tab, near = over(19, y, 26, 26);
         pic(g, TAB, 19, y, 26, 26, here || near ? 60 : 0, 0, 60, 60, 120, 60, -1);
         pic(g, gui("tab_" + TABS[i]), 24, y + 5, 16, 16, 0, 0, 32, 32, 32, 32, here || near ? -1 : 0xFFB0B4C4);
         if (here) {
            g.fill(47, y + 4, 49, y + 22, GOLD);
         }
         int to = i;
         spots.add(new Spot(19, y, 26, 26, () -> go(to)));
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
            case 1 -> bounty(g);
            case 2 -> dungeon(g);
            case 3 -> growth(g, mouseX, mouseY);
            case 4 -> star(g);
            case 5 -> forge(g);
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
         case 1 -> {
            boolean any = false;
            for (int i = 0; i < 3; i++) {
               int[] job = ints("b" + i, 4);
               any |= job[1] > 0 && job[2] >= job[1] && job[3] == 0;
            }
            yield any;
         }
         case 3 -> ints("score", 8)[6] > 0;
         case 4 -> num("points") - Stars.spent(num("stars")) > 0;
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

   private void bounty(GuiGraphicsExtractor g) {
      txt(g, "아침이 밝으면 새 의뢰가 도착합니다", 190, 21, SOFT);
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
      txt(g, "Lv." + kind.level() + "   토벌 " + kills[boss], 326, 91, TEXT);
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
      fit(g, boss == 18 ? "다섯 인장을 제단에 바치면 깨어납니다" : boss == 0 ? "평평한 곳에서 도전하세요" : "쓰러뜨리면 약 20분 뒤 다시 깨어납니다", 262, 224, 146, DIM, 0.9F);
   }

   private void growth(GuiGraphicsExtractor g, int mouseX, int mouseY) {
      int[] score = ints("score", 8);
      txt(g, "Lv." + Journal.state[1] + (Journal.state[0] > 0 ? "  " + Paths.job(Journal.state[0], Math.max(1, Journal.state[12 + Journal.state[0]])) : ""), 128, 21, SOFT);
      txt(g, "남은 포인트  " + score[6], 80, 44, score[6] > 0 ? GOLD : SOFT);
      for (int i = 0; i < 6; i++) {
         int y = 58 + i * 24, which = i;
         txt(g, STATS[i], 70, y + 3, TEXT);
         for (int k = 0; k < 10; k++) {
            g.fill(94 + k * 7, y + 3, 99 + k * 7, y + 10, k < score[i] ? 0xFFFFC860 : 0xFF1C2850);
         }
         txt(g, String.valueOf(score[i]), 166, y + 3, BLUE);
         fit(g, GIVES[i], 70, y + 14, 106, SOFT, 0.8F);
         if (score[6] > 0 && score[i] < 10) {
            button(g, "+", 180, y, 18, true, () -> ask(9, 110 + which));
         }
      }
      button(g, "능력치 초기화", 70, 208, 96, true, () -> ask(9, 116));
      g.fill(204, 42, 205, 234, 0x60E8C36A);
      // the figure is drawn in real screen coordinates
      g.fill(210, 44, 276, 150, 0x70060A1C);
      edge(g, 210, 44, 66, 106, 0x80B08A48);
      float s = size();
      int x0 = (int)(width * 0.5F + (211 - W * 0.5F) * s), x1 = (int)(width * 0.5F + (275 - W * 0.5F) * s), y0 = (int)(height * 0.5F + (45 - H * 0.5F) * s), y1 = (int)(height * 0.5F + (149 - H * 0.5F) * s);
      g.pose().pushMatrix();
      g.pose().identity();
      InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, (int)(42 * s), 0.0625F, mouseX, mouseY, Minecraft.getInstance().player);
      g.pose().popMatrix();
      int[] sum = ints("sum", Gear.STATS), sets = ints("sets", Gear.KINDS.length);
      txt(g, "장비와 별의 힘", 284, 46, GOLD);
      for (int i = 0; i < Gear.STATS; i++) {
         int y = 60 + i * 11;
         txt(g, Gear.STAT[i], 284, y, sum[i] > 0 ? TEXT : DIM);
         String value = sum[i] > 0 ? Gear.amount(i, sum[i] / 10.0) : "-";
         txt(g, value, 408 - font.width(value), y, sum[i] > 0 ? BLUE : DIM);
      }
      int y = 190;
      boolean any = false;
      for (int i = 0; i < sets.length; i++) {
         if (sets[i] >= 2) {
            txt(g, Gear.KINDS[i].name() + " 세트 " + sets[i] + "/4", 212, y, 0xFF000000 | Gear.KINDS[i].color());
            fit(g, sets[i] >= 4 ? Gear.KINDS[i].full() : Gear.KINDS[i].twice(), 212, y + 10, 196, SOFT, 0.85F);
            y += 21;
            any = true;
         }
      }
      if (!any) {
         wrap(g, "같은 세트를 2개 이상 입으면 세트 효과가 깨어납니다.", 212, y, 196, DIM, 2);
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
