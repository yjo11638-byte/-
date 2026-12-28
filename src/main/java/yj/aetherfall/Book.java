package yj.aetherfall;

import static yj.aetherfall.Arts.BLADE;
import static yj.aetherfall.Arts.BOLT;
import static yj.aetherfall.Arts.FLAME;
import static yj.aetherfall.Arts.ICE;
import static yj.aetherfall.Arts.MIST;
import static yj.aetherfall.Arts.PETAL;
import static yj.aetherfall.Arts.PILLAR;
import static yj.aetherfall.Arts.PLAIN;
import static yj.aetherfall.Arts.QUAKE;
import static yj.aetherfall.Arts.ROCK;
import static yj.aetherfall.Arts.SLASH;
import static yj.aetherfall.Arts.SPIKE;
import static yj.aetherfall.Arts.STAR;
import static yj.aetherfall.Arts.VOID;
import static yj.aetherfall.Arts.art;
import static yj.aetherfall.Foes.BEAM;
import static yj.aetherfall.Foes.CAST;
import static yj.aetherfall.Foes.NOVA;
import static yj.aetherfall.Foes.ROAR;
import static yj.aetherfall.Foes.SHOOT;
import static yj.aetherfall.Foes.SLAM;
import static yj.aetherfall.Foes.STOMP;
import static yj.aetherfall.Foes.SWEEP;
import static yj.aetherfall.Foes.THRUST;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;

/** The arts of each giant, in the order of Foes.ALL. No two of them fight alike. */
final class Book {
   private static final String JUMP = "점프로 파도를 넘으세요", REFUGE = "빛나는 원 안으로 들어가세요", BREAK = "공격을 퍼부으면 저지할 수 있습니다", CLOSE = "보스에게 바짝 붙으세요", FLEE = "멀리 달아나세요";

   private Book() {
   }

   static final Arts.Art[][] ALL = {
      // 0 the fallen sentinel: columns and falling masonry
      {
         art("기둥 내려찍기", 3, 0, 16, 62, p -> {
            p.swing(SLAM, 27);
            p.line(p.me(), p.aim, 14, 1.7, 27, QUAKE, 1.1);
            if (p.rage) {
               p.line(p.me(), p.aim - 34, 12, 1.2, 40, QUAKE, 0.9);
               p.line(p.me(), p.aim + 34, 12, 1.2, 40, QUAKE, 0.9);
            }
         }),
         art("돌벽 휩쓸기", 3, 0, 9, 66, p -> {
            p.swing(SWEEP, 24);
            p.cone(p.aim, 72, 8.5, 24, SLASH, 1);
            p.after(26, () -> {
               p.swing(SWEEP, 22);
               p.cone(p.aim + 180, 80, 8, 22, SLASH, 1);
            });
         }),
         art("석문 지진", 2, 0, 16, 64, p -> {
            p.swing(STOMP, 24);
            p.circle(p.me(), 4, 24, QUAKE, 1);
            p.wave(p.me(), 17, 24, 0.42, 0.8);
         }).tell(JUMP),
         art("주춧돌 세례", 3, 7, 28, 88, p -> {
            p.swing(STOMP, 22);
            for (int i = 0; i < 3; i++) {
               p.after(i * 17, () -> p.chase(2.7, 30, ROCK, 0.9));
            }
         }).tell("멈추지 말고 계속 달리세요"),
         art("무너지는 천장", 2, 0, 24, 92, p -> {
            p.swing(ROAR, 24);
            for (int i = 0; i < 6; i++) {
               p.after(i * 9, () -> p.chase(2.7, 28, ROCK, 1));
            }
            for (int i = 0; i < 9; i++) {
               p.circle(p.spot(p.prey(), 2, 13), 2.4, 30 + i * 5, ROCK, 1);
            }
         }).raging(),
         art("쌍기둥 분쇄", 3, 0, 18, 88, p -> {
            p.swing(SLAM, 26);
            p.cross(p.me(), p.aim, 4, 15, 1.5, 26, QUAKE, 1.1);
            p.after(26, () -> {
               p.swing(SLAM, 26);
               p.cross(p.me(), p.aim + 45, 4, 15, 1.5, 26, QUAKE, 1.1);
            });
            p.after(54, () -> p.circle(p.me(), 5.5, 24, QUAKE, 1.2));
         }).raging(),
         art("고대의 심판", 1, 0, 30, 132, p -> {
            p.channel(100);
            p.ring(p.me(), 4.6, 44, 104, PILLAR, 2.2);
         }).greatest().tell(CLOSE),
      },
      // 1 Valgar: an oath in three blows
      {
         art("맹세의 돌격", 3, 7, 26, 74, p -> {
            p.charge(p.aim, 16, 1.7, 24, 1.2);
            p.after(42, () -> {
               p.again();
               p.swing(THRUST, 22);
               p.line(p.me(), p.aim, 9, 1.4, 22, SLASH, 1.1);
            });
         }),
         art("세 번의 맹세", 4, 0, 9, 84, p -> {
            p.swing(SWEEP, 21);
            p.cone(p.aim - 20, 60, 8, 21, SLASH, 0.9);
            p.after(20, () -> {
               p.again();
               p.swing(SWEEP, 20);
               p.cone(p.aim + 20, 60, 8, 20, SLASH, 0.9);
            });
            p.after(42, () -> {
               p.again();
               p.swing(SLAM, 32);
               p.circle(p.ahead(4), 4.4, 32, QUAKE, 1.4);
            });
         }),
         art("방패 강타", 2, 0, 7, 46, p -> {
            p.swing(STOMP, 20);
            p.circle(p.me(), 5.5, 20, QUAKE, 1);
         }),
         art("사슬 창", 3, 7, 28, 78, p -> {
            p.swing(THRUST, 27);
            p.aimed(24, 0.9, 27, SLASH, 1);
            p.after(24, () -> {
               p.swing(THRUST, 27);
               p.aimed(24, 0.9, 27, SLASH, 1);
            });
         }),
         art("강철 폭풍", 3, 0, 14, 108, p -> {
            p.beams(2, p.aim + 90, 9.5, 0.9, 28, 66, 4.6, 1);
            for (int i = 0; i < 4; i++) {
               p.after(8 + i * 20, () -> p.swing(SWEEP, 20));
            }
         }).raging().tell("칼날이 도는 방향으로 함께 도세요"),
         art("처형 도약", 3, 5, 20, 82, p -> {
            Vec3 at = p.leap(p.you);
            p.circle(at, 5, 30, QUAKE, 1.5);
            p.wave(at, 14, 34, 0.45, 0.8);
         }).raging().tell(JUMP),
         art("피의 맹세", 1, 0, 30, 138, p -> {
            p.channel(100);
            for (int k = 0; k < 3; k++) {
               int turn = k;
               p.after(k * 24, () -> p.cross(p.me(), p.aim + turn * 20, 6, 17, 0.9, 32, BLADE, 1.1));
            }
            p.circle(p.me(), 10, 104, BLADE, 2.2);
         }).greatest().tell(BREAK),
      },
      // 2 Seraphine: starlight, drawn as constellations
      {
         art("별비", 3, 0, 28, 70, p -> {
            p.swing(CAST, 24);
            for (int i = 0; i < 5; i++) {
               p.after(i * 9, () -> p.chase(2.4, 25, STAR, 0.9));
            }
         }),
         art("흩어지는 성광", 3, 0, 22, 52, p -> {
            p.swing(Foes.LINE, 25);
            for (int i = -1; i <= 1; i++) {
               p.line(p.me(), p.aim + i * 24, 18, 0.9, 25, PILLAR, 1);
            }
         }),
         art("별의 고리", 2, 0, 16, 88, p -> {
            p.swing(NOVA, 36);
            p.ring(p.me(), 5, 15, 36, PILLAR, 1.1);
            p.after(34, () -> p.circle(p.me(), 5.6, 32, STAR, 1.2));
         }).tell("안으로 들어갔다가, 곧바로 밖으로"),
         art("별자리 잇기", 3, 0, 24, 92, p -> {
            p.swing(CAST, 30);
            Vec3 c = p.you;
            float turn = p.dice.nextFloat() * 72;
            for (int i = 0; i < 5; i++) {
               Vec3 a = Arts.Play.off(c, turn + i * 72, 9);
               p.circle(a, 1.8, 28 + i * 4, STAR, 0.9);
               p.stroke(a, turn + i * 72 + 162, 17.1, 0.75, 44 + i * 5, PILLAR, 1);
            }
         }).raging(),
         art("유성군", 3, 0, 28, 84, p -> {
            p.swing(CAST, 24);
            for (int i = 0; i < 14; i++) {
               p.circle(p.spot(p.prey(), 0, 11), 2.6, 26 + i * 3, STAR, 1);
            }
         }).raging(),
         art("꺼져가는 별", 1, 0, 30, 140, p -> {
            p.channel(108);
            p.circle(p.me(), 11.5, 112, STAR, 2.4);
            p.after(40, () -> p.pull(56, 0.030));
         }).greatest().tell(FLEE),
      },
      // 3 Morgas: the scythe that comes back
      {
         art("수확", 3, 0, 11, 56, p -> {
            p.swing(SWEEP, 30);
            p.moon(p.aim, 105, 2.2, 10.5, 30, SLASH, 1.3);
         }).tell("낫의 안쪽은 비어 있습니다"),
         art("망자의 손", 3, 0, 26, 72, p -> {
            p.swing(CAST, 24);
            for (int i = 0; i < 5; i++) {
               p.after(i * 10, () -> p.chase(2, 26, SPIKE, 0.9));
            }
         }),
         art("돌아오는 낫", 3, 3, 22, 78, p -> {
            p.swing(THRUST, 24);
            Vec3 far = p.ahead(27);
            p.line(p.me(), p.aim, 18, 1.6, 24, SLASH, 1.1);
            p.after(26, () -> p.line(far, p.aim + 180, 18, 1.6, 24, SLASH, 1.1));
         }).tell("낫은 던진 길로 되돌아옵니다"),
         art("죽음의 시계", 3, 0, 20, 158, p -> {
            p.hold(BEAM, 146);
            p.beams(1, p.aim + 120, 17, 0.9, 32, 112, 1.7, 1);
            p.beams(1, p.aim - 120, 10, 1.1, 32, 112, -3.1, 1);
         }).raging().tell("두 시곗바늘 사이에 서세요"),
         art("묘지 개방", 2, 0, 24, 84, p -> {
            p.swing(STOMP, 30);
            p.cross(p.me(), p.aim + 22, 8, 15, 0.9, 30, SPIKE, 1);
            p.after(34, () -> p.adds(EntityTypes.HUSK, 3));
            p.after(36, () -> p.cross(p.me(), p.aim, 8, 15, 0.9, 26, SPIKE, 1));
         }).raging(),
         art("영혼 징수", 1, 0, 30, 146, p -> {
            p.channel(90);
            p.circle(p.me(), 7, 94, VOID, 2.3);
            p.after(10, () -> p.pull(82, 0.042));
            p.after(94, () -> p.ring(p.me(), 6, 18, 34, SPIKE, 1.2));
         }).greatest().tell("끌려가지 말고 버티세요"),
      },
      // 4 Neria: a hunter who is never where she was
      {
         art("세 갈래 화살", 4, 0, 26, 46, p -> {
            p.swing(SHOOT, 20);
            for (int i = -1; i <= 1; i++) {
               p.line(p.me(), p.aim + i * 14, 22, 0.7, 20, SLASH, 0.9);
            }
         }),
         art("균열 걸음", 3, 0, 12, 60, p -> {
            p.circle(p.me(), 4.2, 24, VOID, 1);
            p.blink(11, p.aim + 180);
            p.after(12, () -> {
               p.again();
               p.swing(SHOOT, 22);
               p.line(p.me(), p.aim, 22, 0.8, 22, SLASH, 1.1);
            });
         }),
         art("화살비", 3, 0, 28, 58, p -> {
            p.swing(CAST, 24);
            Vec3 c = p.you;
            for (int x = -1; x <= 1; x++) {
               for (int z = -1; z <= 1; z++) {
                  p.circle(c.add(x * 3.7 + p.dice.nextDouble() - 0.5, 0, z * 3.7 + p.dice.nextDouble() - 0.5), 1.8, 24 + (x + z + 2) * 4, BLADE, 0.9);
               }
            }
         }),
         art("갈라지는 화살", 3, 0, 26, 74, p -> {
            p.swing(SHOOT, 20);
            p.line(p.me(), p.aim, 21, 0.8, 20, SLASH, 1);
            for (int i = 1; i <= 3; i++) {
               p.after(12 + i * 4, () -> { });
               Vec3 at = p.ahead(i * 6);
               p.after(18 + i * 4, () -> p.cross(at, p.aim + 45, 4, 6.5, 0.7, 24, PILLAR, 0.9));
            }
         }).raging(),
         art("그림자 사냥", 3, 0, 26, 112, p -> {
            for (int i = 0; i < 4; i++) {
               p.after(i * 26, () -> {
                  p.blink(7.5, p.dice.nextFloat() * 360);
                  p.swing(THRUST, 20);
                  p.line(p.me(), p.aim, 15, 1, 20, SLASH, 1);
               });
            }
         }).raging(),
         art("하늘을 꿰뚫는 화살", 1, 0, 30, 124, p -> {
            p.channel(90);
            p.aimed(30, 2.7, 94, PILLAR, 2.5);
            p.after(34, () -> p.chase(2.2, 26, BLADE, 0.8));
            p.after(56, () -> p.chase(2.2, 26, BLADE, 0.8));
         }).greatest().tell("조준이 멈추는 순간 옆으로 피하세요"),
      },
      // 5 Aldric: a court of swords
      {
         art("왕의 검진", 3, 0, 28, 62, p -> {
            p.swing(CAST, 24);
            for (int i = 0; i < 6; i++) {
               p.circle(Arts.Play.off(p.you, i * 60 + 30, 4.6), 1.9, 24, BLADE, 0.9);
            }
            Vec3 c = p.you;
            p.after(20, () -> p.circle(c, 3.4, 26, BLADE, 1.2));
         }).tell("검의 틈으로 빠져나가세요"),
         art("왕가의 참격", 4, 0, 10, 64, p -> {
            p.swing(SWEEP, 24);
            p.cone(p.aim, 65, 9, 24, SLASH, 1);
            p.after(24, () -> {
               p.again();
               p.swing(THRUST, 24);
               p.line(p.me(), p.aim, 13, 1.4, 24, SLASH, 1.1);
            });
         }),
         art("왕의 칙령", 3, 0, 18, 78, p -> {
            p.swing(SLAM, 30);
            p.cross(p.me(), p.aim, 4, 17, 1.6, 30, QUAKE, 1.1);
            p.after(28, () -> p.cross(p.me(), p.aim + 45, 4, 17, 1.6, 28, PILLAR, 1.1));
         }),
         art("망국의 검우", 3, 0, 26, 96, p -> {
            p.swing(CAST, 30);
            for (int i = -3; i <= 3; i++) {
               Vec3 at = Arts.Play.off(p.you, p.aim, i * 3.6);
               p.cut(at, p.aim + 90, 24, 1.6, (i & 1) == 0 ? 32 : 58, BLADE, 1.1);
            }
         }).raging().tell("먼저 떨어진 줄로 옮겨 가세요"),
         art("폐위", 3, 4, 20, 86, p -> {
            Vec3 at = p.leap(p.you);
            p.circle(at, 5.2, 30, QUAKE, 1.4);
            p.after(30, () -> p.cross(at, p.aim, 8, 14, 1.0, 26, BLADE, 1));
         }).raging(),
         art("마지막 칙령", 1, 0, 30, 140, p -> {
            p.channel(108);
            p.refuge(3.2, 112, BLADE, 2.6);
            p.after(36, () -> p.chase(2.4, 28, BLADE, 0.8));
         }).greatest().tell(REFUGE),
      },
      // 6 Setra: the sun's own light
      {
         art("태양의 눈길", 3, 0, 20, 88, p -> {
            int way = p.dice.nextBoolean() ? 1 : -1;
            p.hold(BEAM, 78);
            p.beams(1, p.aim - way * 72, 19, 1.1, 28, 48, way * 3.0, 1.1);
         }).tell("빛줄기와 반대로 돌아 넘어가세요"),
         art("모래 함정", 3, 0, 26, 56, p -> {
            p.swing(CAST, 24);
            for (var one : p.players()) {
               p.pool(one.position(), 3.4, 26, 130, PLAIN, 0.5);
            }
            p.pool(p.spot(p.you, 4, 7), 3.4, 32, 120, PLAIN, 0.5);
            p.after(22, () -> p.chase(2.4, 26, PILLAR, 1));
         }),
         art("태양 원반", 3, 0, 24, 62, p -> {
            p.swing(NOVA, 24);
            for (int i = 0; i < 10; i++) {
               p.shot(p.aim + i * 36, 0, 24, 0.5, 0, 0.8);
               p.shot(p.aim + 18 + i * 36, 0, 40, 0.42, 0, 0.8);
            }
         }),
         art("정오", 3, 0, 20, 158, p -> {
            int way = p.dice.nextBoolean() ? 1 : -1;
            p.hold(BEAM, 146);
            p.beams(4, p.aim + 45, 17, 0.8, 36, 108, way * 1.55, 1.1);
         }).raging().tell("빛줄기 사이에서 함께 도세요"),
         art("피라미드", 3, 0, 24, 82, p -> {
            p.swing(CAST, 28);
            for (int ring = 0; ring < 3; ring++) {
               double half = 7.5 - ring * 2.6;
               for (int i = 0; i < 4; i++) {
                  p.stroke(Arts.Play.off(Arts.Play.off(p.you, p.aim + i * 90, half), p.aim + i * 90 + 90, -half), p.aim + i * 90 + 90, half * 2, 1.0, 28 + ring * 14, PILLAR, 1);
               }
            }
            p.circle(p.you, 2, 70, PILLAR, 1.3);
         }).raging().tell("무너지는 벽을 밖으로 넘어가세요"),
         art("일식", 1, 0, 30, 168, p -> {
            p.channel(60);
            p.ring(p.me(), 6, 44, 64, PILLAR, 1.8);
            p.after(58, () -> {
               p.swing(NOVA, 36);
               p.circle(p.me(), 7, 40, FLAME, 1.8);
            });
            p.after(96, () -> {
               p.swing(NOVA, 36);
               p.ring(p.me(), 6, 44, 40, PILLAR, 1.8);
            });
         }).greatest().tell("안으로, 밖으로, 다시 안으로"),
      },
      // 7 Iskaria: ice that waits for whoever stops
      {
         art("얼음 창", 4, 0, 24, 66, p -> {
            for (int i = 0; i < 3; i++) {
               p.after(i * 14, () -> {
                  p.again();
                  p.swing(CAST, 22);
                  p.line(p.me(), p.aim, 18, 1, 22, ICE, 0.9);
               });
            }
         }),
         art("서리 숨결", 3, 0, 14, 58, p -> {
            p.hold(BEAM, 44);
            p.cone(p.aim, 36, 15, 30, ICE, 1.1);
         }),
         art("빙결의 꽃", 3, 0, 26, 74, p -> {
            p.swing(CAST, 34);
            p.chase(3, 34, ICE, 1);
            p.after(24, () -> {
               Vec3 c = p.prey();
               for (int i = 0; i < 6; i++) {
                  p.circle(Arts.Play.off(c, i * 60, 4.4), 1.9, 28, ICE, 0.9);
               }
            });
         }).tell("한가운데로 돌아오세요"),
         art("얼음 미궁", 3, 0, 26, 96, p -> {
            p.swing(CAST, 32);
            Vec3 c = p.you;
            for (int i = -2; i <= 2; i++) {
               p.cut(Arts.Play.off(c, p.aim + 90, i * 4.4), p.aim, 24, 1.2, 34, ICE, 1);
               int k = i;
               p.after(28, () -> p.cut(Arts.Play.off(c, p.aim, k * 4.4), p.aim + 90, 24, 1.2, 32, ICE, 1));
            }
         }).raging(),
         art("수정 감옥", 3, 0, 24, 84, p -> {
            p.swing(CAST, 26);
            Vec3 c = p.you;
            p.ring(c, 2.6, 6.5, 26, ICE, 1.1);
            p.after(26, () -> p.circle(c, 4.2, 28, ICE, 1.3));
         }).raging().tell("감옥이 솟은 뒤 곧바로 나오세요"),
         art("절대영도", 1, 0, 30, 150, p -> {
            p.channel(120);
            p.still(30, 40, 82, 1.2);
            p.after(30, () -> p.chase(2.6, 30, ICE, 0.8));
            p.after(70, () -> p.chase(2.6, 30, ICE, 0.8));
         }).greatest().tell("멈추면 얼어붙습니다. 계속 움직이세요"),
      },
      // 8 Kaan: a pair of blades and the jungle itself
      {
         art("쌍검 난무", 4, 0, 9, 74, p -> {
            for (int i = 0; i < 4; i++) {
               int k = i;
               p.after(i * 12, () -> {
                  p.again();
                  p.swing(k % 2 == 0 ? SWEEP : THRUST, 20);
                  p.cone(p.aim + (k % 2 == 0 ? -28 : 28), 44, 7.6, 20, SLASH, 0.75);
               });
            }
         }),
         art("맹수의 도약", 3, 5, 20, 78, p -> {
            p.circle(p.leap(p.you), 4.2, 30, QUAKE, 1.1);
            p.after(36, () -> {
               p.again();
               p.circle(p.leap(p.you), 4.2, 30, QUAKE, 1.1);
            });
         }),
         art("덩굴 채찍", 3, 0, 26, 60, p -> {
            p.swing(CAST, 26);
            for (int i = 0; i < 5; i++) {
               float a = i * 72 + p.dice.nextInt(40);
               p.line(Arts.Play.off(p.you, a, 9), a + 180, 12, 0.8, 26 + i * 5, SPIKE, 0.9);
            }
         }),
         art("밀림의 포효", 3, 0, 20, 104, p -> {
            p.swing(ROAR, 24);
            for (int i = 0; i < 3; i++) {
               p.after(i * 24, () -> p.wave(p.me(), 17, 26, 0.44, 0.8));
            }
            p.after(50, () -> p.swing(ROAR, 24));
         }).raging().tell(JUMP),
         art("독안개", 2, 0, 26, 56, p -> {
            p.swing(CAST, 24);
            for (int i = 0; i < 5; i++) {
               p.pool(i == 0 ? p.you : p.spot(p.you, 4, 10), 3.2, 28 + i * 4, 150, MIST, 0.45);
            }
         }).raging(),
         art("사냥의 춤", 1, 0, 30, 178, p -> {
            for (int i = 0; i < 6; i++) {
               p.after(i * 23, () -> {
                  p.blink(4.5, p.dice.nextFloat() * 360);
                  p.swing(SWEEP, 18);
                  p.cone(p.aim, 62, 7.5, 18, SLASH, 0.9);
               });
            }
            p.after(140, () -> {
               p.again();
               p.swing(SLAM, 32);
               p.circle(p.me(), 7.5, 32, SPIKE, 1.9);
            });
         }).greatest(),
      },
      // 9 Malakai: a mass said backwards
      {
         art("어둠의 성호", 3, 0, 26, 58, p -> {
            p.swing(CAST, 28);
            p.cross(p.you, p.aim, 4, 9, 1.2, 28, PILLAR, 1);
            Vec3 c = p.you;
            p.after(18, () -> p.cross(c, p.aim + 45, 4, 9, 1.2, 28, PILLAR, 1));
         }),
         art("검은 미사", 3, 0, 24, 74, p -> {
            p.hold(BEAM, 64);
            for (int i = 0; i < 18; i++) {
               p.shot(p.aim + i * 27, 0, 12 + i * 3, 0.45, 0, 0.75);
               p.shot(p.aim + 180 + i * 27, 0, 12 + i * 3, 0.45, 0, 0.75);
            }
         }),
         art("저주의 낙인", 3, 0, 28, 86, p -> {
            p.swing(CAST, 24);
            for (int i = 0; i < 3; i++) {
               p.after(i * 17, () -> p.chase(3.1, 38, VOID, 1));
            }
         }),
         art("타락한 세례", 3, 0, 20, 92, p -> {
            int way = p.dice.nextBoolean() ? 90 : -90;
            p.swing(NOVA, 36);
            p.cone(p.aim + way, 90, 20, 36, PILLAR, 1.2);
            p.after(30, () -> {
               p.swing(NOVA, 36);
               p.cone(p.aim - way, 90, 20, 36, PILLAR, 1.2);
            });
         }).raging().tell("반대편으로 건너가세요"),
         art("종언의 종", 3, 0, 20, 118, p -> {
            p.swing(STOMP, 24);
            p.circle(p.me(), 4, 26, BOLT, 1);
            for (int i = 1; i < 4; i++) {
               p.ring(p.me(), i * 4, i * 4 + 4, 26 + i * 13, BOLT, 1);
            }
            p.after(64, () -> {
               p.swing(STOMP, 24);
               for (int i = 3; i >= 1; i--) {
                  p.ring(p.me(), i * 4, i * 4 + 4, 24 + (3 - i) * 13, BOLT, 1);
               }
            });
         }).raging().tell("이미 울린 자리로 들어가세요"),
         art("역십자 심판", 1, 0, 30, 158, p -> {
            p.channel(124);
            for (int i = 0; i < 3; i++) {
               int k = i;
               p.after(i * 26, () -> p.cross(p.me(), p.aim + k * 30, 4, 18, 1.5, 30, PILLAR, 1));
            }
            p.after(44, () -> p.refuge(3.1, 84, VOID, 2.6));
         }).greatest().tell(REFUGE),
      },
      // 10 Bron: the arena trembles
      {
         art("투신의 돌진", 3, 6, 28, 84, p -> {
            p.charge(p.aim, 17, 2, 22, 1.3);
            p.after(40, () -> {
               p.again();
               p.charge(p.aim, 17, 2, 20, 1.3);
            });
         }),
         art("대지 분쇄", 3, 0, 20, 74, p -> {
            Vec3 at = p.leap(p.you);
            p.circle(at, 5, 30, QUAKE, 1.3);
            p.wave(at, 14, 32, 0.45, 0.8);
         }).tell(JUMP),
         art("전쟁의 주먹", 4, 0, 14, 66, p -> {
            p.swing(SLAM, 26);
            for (int i = 0; i < 4; i++) {
               p.circle(p.ahead(3.5 + i * 4.2), 2.8 + i * 0.25, 26 + i * 7, QUAKE, 1.1);
            }
         }),
         art("연속 분쇄", 3, 0, 12, 118, p -> {
            for (int i = 0; i < 5; i++) {
               int k = i;
               p.after(i * 19, () -> {
                  p.swing(k % 2 == 0 ? SLAM : STOMP, 24);
                  p.circle(p.me(), 3.4 + k * 1.7, 24, QUAKE, 0.9 + k * 0.1);
               });
            }
         }).raging().tell("칠 때마다 넓어집니다. 물러나세요"),
         art("투기장의 함성", 3, 0, 26, 92, p -> {
            p.swing(ROAR, 24);
            p.wave(p.me(), 18, 26, 0.5, 0.8);
            p.wave(p.spot(p.you, 5, 9), 16, 46, 0.42, 0.8);
            p.wave(p.spot(p.you, 5, 9), 16, 66, 0.42, 0.8);
         }).raging().tell(JUMP),
         art("멸진격", 1, 0, 30, 206, p -> {
            for (int i = 0; i < 4; i++) {
               p.after(i * 36, () -> {
                  p.again();
                  p.charge(p.aim, 18, 2.2, 20, 1.3);
                  p.pool(p.me(), 3, 22, 110, FLAME, 0.5);
               });
            }
            p.after(148, () -> {
               p.swing(SLAM, 42);
               p.circle(p.me(), 9.5, 42, QUAKE, 2);
            });
         }).greatest(),
      },
      // 11 Hakuren: one cut, long before it is seen
      {
         art("발도", 4, 0, 20, 44, p -> {
            p.swing(Foes.LINE, 18);
            p.line(p.me(), p.aim, 17, 1, 18, SLASH, 1.2);
            p.after(17, () -> p.dash(p.aim, 7, 1.6, 0));
         }),
         art("벚꽃 베기", 4, 0, 9, 56, p -> {
            p.swing(SWEEP, 21);
            p.cone(p.aim, 78, 8, 21, PETAL, 0.9);
            p.after(16, () -> {
               p.swing(SWEEP, 20);
               p.cone(p.aim + 180, 78, 8, 20, PETAL, 0.9);
            });
         }),
         art("잔영", 3, 0, 28, 66, p -> {
            p.blink(4.5, p.aim);
            p.swing(THRUST, 20);
            p.line(p.me(), p.aim, 11, 1.1, 20, SLASH, 1.1);
            p.after(28, () -> {
               p.blink(4.5, p.dice.nextFloat() * 360);
               p.swing(THRUST, 20);
               p.line(p.me(), p.aim, 11, 1.1, 20, SLASH, 1.1);
            });
         }).tell("뒤를 조심하세요"),
         art("만개", 3, 0, 24, 58, p -> {
            p.swing(CAST, 28);
            for (int i = 0; i < 5; i++) {
               p.cut(p.you, p.aim + i * 36, 21, 0.7, 28, PETAL, 1.1);
            }
         }).raging().tell("꽃잎 사이로 벗어나세요"),
         art("꽃보라", 3, 0, 16, 112, p -> {
            int way = p.dice.nextBoolean() ? 1 : -1;
            p.beams(3, p.aim + 60, 11, 0.7, 28, 72, way * 3.4, 1);
            for (int i = 0; i < 4; i++) {
               p.after(8 + i * 20, () -> p.swing(SWEEP, 20));
            }
            p.after(30, () -> p.chase(2.4, 30, PETAL, 0.9));
         }).raging(),
         art("낙화", 1, 0, 30, 128, p -> {
            p.hold(CAST, 24);
            Vec3 c = p.you;
            for (int i = 0; i < 15; i++) {
               int k = i;
               p.after(i * 4, () -> {
                  Vec3 at = Arts.Play.off(c, p.dice.nextFloat() * 360, p.dice.nextDouble() * 9);
                  p.cut(at, k * 47, 28, 0.65, 92 - k * 4, SLASH, 2);
               });
            }
            p.after(72, () -> p.swing(Foes.LINE, 22));
         }).greatest().tell("선이 지나지 않는 틈에 서세요"),
      },
      // 12 Ignis: a calamity that leaves the ground burning
      {
         art("용암 일격", 3, 0, 14, 72, p -> {
            p.swing(SLAM, 27);
            p.circle(p.ahead(3.5), 4, 27, QUAKE, 1.2);
            for (int i = -1; i <= 1; i++) {
               p.line(p.ahead(3), p.aim + i * 28, 14, 1.2, 42, FLAME, 1);
            }
         }),
         art("화염 숨결", 3, 0, 16, 86, p -> {
            p.hold(BEAM, 74);
            p.cone(p.aim, 30, 16, 30, FLAME, 1.1);
            p.after(30, () -> {
               p.again();
               p.cone(p.aim, 30, 16, 26, FLAME, 1.1);
            });
         }),
         art("불기둥", 3, 0, 28, 76, p -> {
            p.swing(CAST, 24);
            for (int i = 0; i < 4; i++) {
               p.after(i * 12, () -> {
                  p.chase(2.7, 27, FLAME, 1);
                  Vec3 at = p.prey();
                  p.after(20, () -> p.pool(at, 2.2, 20, 90, FLAME, 0.45));
               });
            }
         }),
         art("재앙의 비", 3, 0, 28, 96, p -> {
            p.swing(ROAR, 24);
            for (int i = 0; i < 16; i++) {
               p.circle(i % 4 == 0 ? p.spot(p.prey(), 0, 3) : p.spot(p.prey(), 2, 15), 2.8, 28 + i * 3, STAR, 1.1);
            }
         }).raging(),
         art("지옥문", 3, 0, 26, 100, p -> {
            p.swing(SLAM, 34);
            for (int i = -3; i <= 3; i++) {
               p.cut(Arts.Play.off(p.you, p.aim + 90, i * 3.6), p.aim, 26, 1.6, (i & 1) == 0 ? 34 : 62, FLAME, 1.2);
            }
         }).raging().tell("불길이 꺼진 줄로 건너가세요"),
         art("종말의 불꽃", 1, 0, 30, 188, p -> {
            p.channel(150);
            p.refuge(3.2, 80, FLAME, 2.2);
            p.after(76, () -> p.refuge(3.2, 78, FLAME, 2.2));
         }).greatest().tell("원이 두 번 바뀝니다"),
      },
      // 13 Eldrin: a stag made of stars
      {
         art("별뿔 돌격", 4, 6, 30, 58, p -> p.charge(p.aim, 19, 1.9, 22, 1.3)),
         art("뿔 치켜들기", 3, 0, 9, 62, p -> {
            p.swing(SWEEP, 21);
            p.cone(p.aim, 56, 8, 21, QUAKE, 1);
            p.after(24, () -> {
               p.swing(STOMP, 24);
               p.circle(p.me(), 5, 24, STAR, 1.1);
            });
         }),
         art("별꽃", 3, 0, 20, 66, p -> {
            p.swing(CAST, 26);
            for (int i = 0; i < 6; i++) {
               p.circle(Arts.Play.off(p.me(), p.aim + i * 60, 4.6), 2.3, 26, STAR, 1);
               p.circle(Arts.Play.off(p.me(), p.aim + 30 + i * 60, 9), 2.6, 38, STAR, 1);
            }
         }),
         art("은하수 질주", 3, 0, 30, 126, p -> {
            for (int i = 0; i < 3; i++) {
               p.after(i * 38, () -> {
                  p.again();
                  p.charge(p.aim, 18, 1.8, 20, 1.2);
                  for (int k = 1; k < 5; k++) {
                     p.circle(p.ahead(k * 4), 2.2, 40 + k * 3, STAR, 0.9);
                  }
               });
            }
         }).raging().tell("지나간 길에서 별이 터집니다"),
         art("별자리 숲", 3, 0, 20, 102, p -> {
            p.swing(STOMP, 24);
            p.circle(p.me(), 3.5, 24, SPIKE, 1);
            for (int i = 0; i < 4; i++) {
               p.ring(p.me(), 3.5 + i * 3.4, 6.9 + i * 3.4, 38 + i * 14, SPIKE, 1);
            }
         }).raging().tell("숲이 지나간 안쪽으로 들어가세요"),
         art("수호령의 비", 1, 0, 30, 186, p -> {
            p.channel(150);
            for (int i = 0; i < 3; i++) {
               p.after(i * 48, () -> p.refuge(3.4, 56, STAR, 1.7));
            }
         }).greatest().tell("원을 따라 달리세요"),
      },
      // 14 Prisma: light bent by crystal
      {
         art("굴절 광선", 3, 0, 22, 62, p -> {
            p.swing(CAST, 24);
            p.line(p.me(), p.aim, 9, 1.1, 24, PILLAR, 1);
            for (int i = -1; i <= 1; i++) {
               p.line(p.ahead(9), p.aim + i * 42, 11, 0.9, 36, PILLAR, 1);
            }
         }),
         art("수정 가시", 3, 0, 28, 60, p -> {
            p.swing(CAST, 22);
            for (int i = 0; i < 7; i++) {
               p.circle(p.ahead(2.5 + i * 2.7), 1.9, 22 + i * 4, SPIKE, 1);
               p.circle(Arts.Play.off(p.me(), p.aim + 180, 2.5 + i * 2.7), 1.9, 22 + i * 4, SPIKE, 1);
            }
         }),
         art("공명", 3, 0, 16, 96, p -> {
            p.swing(NOVA, 26);
            p.circle(p.me(), 5, 26, SPIKE, 1);
            p.ring(p.me(), 5, 11, 46, SPIKE, 1);
            p.circle(p.me(), 5, 68, SPIKE, 1);
         }).tell("밖으로, 안으로, 다시 밖으로"),
         art("만화경", 3, 0, 18, 164, p -> {
            int way = p.dice.nextBoolean() ? 1 : -1;
            p.hold(BEAM, 152);
            p.beams(6, p.aim + 30, 16, 0.6, 40, 108, way * 1.15, 1);
         }).raging().tell("빛살과 함께 천천히 도세요"),
         art("거울 파편", 3, 0, 26, 92, p -> {
            p.swing(CAST, 26);
            for (int wave = 0; wave < 2; wave++) {
               int turn = wave * 45;
               p.after(wave * 26, () -> {
                  Vec3 c = p.prey();
                  for (int i = 0; i < 4; i++) {
                     Vec3 at = Arts.Play.off(c, p.aim + turn + i * 90, 9.5);
                     p.circle(at, 1.4, 18, SPIKE, 0.8);
                     p.line(at, p.aim + turn + i * 90 + 180, 19, 0.8, 34, PILLAR, 1);
                  }
               });
            }
         }).raging(),
         art("붕괴", 1, 0, 30, 142, p -> {
            p.channel(104);
            p.circle(p.me(), 8, 108, VOID, 2.4);
            p.after(16, () -> p.pull(88, 0.040));
            p.after(108, () -> p.cross(p.me(), p.aim, 8, 17, 0.9, 26, SPIKE, 1));
         }).greatest().tell("끌려가지 말고 버티세요"),
      },
      // 15 Barkan: fists and lava
      {
         art("용암 주먹", 4, 0, 11, 54, p -> {
            p.swing(SLAM, 26);
            Vec3 at = p.ahead(4);
            p.circle(at, 4.5, 26, FLAME, 1.2);
            p.pool(at, 3.4, 30, 110, FLAME, 0.5);
         }),
         art("폭군의 도약", 3, 5, 28, 60, p -> p.circle(p.leap(p.you), 5.6, 30, QUAKE, 1.4)),
         art("마그마 파도", 3, 0, 18, 84, p -> {
            p.swing(STOMP, 22);
            p.wave(p.me(), 17, 22, 0.42, 0.9);
            p.after(24, () -> {
               p.swing(STOMP, 22);
               p.wave(p.me(), 17, 22, 0.42, 0.9);
            });
         }).tell(JUMP),
         art("화산 분출", 3, 0, 28, 88, p -> {
            p.swing(ROAR, 24);
            for (int i = 0; i < 12; i++) {
               Vec3 at = i % 3 == 0 ? p.spot(p.you, 0, 4) : p.spot(p.prey(), 2, 14);
               p.circle(at, 2.7, 28 + i * 4, ROCK, 1.1);
               if (i % 3 == 0) {
                  p.pool(at, 2.6, 32 + i * 4, 110, FLAME, 0.45);
               }
            }
         }).raging(),
         art("대지 가르기", 3, 0, 20, 82, p -> {
            p.swing(SLAM, 30);
            for (int i = -2; i <= 2; i++) {
               p.line(p.me(), p.aim + i * 26, 19, 1.4, 30, FLAME, 1.1);
            }
            p.after(26, () -> {
               p.swing(SLAM, 26);
               for (int i = -2; i <= 1; i++) {
                  p.line(p.me(), p.aim + 13 + i * 26, 19, 1.4, 26, FLAME, 1.1);
               }
            });
         }).raging().tell("먼저 갈라진 틈으로 옮겨 가세요"),
         art("왕좌의 분노", 1, 0, 30, 172, p -> {
            for (int i = 0; i < 3; i++) {
               int k = i;
               p.after(i * 44, () -> {
                  p.again();
                  Vec3 at = p.leap(p.you);
                  p.circle(at, 5 + k * 1.4, 30, FLAME, 1.4 + k * 0.3);
                  p.wave(at, 15, 32, 0.45, 0.8);
               });
            }
            p.after(136, () -> p.adds(EntityTypes.MAGMA_CUBE, 3));
         }).greatest().tell(JUMP),
      },
      // 16 Orbos: it looks back
      {
         art("응시", 4, 0, 24, 112, p -> {
            p.hold(BEAM, 100);
            p.gazeBeam(23, 0.9, 30, 70, 1.35, 1.1);
         }).tell("한 방향으로 계속 달리세요"),
         art("심연의 눈물", 3, 0, 26, 60, p -> {
            p.swing(NOVA, 24);
            for (int i = 0; i < 6; i++) {
               p.shot(p.aim + (i - 2.5) * 34, 0, 20 + i * 4, 0.33, 2.6, 0.85);
            }
         }),
         art("암흑 시야", 3, 0, 18, 58, p -> {
            p.swing(CAST, 34);
            p.cone(p.aim, 52, 19, 34, VOID, 1.2);
         }).tell("눈의 뒤편으로 돌아가세요"),
         art("천 개의 눈", 3, 0, 26, 92, p -> {
            p.swing(CAST, 26);
            for (int i = 0; i < 8; i++) {
               float a = i * 135 + p.dice.nextInt(24);
               p.after(i * 6, () -> {
                  Vec3 c = p.prey();
                  p.line(Arts.Play.off(c, a, 11), a + 180, 20, 0.7, 28, PILLAR, 0.9);
               });
            }
         }).raging(),
         art("눈을 감아라", 3, 0, 24, 82, p -> {
            p.hold(BEAM, 60);
            p.gaze(26, 56, 1.9);
         }).raging().tell("보스를 쳐다보지 마세요"),
         art("심연의 부름", 1, 0, 30, 148, p -> {
            p.channel(100);
            p.circle(p.me(), 7.5, 104, VOID, 2.4);
            p.after(8, () -> p.pull(92, 0.046));
            p.after(30, () -> p.adds(EntityTypes.ENDERMITE, 4));
         }).greatest().tell("끌려가지 말고 버티세요"),
      },
      // 17 Selene: phases of the moon
      {
         art("초승달", 4, 0, 13, 66, p -> {
            p.swing(SWEEP, 24);
            p.moon(p.aim, 100, 4, 11, 24, SLASH, 1.1);
            p.after(22, () -> {
               p.swing(SWEEP, 24);
               p.cone(p.aim, 100, 4.6, 24, SLASH, 1.1);
            });
         }).tell("안으로 파고들었다가 물러나세요"),
         art("달빛 기둥", 3, 0, 28, 72, p -> {
            p.swing(CAST, 24);
            for (int i = 0; i < 4; i++) {
               p.after(i * 11, () -> p.chase(2.6, 27, PILLAR, 1));
            }
         }),
         art("만조", 3, 0, 20, 76, p -> {
            p.swing(NOVA, 30);
            p.wave(p.me(), 18, 30, 0.4, 0.9);
            p.wave(p.me(), 18, 44, 0.4, 0.9);
         }).tell(JUMP),
         art("월식", 3, 0, 24, 118, p -> {
            for (int i = 0; i < 3; i++) {
               int k = i;
               p.after(i * 30, () -> {
                  p.swing(NOVA, 36);
                  p.cone(p.aim + 180 * k, 90, 21, 36, k == 1 ? VOID : PILLAR, 1.2);
               });
            }
         }).raging().tell("달이 기우는 반대편으로"),
         art("달의 검무", 3, 0, 26, 122, p -> {
            for (int i = 0; i < 4; i++) {
               p.after(i * 28, () -> {
                  p.blink(6.5, p.dice.nextFloat() * 360);
                  p.swing(SWEEP, 21);
                  p.moon(p.aim, 80, 3, 10, 21, SLASH, 1);
               });
            }
         }).raging(),
         art("삭월", 1, 0, 30, 146, p -> {
            p.channel(112);
            for (var one : p.players()) {
               one.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 130, 0, false, false, true), p.boss);
            }
            p.refuge(3.2, 116, VOID, 2.7);
            p.after(30, () -> p.wave(p.me(), 20, 20, 0.36, 0.8));
         }).greatest().tell("어둠 속의 빛을 찾으세요"),
      },
      // 18 Asterion: the sky itself coming down
      {
         art("별빛 대검", 4, 0, 13, 72, p -> {
            p.swing(SWEEP, 26);
            p.cone(p.aim, 72, 11.5, 26, SLASH, 1.1);
            p.after(26, () -> {
               p.again();
               p.swing(SLAM, 28);
               p.line(p.me(), p.aim, 19, 2.1, 28, STAR, 1.3);
            });
         }),
         art("추락", 3, 5, 26, 74, p -> {
            Vec3 at = p.leap(p.you);
            p.circle(at, 6.5, 30, STAR, 1.4);
            p.wave(at, 16, 33, 0.45, 0.9);
         }).tell(JUMP),
         art("천공의 창", 3, 0, 26, 70, p -> {
            p.swing(CAST, 24);
            for (int i = 0; i < 6; i++) {
               p.circle(p.ahead(3 + i * 3.6), 2.1, 24 + i * 4, BLADE, 1);
            }
            p.after(20, () -> p.chase(2.8, 28, BLADE, 1.1));
         }),
         art("중력", 3, 0, 24, 84, p -> {
            p.hold(BEAM, 46);
            p.pull(44, 0.055);
            p.circle(p.me(), 6.5, 52, VOID, 1.5);
         }).tell("끌려가지 말고 버티세요"),
         art("무너지는 하늘", 3, 0, 30, 108, p -> {
            p.swing(ROAR, 24);
            for (int i = 0; i < 20; i++) {
               p.circle(i % 4 == 0 ? p.spot(p.you, 0, 3) : p.spot(p.prey(), 2, 17), 2.9, 28 + i * 3, STAR, 1.1);
            }
         }).raging(),
         art("별의 십자", 3, 0, 20, 158, p -> {
            int way = p.dice.nextBoolean() ? 1 : -1;
            p.hold(BEAM, 146);
            p.beams(4, p.aim + 45, 18, 0.9, 34, 48, way * 1.9, 1.2);
            p.after(76, () -> p.beams(4, p.aim, 18, 0.9, 30, 42, way * -2.1, 1.2));
         }).raging().tell("도는 방향이 한 번 바뀝니다"),
         art("마지막 날개", 3, 0, 24, 104, p -> {
            int way = p.dice.nextBoolean() ? 90 : -90;
            p.swing(SWEEP, 34);
            p.cone(p.aim + way, 90, 22, 34, STAR, 1.3);
            p.after(30, () -> {
               p.swing(SWEEP, 34);
               p.cone(p.aim - way, 90, 22, 34, STAR, 1.3);
            });
            p.after(66, () -> p.wave(p.me(), 18, 16, 0.5, 0.9));
         }).raging().tell("반대편으로 건너간 뒤 점프하세요"),
         art("종말의 별", 1, 0, 30, 178, p -> {
            p.channel(140);
            p.refuge(3.2, 144, STAR, 3.2);
            for (int i = 0; i < 3; i++) {
               p.after(24 + i * 32, () -> p.chase(2.6, 28, BLADE, 0.9));
            }
         }).greatest().tell("저지하거나, 빛나는 원으로 피하세요"),
      },
   };
}
