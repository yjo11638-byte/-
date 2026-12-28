scoreboard players set #r af_bt 0
execute if biome ~ ~ ~ aetherfall:starfield run scoreboard players set #r af_bt 1
execute if biome ~ ~ ~ aetherfall:crystal_canyon run scoreboard players set #r af_bt 2
execute if biome ~ ~ ~ aetherfall:ember_waste run scoreboard players set #r af_bt 3
execute if biome ~ ~ ~ aetherfall:abyss_mire run scoreboard players set #r af_bt 4
execute if biome ~ ~ ~ aetherfall:moonfrost run scoreboard players set #r af_bt 5
execute if entity @e[type=minecraft:marker,tag=af_hub,distance=..48] run scoreboard players set #r af_bt 7
execute if score #r af_bt matches 1 unless entity @s[tag=afSaw1] run function aetherfall:skyfall/title
execute if score #r af_bt matches 2 unless entity @s[tag=afSaw2] run function aetherfall:skyfall/title
execute if score #r af_bt matches 3 unless entity @s[tag=afSaw3] run function aetherfall:skyfall/title
execute if score #r af_bt matches 4 unless entity @s[tag=afSaw4] run function aetherfall:skyfall/title
execute if score #r af_bt matches 5 unless entity @s[tag=afSaw5] run function aetherfall:skyfall/title
execute if score #r af_bt matches 7 unless entity @s[tag=afSaw7] run function aetherfall:skyfall/title
execute if predicate aetherfall:falling if block ~ ~-4 ~ minecraft:air if block ~ ~-8 ~ minecraft:air run effect give @s minecraft:slow_falling 3 0 true
