execute if score @s af_age matches 1 run data merge entity @s {start_interpolation:0,interpolation_duration:11,transformation:{translation:[0f,0.600f,0f],left_rotation:[0f,0f,1.0000f,0.0000f],scale:[3.800f,3.800f,3.800f],right_rotation:[0f,0f,0f,1f]}}
execute if score @s af_age matches 13 run data merge entity @s {start_interpolation:0,interpolation_duration:4,transformation:{translation:[0f,0.600f,0f],left_rotation:[0f,0f,1.0000f,0.0000f],scale:[0.010f,0.010f,0.010f],right_rotation:[0f,0f,0f,1f]}}
execute if score @s af_age matches 18 run kill @s
