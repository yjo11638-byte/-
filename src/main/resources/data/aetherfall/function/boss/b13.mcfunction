execute if score @s af_bt matches 25..34 run function aetherfall:boss/b13_0
execute if score @s af_bt matches 36 run function aetherfall:boss/b13_1
execute if score @s af_bt matches 65 run function aetherfall:boss/b13_2
execute if score @s af_bt matches 100 run function aetherfall:boss/b13_3
execute if score @s af_bt matches 130 if entity @s[tag=afP2] run function aetherfall:boss/b13_4
execute if score @s af_bt matches 160 if entity @s[tag=afP2] run function aetherfall:boss/b13_5
execute if score @s af_bt matches 178 if entity @s[tag=afP2] run function aetherfall:boss/b13_6
execute if score @s af_bt matches 190.. run scoreboard players set @s af_bt 0
