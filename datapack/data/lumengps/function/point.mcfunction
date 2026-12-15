data modify storage lumengps:io point set value {style:"glow"}
execute store result storage lumengps:io point.slot int 1 run scoreboard players get #slot lg.tmp
function lumengps:dimension
data modify storage lumengps:io point.dim set from storage lumengps:io here
execute if data storage lumengps:io user.style run data modify storage lumengps:io point.style set from storage lumengps:io user.style
execute if data entity @s SelectedItem.components."minecraft:custom_name" run data modify storage lumengps:io point.name set string entity @s SelectedItem.components."minecraft:custom_name"
execute if data entity @s SelectedItem.components."minecraft:custom_name".text run data modify storage lumengps:io point.name set string entity @s SelectedItem.components."minecraft:custom_name".text
execute store result storage lumengps:io point.x int 1 run data get entity @s Pos[0]
execute store result storage lumengps:io point.y int 1 run data get entity @s Pos[1]
execute store result storage lumengps:io point.z int 1 run data get entity @s Pos[2]
