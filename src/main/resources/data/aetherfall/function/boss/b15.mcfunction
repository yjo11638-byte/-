execute if score @s af_bt matches 25..34 run function aetherfall:boss/b15_0
execute if score @s af_bt matches 36 run function aetherfall:boss/b15_1
execute if score @s af_bt matches 70 run function aetherfall:boss/b15_2
execute if score @s af_bt matches 105 run function aetherfall:boss/b15_3
execute if score @s af_bt matches 140 run function aetherfall:boss/b15_4
execute if score @s af_bt matches 165 if entity @s[tag=afP2] run function aetherfall:boss/b15_5
execute if score @s af_bt matches 185 if entity @s[tag=afP2] run function aetherfall:boss/b15_6
execute if score @s af_bt matches 200.. run scoreboard players set @s af_bt 0
