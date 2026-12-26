title @s actionbar {"text":"웅크리면 추락한 하늘로 이동합니다 (Lv.8 이상)","color":"aqua"}
execute if predicate aetherfall:sneak if score @s af_lv matches ..7 run tellraw @s {"text":"레벨 8부터 균열을 지날 수 있어요.","color":"red"}
execute if predicate aetherfall:sneak if score @s af_lv matches 8.. run function aetherfall:skyfall/enter
