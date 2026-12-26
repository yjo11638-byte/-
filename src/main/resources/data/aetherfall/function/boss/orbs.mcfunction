scoreboard players add @s af_bt 1
tp @s ^ ^ ^0.55
execute if entity @s[tag=af_o0] at @s run particle minecraft:dust{color:[1,0.75,0.2],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o1] at @s run particle minecraft:dust{color:[1,0.25,0.2],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o2] at @s run particle minecraft:dust{color:[0.45,0.8,1],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o3] at @s run particle minecraft:dust{color:[0.3,1,0.8],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o4] at @s run particle minecraft:dust{color:[0.8,0.35,1],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o5] at @s run particle minecraft:dust{color:[1,0.85,0.3],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o6] at @s run particle minecraft:dust{color:[1,0.6,0.1],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o7] at @s run particle minecraft:dust{color:[0.6,0.9,1],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o8] at @s run particle minecraft:dust{color:[0.4,1,0.35],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o9] at @s run particle minecraft:dust{color:[0.6,0.2,0.9],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o10] at @s run particle minecraft:dust{color:[1,0.4,0.15],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o11] at @s run particle minecraft:dust{color:[1,0.6,0.8],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o12] at @s run particle minecraft:dust{color:[1,0.15,0.05],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o13] at @s run particle minecraft:dust{color:[0.55,0.8,1],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o14] at @s run particle minecraft:dust{color:[0.75,0.4,1],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o15] at @s run particle minecraft:dust{color:[1,0.4,0.1],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o16] at @s run particle minecraft:dust{color:[0.2,0.9,0.75],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o17] at @s run particle minecraft:dust{color:[0.8,0.92,1],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute if entity @s[tag=af_o18] at @s run particle minecraft:dust{color:[1,0.85,0.45],scale:1.8} ~ ~ ~ 0.12 0.12 0.12 0 6 force @a[distance=..48]
execute at @s positioned ~ ~-0.9 ~ if entity @a[distance=..1.5,gamemode=!creative,gamemode=!spectator] run function aetherfall:boss/orb_hit
execute at @s unless block ~ ~ ~ #aetherfall:pass run kill @s
execute if score @s af_bt matches 50.. run kill @s
