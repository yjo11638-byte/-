execute unless dimension minecraft:the_nether run tellraw @s {"text":"이 지도는 네더에서만 살 수 있어요.","color":"red"}
execute if dimension minecraft:the_nether run function aetherfall:world/buy_infernal
