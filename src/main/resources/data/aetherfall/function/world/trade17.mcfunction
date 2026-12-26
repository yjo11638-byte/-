execute store result score @s af_roll run clear @s minecraft:amethyst_shard[minecraft:custom_data~{afShard:1b}] 0
execute if score @s af_roll matches ..19 run tellraw @s {"text":"별의 파편 20개가 필요해요. 보스와 정예 몬스터가 떨어뜨립니다.","color":"red"}
execute if score @s af_roll matches 20.. run clear @s minecraft:amethyst_shard[minecraft:custom_data~{afShard:1b}] 20
execute if score @s af_roll matches 20.. run loot give @s loot aetherfall:charm/17
execute if score @s af_roll matches 20.. run playsound aetherfall:boss.win player @s ~ ~ ~ 0.7 1.2
