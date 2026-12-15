function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.servershare
scoreboard players set #scope lg.tmp 2
execute unless score #slot lg.tmp matches 1..9999 run tellraw @s {text:"[GPS] Use um número de 1 a 9999.",color:"red"}
execute if score #slot lg.tmp matches 1..9999 run function lumengps:wp/share
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.servershare 0
