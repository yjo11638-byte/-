scoreboard players set #wp2 af_bt 1
execute store result score #wx2 af_tp run data get entity @s Pos[0]
execute store result score #wy2 af_tp run data get entity @s Pos[1]
execute store result score #wz2 af_tp run data get entity @s Pos[2]
scoreboard players add #wx2 af_tp 14
scoreboard players add #wz2 af_tp 14
tellraw @a[distance=..48] ["",{"text":"✦  수정 협곡","color":"light_purple"},{"text":"  천공의 거점에서 이 지역으로 가는 문이 열렸습니다","color":"white"}]
