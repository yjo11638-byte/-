execute if score @s af_bt matches 25 run function aetherfall:boss/b12_0
execute if score @s af_bt matches 55..64 run function aetherfall:boss/b12_1
execute if score @s af_bt matches 66 run function aetherfall:boss/b12_2
execute if score @s af_bt matches 100 run function aetherfall:boss/b12_3
execute if score @s af_bt matches 130 run function aetherfall:boss/b12_4
execute if score @s af_bt matches 160 run function aetherfall:boss/b12_5
execute if score @s af_bt matches 185 if entity @s[tag=afP2] run function aetherfall:boss/b12_6
execute if score @s af_bt matches 205 if entity @s[tag=afP2] run function aetherfall:boss/b12_7
execute if score @s af_bt matches 222 if entity @s[tag=afP2] run function aetherfall:boss/b12_8
execute if score @s af_bt matches 240.. run scoreboard players set @s af_bt 0
