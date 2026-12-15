$execute if score #wp.scope lg.tmp matches 1 run data remove storage lumengps:io user.points[{slot:$(slot)}]
$execute if score #wp.scope lg.tmp matches 2 run data remove storage lumengps:db global.points[{slot:$(slot)}]
$tellraw @s {text:"GPS • Ponto #$(slot) removido.",color:"green"}
