execute if score @s af_book matches ..1 run execute if score @s af matches 8 run scoreboard players set @s af_book 0
execute if score @s af matches 21 run function aetherfall:blade
execute if score @s af matches 22 run function aetherfall:mage
execute if score @s af matches 23 run function aetherfall:ranger
execute if score @s af matches 24 run function aetherfall:shade
execute if score @s af matches 25 run function aetherfall:paladin
execute if score @s af matches 26 run function aetherfall:reaper
execute if score @s af matches 27 run function aetherfall:berserk
execute if score @s af matches 28 run function aetherfall:storm
execute if score @s af matches 29 run function aetherfall:oracle
execute if score @s af matches 30 run function aetherfall:frost
execute if score @s af matches 2 run function aetherfall:blade
execute if score @s af matches 3 run function aetherfall:mage
execute if score @s af matches 4 run function aetherfall:give
execute if score @s af matches 5 run function aetherfall:toggle
execute if score @s af matches 6 run function aetherfall:reset
execute if score @s af matches 7 run function aetherfall:challenge
execute if score @s af matches 10 if score @s af_pt matches 1.. if score @s af_str matches ..59 run function aetherfall:add/str
execute if score @s af matches 11 if score @s af_pt matches 1.. if score @s af_dex matches ..59 run function aetherfall:add/dex
execute if score @s af matches 12 if score @s af_pt matches 1.. if score @s af_int matches ..59 run function aetherfall:add/int
execute if score @s af matches 13 if score @s af_pt matches 1.. if score @s af_vit matches ..59 run function aetherfall:add/vit
execute if score @s af matches 14 if score @s af_pt matches 1.. if score @s af_luk matches ..59 run function aetherfall:add/luk
execute if score @s af matches 15 if score @s af_pt matches 1.. if score @s af_wis matches ..59 run function aetherfall:add/wis
execute if score @s af matches 110 if score @s af_pt matches 1.. if score @s af_str matches ..59 run function aetherfall:add/str
execute if score @s af matches 111 if score @s af_pt matches 1.. if score @s af_dex matches ..59 run function aetherfall:add/dex
execute if score @s af matches 112 if score @s af_pt matches 1.. if score @s af_int matches ..59 run function aetherfall:add/int
execute if score @s af matches 113 if score @s af_pt matches 1.. if score @s af_vit matches ..59 run function aetherfall:add/vit
execute if score @s af matches 114 if score @s af_pt matches 1.. if score @s af_luk matches ..59 run function aetherfall:add/luk
execute if score @s af matches 115 if score @s af_pt matches 1.. if score @s af_wis matches ..59 run function aetherfall:add/wis
execute if score @s af matches 116 run function aetherfall:reset
execute if score @s af matches 107 run function aetherfall:challenge
execute if score @s af matches 40..99 run function aetherfall:world/input
execute unless score @s af matches 40..119 run function aetherfall:menu
