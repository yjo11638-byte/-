effect give @s minecraft:resistance 5 4 true
scoreboard players set @s af_hit 0
execute in aetherfall:skyfall store success score @s af_hit run spreadplayers 0 0 0 160 under 230 false @s
execute if score @s af_hit matches 0 in aetherfall:skyfall store success score @s af_hit run spreadplayers 0 0 0 700 under 230 false @s
execute if score @s af_hit matches 0 run tellraw @s {"text":"아래에 내려설 땅이 없어요. 섬 가장자리에서 뛰어내리면 천천히 떨어집니다.","color":"yellow"}
