summon minecraft:evoker ~ ~ ~ {Tags:["afBoss","afB2","afSeen"],CustomName:{text:"별을 잃은 세라핀",color:"aqua",bold:true},CustomNameVisible:1b,PersistenceRequired:1b,CanPickUpLoot:0b,DeathLootTable:"aetherfall:bosses/seraphine",Health:240f,attributes:[{id:"minecraft:max_health",base:240d},{id:"minecraft:movement_speed",base:0.5d},{id:"minecraft:armor",base:4d},{id:"minecraft:knockback_resistance",base:0.7d},{id:"minecraft:follow_range",base:40d}],equipment:{mainhand:{id:"aetherfall:oracle_3",count:1}},drop_chances:{mainhand:0f,offhand:0f}}
particle minecraft:soul ~ ~1 ~ 1 1 1 0.1 65
playsound aetherfall:boss.wake hostile @a[distance=..40] ~ ~ ~ 1 1
title @a[distance=..40] times 10 50 15
title @a[distance=..40] subtitle {"text":"별빛 첨탑  ·  권장 Lv.5","color":"gray"}
title @a[distance=..40] title {"text":"별을 잃은 세라핀","color":"aqua"}
