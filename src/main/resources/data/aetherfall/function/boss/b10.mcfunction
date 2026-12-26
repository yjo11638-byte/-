execute if score @s af_bt matches 25..34 run function aetherfall:boss/b10_0
execute if score @s af_bt matches 36 run function aetherfall:boss/b10_1
execute if score @s af_bt matches 70..79 run function aetherfall:boss/b10_2
execute if score @s af_bt matches 81 run function aetherfall:boss/b10_3
execute if score @s af_bt matches 110 run function aetherfall:boss/b10_4
execute if score @s af_bt matches 135 if entity @s[tag=afP2] run function aetherfall:boss/b10_5
execute if score @s af_bt matches 150 if entity @s[tag=afP2] run function aetherfall:boss/b10_6
execute if score @s af_bt matches 170.. run scoreboard players set @s af_bt 0
