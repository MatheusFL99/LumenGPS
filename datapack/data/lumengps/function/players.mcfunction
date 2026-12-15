tellraw @s {text:"[GPS] Jogadores online • clique para seguir",color:"gold"}
tag @s add lg.viewer
execute as @a[tag=!lg.viewer] run function lumengps:player
tag @s remove lg.viewer
