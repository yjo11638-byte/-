advancement revoke @s only aetherfall:event/elite
execute if score @s af_lv matches 1..49 run scoreboard players add @s af_xp 2
function aetherfall:gain
loot give @s loot aetherfall:elite
playsound minecraft:block.amethyst_block.chime player @s ~ ~ ~ 1 1.2
title @s actionbar {"text":"✦ 정예 처치   사냥 +2","color":"gold"}
