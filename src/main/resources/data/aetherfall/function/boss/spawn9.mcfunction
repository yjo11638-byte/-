summon minecraft:evoker ~ ~ ~ {Tags:["afBoss","afB9","afSeen"],CustomName:{text:"검은 주교 말라카이",color:"dark_purple",bold:true},CustomNameVisible:1b,PersistenceRequired:1b,CanPickUpLoot:0b,DeathLootTable:"aetherfall:bosses/malakai",Health:340f,attributes:[{id:"minecraft:max_health",base:340d},{id:"minecraft:movement_speed",base:0.5d},{id:"minecraft:armor",base:5d},{id:"minecraft:knockback_resistance",base:0.7d},{id:"minecraft:follow_range",base:40d}],equipment:{mainhand:{id:"aetherfall:shade_3",count:1}},drop_chances:{mainhand:0f,offhand:0f}}
particle minecraft:soul ~ ~1 ~ 1 1 1 0.1 65
playsound aetherfall:boss.wake hostile @a[distance=..40] ~ ~ ~ 1 1
title @a[distance=..40] times 10 50 15
title @a[distance=..40] subtitle {"text":"검은 대성당  ·  권장 Lv.8","color":"gray"}
title @a[distance=..40] title {"text":"검은 주교 말라카이","color":"dark_purple"}
