execute if score @s af_age matches 1 run data merge entity @s {start_interpolation:0,interpolation_duration:13,transformation:{translation:[0f,2.400f,0f],left_rotation:[0f,0f,0.0000f,1.0000f],scale:[2.100f,2.100f,2.100f],right_rotation:[0f,0f,0f,1f]}}
execute if score @s af_age matches 15 run data merge entity @s {start_interpolation:0,interpolation_duration:4,transformation:{translation:[0f,2.400f,0f],left_rotation:[0f,0f,0.0000f,1.0000f],scale:[0.010f,0.010f,0.010f],right_rotation:[0f,0f,0f,1f]}}
execute if score @s af_age matches 20 run kill @s
