data modify storage lumengps:io target set value {style:"glow",name:"Jogador"}
data modify storage lumengps:io target.uuid set from entity @s UUID
function lumengps:dimension
data modify storage lumengps:io target.dim set from storage lumengps:io here
execute store result storage lumengps:io target.x int 1 run data get entity @s Pos[0]
execute store result storage lumengps:io target.y int 1 run data get entity @s Pos[1]
execute store result storage lumengps:io target.z int 1 run data get entity @s Pos[2]
