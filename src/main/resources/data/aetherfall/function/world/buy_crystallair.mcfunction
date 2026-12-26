scoreboard players set @s af_hit 0
execute store result score @s af_roll run clear @s minecraft:emerald 0
execute if score @s af_roll matches ..3 run tellraw @s {"text":"에메랄드 4개가 필요해요.","color":"red"}
execute if score @s af_roll matches 4.. store success score @s af_hit run locate structure aetherfall:crystallair
execute if score @s af_roll matches 4.. if score @s af_hit matches 0 run tellraw @s {"text":"근처에서 던전을 찾지 못했어요. 더 멀리 이동해 보세요.","color":"red"}
execute if score @s af_hit matches 1 run clear @s minecraft:emerald 4
execute if score @s af_hit matches 1 run loot give @s loot aetherfall:map/crystallair
execute if score @s af_hit matches 1 run playsound minecraft:ui.cartography_table.take_result player @s ~ ~ ~ 1 1
