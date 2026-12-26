scoreboard players set @s af_roll 0
execute if predicate aetherfall:p50 run scoreboard players set @s af_roll 1
execute if predicate aetherfall:p33 run scoreboard players set @s af_roll 2
execute if score @s af_roll matches 0 run summon minecraft:vindicator ~ ~ ~ {Tags:["afDun"],PersistenceRequired:1b,CustomName:{text:"타락한 근위병",color:"gold"},equipment:{mainhand:{id:"minecraft:iron_axe",count:1}},drop_chances:{mainhand:0.03f,offhand:0f}}
execute if score @s af_roll matches 1 run summon minecraft:skeleton ~ ~ ~ {Tags:["afDun"],PersistenceRequired:1b,CustomName:{text:"성벽 궁수",color:"gold"},equipment:{mainhand:{id:"minecraft:bow",count:1},head:{id:"minecraft:iron_helmet",count:1}},drop_chances:{mainhand:0.03f,offhand:0f,feet:0f,legs:0f,chest:0.03f,head:0.03f}}
execute if score @s af_roll matches 2 run summon minecraft:husk ~ ~ ~ {Tags:["afDun"],PersistenceRequired:1b,CustomName:{text:"녹슨 기사",color:"gold"},equipment:{mainhand:{id:"minecraft:iron_sword",count:1},offhand:{id:"minecraft:shield",count:1},chest:{id:"minecraft:iron_chestplate",count:1},head:{id:"minecraft:iron_helmet",count:1}},drop_chances:{mainhand:0.03f,offhand:0f,feet:0f,legs:0f,chest:0.03f,head:0.03f}}
