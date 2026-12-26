particle minecraft:reverse_portal ~ ~1 ~ 0.4 0.8 0.4 0.05 40
execute at @p[distance=..28,gamemode=!creative,gamemode=!spectator] rotated ~ 0 positioned ^ ^ ^-5 if block ~ ~ ~ #aetherfall:pass if block ~ ~1 ~ #aetherfall:pass unless block ~ ~-1 ~ #aetherfall:pass unless block ~ ~-1 ~ minecraft:lava run tp @s ~ ~ ~
playsound minecraft:entity.enderman.teleport hostile @a[distance=..24] ~ ~ ~ 0.7 1.3
