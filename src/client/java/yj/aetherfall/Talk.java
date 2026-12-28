package yj.aetherfall;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Somebody of a town tells a part of their tale: the one who speaks on the left, their words, and what can be answered. */
final class Talk extends Leaf {
   private static final Identifier PANEL = gui("talk"), LUMI = gui("lumi");
   private static final int TALL = 108, FACE = 88;

   private record Said(String who, String text) {
   }

   private final int tale;
   private final int at;
   private final int kind;
   private final Lore.Step step;
   private final List<Said> lines = new ArrayList<>();
   private final List<String> picks = new ArrayList<>();
   private final List<Integer> means = new ArrayList<>();
   private final int opened = Motion.clock;
   private int now;
   private int nowAt = Motion.clock;
   private boolean answered;
   private int answer;

   Talk(int tale, int at, int kind, int extra) {
      super("마을 이야기");
      this.tale = tale;
      this.at = at;
      this.kind = kind;
      this.step = Lore.ALL[tale].steps()[at];
      if (kind == Tales.READ) {
         for (String line : Lore.PAST[tale]) {
            this.lines.add(new Said(Tales.MEMORY[tale], line));
         }
         return;
      }
      put(this.step.say());
      if (kind == Tales.GATE) {
         Foes.Kind boss = Foes.ALL[Lore.ALL[tale].boss()];
         this.picks.add("지금 간다  (" + boss.name() + ", 권장 Lv." + boss.level() + ")");
         this.means.add(0);
         if (extra > 0) {
            this.picks.add("이미 쓰러뜨렸습니다");
            this.means.add(2);
         }
         this.picks.add("직접 찾아가게 지도를 받는다");
         this.means.add(1);
         this.picks.add("조금 더 준비하고 온다");
         this.means.add(-1);
      } else {
         for (int i = 0; i < this.step.picks().length; i++) {
            this.picks.add(this.step.picks()[i].label());
            this.means.add(i);
         }
         if (this.picks.isEmpty()) {
            this.answered = true;
            put(this.step.after());
         }
      }
      speak();
   }

   private void put(String[] words) {
      for (String line : words) {
         int bar = line.indexOf('|');
         this.lines.add(bar > 0 ? new Said(line.substring(0, bar), line.substring(bar + 1)) : new Said(this.step.who(), line));
      }
   }

   /** True while somebody is being listened to: the eye goes a little closer. */
   static boolean near() {
      return Minecraft.getInstance().gui.screen() instanceof Talk talk && talk.kind != Tales.READ;
   }

   /** Who is speaking in the window right now, or null. */
   static String speaker() {
      return Minecraft.getInstance().gui.screen() instanceof Talk talk && talk.kind != Tales.READ && !talk.typed() ? talk.lines.get(Math.min(talk.now, talk.lines.size() - 1)).who : null;
   }

   static boolean open() {
      return Minecraft.getInstance().gui.screen() instanceof Talk;
   }

   @Override
   double ux(double x) {
      return x;
   }

   @Override
   double uy(double y) {
      return y;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int x, int y, float partial) {
   }

   private static LivingEntity find(String who) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level != null) {
         for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof Villager one && one.hasCustomName() && who.equals(one.getCustomName().getString())) {
               return one;
            }
         }
      }
      return null;
   }

   private boolean asking() {
      return this.now == this.lines.size() - 1 && !this.answered && !this.picks.isEmpty() && typed();
   }

   private boolean typed() {
      return (Motion.clock - this.nowAt) * 2 >= this.lines.get(this.now).text.length();
   }

   private void speak() {
      LocalPlayer player = Minecraft.getInstance().player;
      this.nowAt = Motion.clock;
      if (player == null || this.now >= this.lines.size()) {
         return;
      }
      String who = this.lines.get(this.now).who;
      if (this.kind == Tales.READ) {
         player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.6F, 1.1F);
      } else if ("루미".equals(who)) {
         player.playSound(SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, 0.6F, 1.35F);
      } else {
         Folk.One one = Folk.NAMED.get(who);
         player.playSound(one == null ? SoundEvents.VILLAGER_AMBIENT : Aetherfall.sound(Folk.tongue(one)), 0.5F, (one == null ? 1 : Folk.pitch(one, 1)) * (0.88F + Math.floorMod(who.hashCode(), 24) / 100F));
      }
   }

   private void next() {
      if (!typed()) {
         this.nowAt = Motion.clock - 1000;
         return;
      }
      if (this.now < this.lines.size() - 1) {
         this.now++;
         speak();
      } else if (this.answered || this.kind == Tales.READ) {
         if (this.kind == Tales.SPEAK) {
            Chronicle.ask(17, this.tale * 100 + this.at, this.answer);
         }
         onClose();
      }
   }

   private void pick(int i) {
      if (!asking() || i < 0 || i >= this.picks.size()) {
         return;
      }
      int mean = this.means.get(i);
      if (this.kind == Tales.GATE) {
         if (mean >= 0) {
            Chronicle.ask(18, this.tale, mean);
         }
         onClose();
         return;
      }
      Lore.Pick pick = this.step.picks()[mean];
      put(pick.reply());
      if (pick.right()) {
         this.answered = true;
         this.answer = mean;
         put(this.step.after());
      }
      if (this.now < this.lines.size() - 1) {
         this.now++;
         speak();
      } else {
         next();
      }
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      int key = event.key();
      if (key >= 49 && key <= 57) {
         pick(key - 49);
         return true;
      }
      if (key == 32 || key == 257 || key == 335) {
         next();
         return true;
      }
      return super.keyPressed(event);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
      if (!super.mouseClicked(event, twice)) {
         next();
      }
      return true;
   }

   @Override
   public void tick() {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || !player.isAlive()) {
         onClose();
         return;
      }
      LivingEntity who = this.kind == Tales.READ ? null : find(this.step.who());
      if (who != null && Motion.clock - this.opened < 14) {
         // the face belongs above the window
         Vec3 to = who.position().add(0, 0.62, 0).subtract(player.getEyePosition());
         float yaw = (float)Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float)-Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
         player.setYRot(player.getYRot() + (((yaw - player.getYRot()) % 360 + 540) % 360 - 180) * 0.3F);
         player.setXRot(player.getXRot() + (pitch + 4 - player.getXRot()) * 0.3F);
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
      super.extractRenderState(g, mouseX, mouseY, partial);
      this.spots.clear();
      this.hint = null;
      this.shown = null;
      this.mx = mouseX;
      this.my = mouseY;
      double open = Math.min(1, (Motion.clock - this.opened + partial) / 7);
      open = 1 - Math.pow(1 - open, 3);
      int wide = Math.min(452, this.width - 12), x = (this.width - wide) / 2, y = this.height - (int)((TALL + 8) * open), bar = (int)(this.height * 0.075 * open);
      g.fill(0, 0, this.width, bar, 0xF0000000);
      g.fillGradient(0, y - 46, this.width, y + 30, 0x00000000, 0xC8000008);
      g.fill(0, y + 30, this.width, this.height, 0xC8000008);
      g.fill(0, this.height - 22, this.width, this.height, 0xF0000000);
      Lore.Tale story = Lore.ALL[this.tale];
      int color = Towns.COLORS[story.town()];
      if (this.kind != Tales.READ && bar > 12) {
         mid(g, "「" + story.title() + "」   " + Towns.NAMES[story.town()], this.width / 2, bar - 12, 0xFF000000 | FoeHud.mix(color, 0xFFFFFF, 0.2));
      }
      // the frame: its two ends keep their shape, the middle is as wide as the screen allows
      int side = 110, end = 24;
      pic(g, PANEL, x, y, side, TALL, 0, 0, side * 2, TALL * 2, 904, 216, -1);
      pic(g, PANEL, x + side, y, wide - side - end, TALL, side * 2, 0, 904 - (side + end) * 2, TALL * 2, 904, 216, -1);
      pic(g, PANEL, x + wide - end, y, end, TALL, 904 - end * 2, 0, end * 2, TALL * 2, 904, 216, -1);
      Said said = this.lines.get(Math.min(this.now, this.lines.size() - 1));
      int px = x + 12, py = y + 10;
      if (this.kind == Tales.READ) {
         item(g, new ItemStack(Tales.MEMORIES[this.tale]), px + 12, py + 12, 4);
         this.shown = null;
      } else if ("루미".equals(said.who)) {
         g.blit(RenderPipelines.GUI_TEXTURED, LUMI, px + 6, py + 6 + (int)Math.round(Math.sin(Motion.clock * 0.15) * 2), 0, 0, FACE - 12, FACE - 12, 112, 112, 112, 112);
      } else {
         Folk.One one = Folk.NAMED.get(said.who);
         LivingEntity who = one == null ? find(said.who) : null;
         if (one != null) {
            // nods along while the words appear
            double nod = typed() ? 0 : Math.abs(Math.sin((Motion.clock + partial) * 0.45)) * 2.2;
            g.blit(RenderPipelines.GUI_TEXTURED, Aetherfall.at("textures/folk/" + one.id() + "_f.png"), px + 1, py + 1 - (int)Math.round(nod), 0, 0, FACE - 2, FACE - 2, 224, 224, 224, 224);
         } else if (who != null) {
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, px, py, px + FACE, py + FACE, 62, 0.42F, px + FACE * 0.5F + 26, py + FACE * 0.42F, who);
         }
      }
      int tx = x + 116, room = wide - 116 - 22;
      txt(g, said.who, tx, y + 14, 0xFF000000 | FoeHud.mix(color, 0xFFFFFF, 0.35));
      g.fill(tx, y + 25, tx + Math.min(room, this.font.width(said.who) + 40), y + 26, 0x80E8C36A);
      int letters = (int)Math.min(said.text.length(), (Motion.clock - this.nowAt + partial) * 2);
      List<FormattedCharSequence> rows = this.font.split(Component.literal(said.text), room);
      int left = letters;
      for (int i = 0; i < Math.min(6, rows.size()); i++) {
         int[] n = {0};
         StringBuilder row = new StringBuilder();
         int most = left;
         rows.get(i).accept((index, style, point) -> {
            if (n[0]++ < most) {
               row.appendCodePoint(point);
            }
            return true;
         });
         left -= n[0];
         txt(g, row.toString(), tx, y + 32 + i * 11, 0xFFF0F4FF);
         if (left <= 0) {
            break;
         }
      }
      if (asking()) {
         int many = this.picks.size(), high = 22, top = y - many * high - 6, w = 0;
         for (String pick : this.picks) {
            w = Math.max(w, this.font.width(pick) + 44);
         }
         w = Math.min(wide - 8, Math.max(190, w));
         for (int i = 0; i < many; i++) {
            int which = i, bx = x + wide - w - 4, by = top + i * high;
            button(g, (i + 1) + ".  " + this.picks.get(i), bx, by, w, true, () -> pick(which));
         }
      } else if (typed()) {
         boolean last = this.now >= this.lines.size() - 1;
         String text = last ? "닫기" : "계속";
         int blink = (int)(150 + 90 * Math.sin(Motion.clock * 0.25));
         txt(g, text + " ▼", x + wide - 20 - this.font.width(text + " ▼"), y + TALL - 17, blink << 24 | 0xFFE3A0);
      }
   }
}