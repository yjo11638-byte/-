effect give @a[distance=..28,gamemode=!creative,gamemode=!spectator] minecraft:darkness 4 0
playsound aetherfall:boss.charge hostile @a[distance=..32] ~ ~ ~ 0.8 1
execute at @a[distance=..28,gamemode=!creative,gamemode=!spectator] positioned ~ ~ ~ run function aetherfall:boss/mark/r3_16
execute at @a[distance=..28,gamemode=!creative,gamemode=!spectator] positioned ~4 ~ ~2 run function aetherfall:boss/mark/r3_16
execute at @a[distance=..28,gamemode=!creative,gamemode=!spectator] positioned ~-3 ~ ~-4 run function aetherfall:boss/mark/r3_16
