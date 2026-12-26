execute if score @s af_lv matches ..2 run tellraw @s ["",{"text":"레벨 3부터 도전할 수 있어요.","color":"red"}]
execute if score @s af_raid matches 1.. run tellraw @s ["",{"text":"재도전 대기 중입니다.","color":"red"}]
execute if score @s af_lv matches 3.. if score @s af_raid matches 0 run function aetherfall:locate
