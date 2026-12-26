scoreboard players set @s af_xp 0
scoreboard players add @s af_lv 1
scoreboard players add @s af_goal 2
scoreboard players add @s af_pt 5
scoreboard players operation @s af_mp = @s af_max
playsound minecraft:entity.player.levelup player @s ~ ~ ~ 1 1
title @s title ["",{"text":"✦  Lv. ","color":"gold"},{"score":{"name":"@s","objective":"af_lv"},"color":"white"}]
tellraw @s ["",{"text":"레벨 상승!  +5 포인트   [ 분배하기 ]","color":"yellow","click_event":{"action":"run_command","command":"/trigger af set 1"}}]
execute if score @s af_lv matches 5 run tellraw @s ["",{"text":"전직 레벨 도달!  가이드 북을 열어 2차 전직을 선택하세요.","color":"aqua"}]
execute if score @s af_lv matches 10 run tellraw @s ["",{"text":"전직 레벨 도달!  가이드 북을 열어 3차 전직을 선택하세요.","color":"aqua"}]
