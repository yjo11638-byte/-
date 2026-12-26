execute unless score #wp5 af_bt matches 1 run title @s actionbar {"text":"달서리 고원 - 보스 터를 발견하면 열립니다","color":"gray"}
execute if score #wp5 af_bt matches 1 run title @s actionbar {"text":"달서리 고원 - 웅크리면 이동합니다","color":"white"}
execute if score #wp5 af_bt matches 1 if predicate aetherfall:sneak run function aetherfall:skyfall/warp5
