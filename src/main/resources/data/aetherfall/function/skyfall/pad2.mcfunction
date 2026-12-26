execute unless score #wp2 af_bt matches 1 run title @s actionbar {"text":"수정 협곡 - 보스 터를 발견하면 열립니다","color":"gray"}
execute if score #wp2 af_bt matches 1 run title @s actionbar {"text":"수정 협곡 - 웅크리면 이동합니다","color":"light_purple"}
execute if score #wp2 af_bt matches 1 if predicate aetherfall:sneak run function aetherfall:skyfall/warp2
