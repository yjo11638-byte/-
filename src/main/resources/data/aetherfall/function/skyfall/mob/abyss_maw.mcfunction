tag @s add afRealm
tag @s add afR_abyss_maw
data merge entity @s {CanPickUpLoot:0b,attributes:[{id:"minecraft:max_health",base:56d},{id:"minecraft:attack_damage",base:9d},{id:"minecraft:movement_speed",base:0.27d},{id:"minecraft:armor",base:6d},{id:"minecraft:follow_range",base:28d},{id:"minecraft:knockback_resistance",base:0.3d}],Health:56f,DeathLootTable:"aetherfall:mobs/abyss_maw",equipment:{head:{id:"minecraft:amethyst_shard",count:1,components:{"minecraft:custom_model_data":{floats:[7608f]}}}},drop_chances:{feet:0f,legs:0f,chest:0f,head:0f}}
effect give @s minecraft:invisibility infinite 0 true
execute if predicate aetherfall:elite run function aetherfall:elite/make
