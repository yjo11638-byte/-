scoreboard players set #wp1 af_bt 1
execute store result score #wx1 af_tp run data get entity @s Pos[0]
execute store result score #wy1 af_tp run data get entity @s Pos[1]
execute store result score #wz1 af_tp run data get entity @s Pos[2]
scoreboard players add #wx1 af_tp 14
scoreboard players add #wz1 af_tp 14
tellraw @a[distance=..48] ["",{"text":"✦  별빛 평원","color":"aqua"},{"text":"  천공의 거점에서 이 지역으로 가는 문이 열렸습니다","color":"white"}]
