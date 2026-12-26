execute unless dimension aetherfall:skyfall run tellraw @s {"text":"추락한 하늘에서만 쓸 수 있어요.","color":"red"}
execute if dimension aetherfall:skyfall if entity @e[type=#aetherfall:boss_base,tag=afBoss,distance=..48] run tellraw @s {"text":"보스와 싸우는 중에는 귀환할 수 없어요.","color":"red"}
execute if dimension aetherfall:skyfall unless entity @e[type=#aetherfall:boss_base,tag=afBoss,distance=..48] run function aetherfall:skyfall/return
