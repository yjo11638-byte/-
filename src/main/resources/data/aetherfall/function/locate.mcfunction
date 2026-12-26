scoreboard players set @s af_hit 0
execute rotated ~ 0 positioned ^ ^ ^5 if block ~ ~ ~ minecraft:air if block ~ ~1 ~ minecraft:air unless block ~ ~-1 ~ minecraft:air unless block ~ ~-1 ~ minecraft:cave_air unless block ~ ~-1 ~ minecraft:void_air unless block ~ ~-1 ~ minecraft:water unless block ~ ~-1 ~ minecraft:lava unless entity @e[tag=afSentinel,distance=..48] run function aetherfall:boss
execute if score @s af_hit matches 0 run tellraw @s ["",{"text":"앞쪽 5칸이 평평한 곳에서 도전하세요. 근처에 파수꾼이 있으면 소환할 수 없습니다.","color":"red"}]
