tag @s add afRealm
tag @s add afR_frost_lantern
data merge entity @s {CanPickUpLoot:0b,attributes:[{id:"minecraft:max_health",base:34d},{id:"minecraft:attack_damage",base:5d},{id:"minecraft:movement_speed",base:0.26d},{id:"minecraft:armor",base:4d},{id:"minecraft:follow_range",base:28d},{id:"minecraft:knockback_resistance",base:0.3d}],Health:34f,DeathLootTable:"aetherfall:mobs/frost_lantern",equipment:{head:{id:"minecraft:amethyst_shard",count:1,components:{"minecraft:custom_model_data":{floats:[7609f]}}}},drop_chances:{feet:0f,legs:0f,chest:0f,head:0f}}
effect give @s minecraft:invisibility infinite 0 true
execute if predicate aetherfall:elite run function aetherfall:elite/make
