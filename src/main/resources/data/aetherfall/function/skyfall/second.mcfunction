execute as @e[type=minecraft:marker,tag=afGate] at @s as @a[distance=..2.6] at @s run function aetherfall:skyfall/gate
execute as @e[type=minecraft:marker,tag=afPad1] at @s as @a[distance=..2.2] at @s run function aetherfall:skyfall/pad1
execute as @e[type=minecraft:marker,tag=afPad2] at @s as @a[distance=..2.2] at @s run function aetherfall:skyfall/pad2
execute as @e[type=minecraft:marker,tag=afPad3] at @s as @a[distance=..2.2] at @s run function aetherfall:skyfall/pad3
execute as @e[type=minecraft:marker,tag=afPad4] at @s as @a[distance=..2.2] at @s run function aetherfall:skyfall/pad4
execute as @e[type=minecraft:marker,tag=afPad5] at @s as @a[distance=..2.2] at @s run function aetherfall:skyfall/pad5
execute as @e[type=minecraft:marker,tag=afHome] at @s as @a[distance=..2.2] at @s run function aetherfall:skyfall/homepad
execute as @e[type=minecraft:marker,tag=afLeap] at @s as @a[distance=..2.2] at @s run function aetherfall:skyfall/leap
execute as @e[type=minecraft:marker,tag=afAltar] at @s as @a[distance=..2.6] at @s run function aetherfall:skyfall/altar
execute as @a at @s if dimension aetherfall:skyfall run function aetherfall:skyfall/land
function aetherfall:skyfall/seek
execute as @e[type=#aetherfall:realm_ok,tag=afRealm] at @s if entity @a[distance=..18,gamemode=!creative,gamemode=!spectator] run function aetherfall:skyfall/act
execute as @e[type=minecraft:item_display,tag=afBody] run function aetherfall:boss/body
execute as @e[type=#aetherfall:boss_base,tag=afModel] on passengers run scoreboard players set @s af_lone 0
