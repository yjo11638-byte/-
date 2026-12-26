summon minecraft:vindicator ~ ~ ~ {Tags:["afBoss","afB8","afSeen"],CustomName:{text:"밀림의 수호자 카안",color:"green",bold:true},CustomNameVisible:1b,PersistenceRequired:1b,CanPickUpLoot:0b,DeathLootTable:"aetherfall:bosses/kaan",Health:330f,attributes:[{id:"minecraft:max_health",base:330d},{id:"minecraft:movement_speed",base:0.36d},{id:"minecraft:armor",base:6d},{id:"minecraft:knockback_resistance",base:0.7d},{id:"minecraft:follow_range",base:40d},{id:"minecraft:attack_damage",base:6d}],equipment:{mainhand:{id:"aetherfall:ranger_3",count:1}},drop_chances:{mainhand:0f,offhand:0f}}
particle minecraft:soul ~ ~1 ~ 1 1 1 0.1 65
playsound aetherfall:boss.wake hostile @a[distance=..40] ~ ~ ~ 1 1
title @a[distance=..40] times 10 50 15
title @a[distance=..40] subtitle {"text":"밀림의 고대 사원  ·  권장 Lv.7","color":"gray"}
title @a[distance=..40] title {"text":"밀림의 수호자 카안","color":"green"}
