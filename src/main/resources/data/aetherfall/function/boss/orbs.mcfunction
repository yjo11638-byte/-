scoreboard players add @s af_bt 1
tp @s ^ ^ ^0.55
execute at @s positioned ~ ~-0.9 ~ if entity @a[distance=..1.5,gamemode=!creative,gamemode=!spectator] run function aetherfall:boss/orb_hit
execute at @s unless block ~ ~ ~ #aetherfall:pass run kill @s
execute if score @s af_bt matches 50.. run kill @s
