execute if score @s af_bt matches 40 run function aetherfall:boss/b4_0
execute if score @s af_bt matches 80 run function aetherfall:boss/b4_1
execute if score @s af_bt matches 110 run function aetherfall:boss/b4_2
execute if score @s af_bt matches 130 if entity @s[tag=afP2] run function aetherfall:boss/b4_3
execute if score @s af_bt matches 145 if entity @s[tag=afP2] run function aetherfall:boss/b4_4
execute if score @s af_bt matches 180.. run scoreboard players set @s af_bt 0
