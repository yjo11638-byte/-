scoreboard players set @s af_roll 0
execute if score @s af_hud matches 0 run scoreboard players set @s af_roll 1
scoreboard players operation @s af_hud = @s af_roll
