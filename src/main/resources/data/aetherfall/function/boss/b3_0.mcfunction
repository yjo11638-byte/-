execute store result score @s af_roll if entity @e[type=minecraft:wither_skeleton,tag=afMinion,distance=..32]
execute if score @s af_roll matches ..3 if entity @a[distance=..28,gamemode=!creative,gamemode=!spectator] run function aetherfall:boss/minions
