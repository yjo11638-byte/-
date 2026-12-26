execute unless score #wp4 af_bt matches 1 run title @s actionbar {"text":"심연 늪 - 보스 터를 발견하면 열립니다","color":"gray"}
execute if score #wp4 af_bt matches 1 run title @s actionbar {"text":"심연 늪 - 웅크리면 이동합니다","color":"dark_aqua"}
execute if score #wp4 af_bt matches 1 if predicate aetherfall:sneak run function aetherfall:skyfall/warp4
