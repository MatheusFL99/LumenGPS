execute unless score @s gps.x matches -29999984..29999984 run return run tellraw @s {text:"[GPS] Coordenada X inválida.",color:"red"}
execute unless score @s gps.y matches -64..319 run return run tellraw @s {text:"[GPS] Coordenada Y inválida.",color:"red"}
execute unless score @s gps.z matches -29999984..29999984 run return run tellraw @s {text:"[GPS] Coordenada Z inválida.",color:"red"}
function lumengps:point
execute store result storage lumengps:io point.x int 1 run scoreboard players get @s gps.x
execute store result storage lumengps:io point.y int 1 run scoreboard players get @s gps.y
execute store result storage lumengps:io point.z int 1 run scoreboard players get @s gps.z
function lumengps:wp/add
