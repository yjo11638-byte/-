execute unless dimension minecraft:overworld run tellraw @s {"text":"이 지도는 오버월드에서만 살 수 있어요.","color":"red"}
execute if dimension minecraft:overworld run function aetherfall:world/buy_cathedral
