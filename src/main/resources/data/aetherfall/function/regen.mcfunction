scoreboard players set @s af_clock 0
scoreboard players add @s af_mp 6
scoreboard players operation @s af_mp += @s af_wis
execute if predicate aetherfall:charm14 run scoreboard players add @s af_mp 5
execute if predicate aetherfall:charm15 run scoreboard players add @s af_mp 7
execute if predicate aetherfall:charm17 run scoreboard players add @s af_mp 3
execute if predicate aetherfall:charm18 run scoreboard players add @s af_mp 6
execute if predicate aetherfall:charm19 run scoreboard players add @s af_mp 6
execute if predicate aetherfall:charm3 run scoreboard players add @s af_mp 6
execute if predicate aetherfall:charm5 run scoreboard players add @s af_mp 2
execute if predicate aetherfall:charm7 run scoreboard players add @s af_mp 4
execute if predicate aetherfall:charm8 run scoreboard players add @s af_mp 8
execute if predicate aetherfall:charm10 run scoreboard players add @s af_mp 2
execute if predicate aetherfall:charm13 run scoreboard players add @s af_mp 4
execute if predicate aetherfall:charm4 run function aetherfall:haste
execute if predicate aetherfall:charm10 run function aetherfall:haste
execute if predicate aetherfall:charm12 run function aetherfall:haste
execute if predicate aetherfall:charm17 run function aetherfall:haste
execute if predicate aetherfall:charm19 run function aetherfall:haste
execute if score @s af_mp > @s af_max run scoreboard players operation @s af_mp = @s af_max
