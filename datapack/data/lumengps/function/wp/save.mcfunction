# Replace in place to keep pagination stable; append only new slots.
$execute if score #wp.scope lg.tmp matches 1 if data storage lumengps:io user.points[{slot:$(slot)}] run data modify storage lumengps:io user.points[{slot:$(slot)}] set from storage lumengps:io point
$execute if score #wp.scope lg.tmp matches 1 unless data storage lumengps:io user.points[{slot:$(slot)}] run data modify storage lumengps:io user.points append from storage lumengps:io point
$execute if score #wp.scope lg.tmp matches 2 if data storage lumengps:db global.points[{slot:$(slot)}] run data modify storage lumengps:db global.points[{slot:$(slot)}] set from storage lumengps:io point
$execute if score #wp.scope lg.tmp matches 2 unless data storage lumengps:db global.points[{slot:$(slot)}] run data modify storage lumengps:db global.points append from storage lumengps:io point
$execute if score #wp.scope lg.tmp matches 1 run tellraw @s {text:"GPS • Ponto pessoal #$(slot) salvo.",color:"green"}
$execute if score #wp.scope lg.tmp matches 2 run tellraw @s {text:"GPS • Ponto do servidor #$(slot) salvo.",color:"light_purple"}
