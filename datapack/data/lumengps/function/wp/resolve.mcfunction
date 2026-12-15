execute unless score #slot lg.tmp matches 0..9999 run return 0
execute unless score #scope lg.tmp matches 0..2 run return 0
function lumengps:wp/query
execute if score #scope lg.tmp matches 0 run function lumengps:wp/auto with storage lumengps:io query
execute if score #wp.scope lg.tmp matches 0 run return 0
execute unless data storage lumengps:io found run tellraw @s {text:"GPS • Ponto não encontrado.",color:"red"}
execute unless data storage lumengps:io found run return 0
return 1
