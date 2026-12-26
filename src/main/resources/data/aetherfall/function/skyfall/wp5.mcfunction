scoreboard players set #wp5 af_bt 1
execute store result score #wx5 af_tp run data get entity @s Pos[0]
execute store result score #wy5 af_tp run data get entity @s Pos[1]
execute store result score #wz5 af_tp run data get entity @s Pos[2]
scoreboard players add #wx5 af_tp 14
scoreboard players add #wz5 af_tp 14
tellraw @a[distance=..48] ["",{"text":"✦  달서리 고원","color":"white"},{"text":"  천공의 거점에서 이 지역으로 가는 문이 열렸습니다","color":"white"}]
