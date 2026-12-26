execute if score @s af_bt matches 20 run function aetherfall:boss/b11_0
execute if score @s af_bt matches 28 run function aetherfall:boss/b11_1
execute if score @s af_bt matches 50 run function aetherfall:boss/b11_2
execute if score @s af_bt matches 80 run function aetherfall:boss/b11_3
execute if score @s af_bt matches 88 run function aetherfall:boss/b11_4
execute if score @s af_bt matches 110 if entity @s[tag=afP2] run function aetherfall:boss/b11_5
execute if score @s af_bt matches 118 if entity @s[tag=afP2] run function aetherfall:boss/b11_6
execute if score @s af_bt matches 138 if entity @s[tag=afP2] run function aetherfall:boss/b11_7
execute if score @s af_bt matches 160.. run scoreboard players set @s af_bt 0
