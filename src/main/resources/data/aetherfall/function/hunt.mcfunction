advancement revoke @s only aetherfall:hunt
execute if score @s af_lv matches 1..12 run scoreboard players add @s af_xp 1
execute if score @s af_xp >= @s af_goal if score @s af_lv matches 1..12 run function aetherfall:level
