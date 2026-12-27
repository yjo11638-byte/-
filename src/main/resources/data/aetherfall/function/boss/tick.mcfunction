execute if score @s af_stasis matches 1 run return 0
scoreboard players add @s af_bt 1
execute if entity @s[tag=afModel] on passengers run data modify entity @s Rotation[0] set from entity @e[type=#aetherfall:boss_base,tag=afModel,distance=..2,sort=nearest,limit=1] Rotation[0]
execute if entity @s[tag=afB0] run function aetherfall:boss/b0
execute if entity @s[tag=afB1] run function aetherfall:boss/b1
execute if entity @s[tag=afB2] run function aetherfall:boss/b2
execute if entity @s[tag=afB3] run function aetherfall:boss/b3
execute if entity @s[tag=afB4] run function aetherfall:boss/b4
execute if entity @s[tag=afB5] run function aetherfall:boss/b5
execute if entity @s[tag=afB6] run function aetherfall:boss/b6
execute if entity @s[tag=afB7] run function aetherfall:boss/b7
execute if entity @s[tag=afB8] run function aetherfall:boss/b8
execute if entity @s[tag=afB9] run function aetherfall:boss/b9
execute if entity @s[tag=afB10] run function aetherfall:boss/b10
execute if entity @s[tag=afB11] run function aetherfall:boss/b11
execute if entity @s[tag=afB12] run function aetherfall:boss/b12
execute if entity @s[tag=afB13] run function aetherfall:boss/b13
execute if entity @s[tag=afB14] run function aetherfall:boss/b14
execute if entity @s[tag=afB15] run function aetherfall:boss/b15
execute if entity @s[tag=afB16] run function aetherfall:boss/b16
execute if entity @s[tag=afB17] run function aetherfall:boss/b17
execute if entity @s[tag=afB18] run function aetherfall:boss/b18
