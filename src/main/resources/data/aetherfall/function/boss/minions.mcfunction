summon minecraft:wither_skeleton ~2 ~ ~ {Tags:["afMinion","afSeen"],CustomName:{text:"망각의 하수인",color:"dark_aqua"},Health:16f,DeathLootTable:"aetherfall:none",attributes:[{id:"minecraft:max_health",base:16d}],equipment:{mainhand:{id:"minecraft:stone_sword",count:1}},drop_chances:{mainhand:0f,offhand:0f}}
summon minecraft:wither_skeleton ~-2 ~ ~ {Tags:["afMinion","afSeen"],CustomName:{text:"망각의 하수인",color:"dark_aqua"},Health:16f,DeathLootTable:"aetherfall:none",attributes:[{id:"minecraft:max_health",base:16d}],equipment:{mainhand:{id:"minecraft:stone_sword",count:1}},drop_chances:{mainhand:0f,offhand:0f}}
particle minecraft:soul ~ ~0.5 ~ 2 0.4 2 0.03 40
playsound minecraft:entity.wither_skeleton.ambient hostile @a[distance=..128] ~ ~ ~ 1 0.6
