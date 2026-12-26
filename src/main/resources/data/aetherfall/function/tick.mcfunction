execute as @a at @s run function aetherfall:player
execute as @e[type=minecraft:item_display,tag=af3] run function aetherfall:fx
execute as @e[type=#aetherfall:boss_base,tag=afBoss] at @s run function aetherfall:boss/tick
execute as @e[type=minecraft:marker,tag=afBlast] at @s run function aetherfall:boss/blast
execute as @e[type=minecraft:marker,tag=afOrb] at @s run function aetherfall:boss/orbs
execute as @e[type=minecraft:marker,tag=afNova] at @s run function aetherfall:boss/novas
scoreboard players add #w af_bt 1
execute if score #w af_bt matches 5 as @e[type=#aetherfall:boss_base,tag=afBoss] run function aetherfall:boss/pulse
execute if score #w af_bt matches 10 as @e[type=#aetherfall:boss_base,tag=afBoss] run function aetherfall:boss/pulse
execute if score #w af_bt matches 15 as @e[type=#aetherfall:boss_base,tag=afBoss] run function aetherfall:boss/pulse
execute if score #w af_bt matches 20.. run function aetherfall:world/second
execute if score #w af_bt matches 8 run function aetherfall:skyfall/seek
execute if score #w af_bt matches 14 run function aetherfall:skyfall/seek
