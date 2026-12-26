execute unless score #wp1 af_bt matches 1 run title @s actionbar {"text":"별빛 평원 - 보스 터를 발견하면 열립니다","color":"gray"}
execute if score #wp1 af_bt matches 1 run title @s actionbar {"text":"별빛 평원 - 웅크리면 이동합니다","color":"aqua"}
execute if score #wp1 af_bt matches 1 if predicate aetherfall:sneak run function aetherfall:skyfall/warp1
