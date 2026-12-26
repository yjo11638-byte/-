scoreboard players set @s af_roll 0
execute if entity @s[tag=afKey13] run scoreboard players add @s af_roll 1
execute if entity @s[tag=afKey14] run scoreboard players add @s af_roll 1
execute if entity @s[tag=afKey15] run scoreboard players add @s af_roll 1
execute if entity @s[tag=afKey16] run scoreboard players add @s af_roll 1
execute if entity @s[tag=afKey17] run scoreboard players add @s af_roll 1
execute if score @s af_roll matches ..4 run title @s actionbar ["",{"text":"천공의 제단  -  지역 보스의 인장 ","color":"gray"},{"score":{"name":"@s","objective":"af_roll"},"color":"gold"},{"text":" / 5","color":"gray"}]
execute if score @s af_roll matches 5 run title @s actionbar {"text":"웅크리면 최종 보스를 부릅니다","color":"gold"}
execute if score @s af_roll matches 5 if predicate aetherfall:sneak unless entity @e[type=#aetherfall:boss_base,tag=afB18] run function aetherfall:skyfall/final
