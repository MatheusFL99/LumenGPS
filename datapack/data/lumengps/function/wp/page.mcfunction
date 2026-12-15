scoreboard players operation #wp.index lg.tmp = #wp.first lg.tmp
execute if score #wp.size lg.tmp > #wp.end lg.tmp run scoreboard players set #wp.more lg.tmp 1
execute unless score #wp.index lg.tmp < #wp.size lg.tmp run tellraw @s {text:"Nenhum ponto nesta página.",color:"gray"}
execute if score #wp.index lg.tmp < #wp.size lg.tmp run function lumengps:wp/row
