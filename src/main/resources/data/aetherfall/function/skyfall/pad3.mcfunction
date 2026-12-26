execute unless score #wp3 af_bt matches 1 run title @s actionbar {"text":"잿불 황야 - 보스 터를 발견하면 열립니다","color":"gray"}
execute if score #wp3 af_bt matches 1 run title @s actionbar {"text":"잿불 황야 - 웅크리면 이동합니다","color":"red"}
execute if score #wp3 af_bt matches 1 if predicate aetherfall:sneak run function aetherfall:skyfall/warp3
