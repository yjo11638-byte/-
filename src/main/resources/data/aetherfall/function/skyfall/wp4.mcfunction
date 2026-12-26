scoreboard players set #wp4 af_bt 1
execute store result score #wx4 af_tp run data get entity @s Pos[0]
execute store result score #wy4 af_tp run data get entity @s Pos[1]
execute store result score #wz4 af_tp run data get entity @s Pos[2]
scoreboard players add #wx4 af_tp 14
scoreboard players add #wz4 af_tp 14
tellraw @a[distance=..48] ["",{"text":"✦  심연 늪","color":"dark_aqua"},{"text":"  천공의 거점에서 이 지역으로 가는 문이 열렸습니다","color":"white"}]
