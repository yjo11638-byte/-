tag @s add afRealm
tag @s add afR_star_knight
data merge entity @s {CanPickUpLoot:0b,attributes:[{id:"minecraft:max_health",base:44d},{id:"minecraft:attack_damage",base:7d},{id:"minecraft:movement_speed",base:0.27d},{id:"minecraft:armor",base:8d},{id:"minecraft:follow_range",base:28d},{id:"minecraft:knockback_resistance",base:0.3d}],Health:44f,DeathLootTable:"aetherfall:mobs/star_knight",equipment:{head:{id:"minecraft:amethyst_shard",count:1,components:{"minecraft:custom_model_data":{floats:[7601f]}}}},drop_chances:{feet:0f,legs:0f,chest:0f,head:0f}}
effect give @s minecraft:invisibility infinite 0 true
execute if predicate aetherfall:elite run function aetherfall:elite/make
