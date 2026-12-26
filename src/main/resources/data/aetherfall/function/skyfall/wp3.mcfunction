scoreboard players set #wp3 af_bt 1
execute store result score #wx3 af_tp run data get entity @s Pos[0]
execute store result score #wy3 af_tp run data get entity @s Pos[1]
execute store result score #wz3 af_tp run data get entity @s Pos[2]
scoreboard players add #wx3 af_tp 14
scoreboard players add #wz3 af_tp 14
tellraw @a[distance=..48] ["",{"text":"✦  잿불 황야","color":"red"},{"text":"  천공의 거점에서 이 지역으로 가는 문이 열렸습니다","color":"white"}]
