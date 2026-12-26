scoreboard players add @s af_age 1
execute if entity @s[tag=af3_1] run function aetherfall:fx/1
execute if entity @s[tag=af3_2] run function aetherfall:fx/2
execute if entity @s[tag=af3_3] run function aetherfall:fx/3
execute if entity @s[tag=af3_4] run function aetherfall:fx/4
execute if entity @s[tag=af3_5] run function aetherfall:fx/5
execute if entity @s[tag=af3_6] run function aetherfall:fx/6
execute if entity @s[tag=af3_7] run function aetherfall:fx/7
execute if entity @s[tag=af3_8] run function aetherfall:fx/8
execute if entity @s[tag=af3_9] run function aetherfall:fx/9
execute if entity @s[tag=af3_10] run function aetherfall:fx/10
execute if score @s af_age matches 25.. run kill @s
