execute if score @s af_bt matches 30..37 run function aetherfall:boss/b8_0
execute if score @s af_bt matches 40 run function aetherfall:boss/b8_1
execute if score @s af_bt matches 70 run function aetherfall:boss/b8_2
execute if score @s af_bt matches 100 run function aetherfall:boss/b8_3
execute if score @s af_bt matches 115 run function aetherfall:boss/b8_4
execute if score @s af_bt matches 140 if entity @s[tag=afP2] run function aetherfall:boss/b8_5
execute if score @s af_bt matches 155 if entity @s[tag=afP2] run function aetherfall:boss/b8_6
execute if score @s af_bt matches 170.. run scoreboard players set @s af_bt 0
