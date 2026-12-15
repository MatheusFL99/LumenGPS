execute unless score #enablePlayerTracking lg.cfg matches 1 run return run tellraw @s {text:"[GPS] Rastreamento desligado.",color:"red"}
execute if score @s lg.id = #slot lg.tmp run return run tellraw @s {text:"[GPS] Escolha outro jogador.",color:"red"}
execute unless function lumengps:route/find run return run tellraw @s {text:"[GPS] Jogador indisponível nesta dimensão.",color:"red"}
data modify storage lumengps:io user.route set value {}
data modify storage lumengps:io user.route.uuid set from storage lumengps:io target.uuid
execute store result storage lumengps:io user.route.follow int 1 run scoreboard players get #slot lg.tmp
scoreboard players set @s lg.active 1
tellraw @s {text:"[GPS] Seguindo jogador.",color:"green"}
