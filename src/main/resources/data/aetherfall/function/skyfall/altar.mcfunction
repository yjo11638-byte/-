scoreboard players set @s af_roll 0
execute if entity @s[tag=afKey13] run scoreboard players add @s af_roll 1
execute if entity @s[tag=afKey14] run scoreboard players add @s af_roll 1
execute if entity @s[tag=afKey15] run scoreboard players add @s af_roll 1
execute if entity @s[tag=afKey16] run scoreboard players add @s af_roll 1
execute if entity @s[tag=afKey17] run scoreboard players add @s af_roll 1
execute if score @s af_roll matches ..4 run title @s actionbar ["",{"text":"천공의 제단  -  지역 보스의 인장 ","color":"gray"},{"score":{"name":"@s","objective":"af_roll"},"color":"gold"},{"text":" / 5","color":"gray"}]
