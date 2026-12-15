function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.share
execute if score #slot lg.tmp matches -9999..-1 run scoreboard players set #scope lg.tmp 1
execute if score #scope lg.tmp matches 1 run scoreboard players set #neg lg.tmp -1
execute if score #scope lg.tmp matches 1 run scoreboard players operation #slot lg.tmp *= #neg lg.tmp
execute if score #slot lg.tmp matches 10000 run scoreboard players set #scope lg.tmp 1
execute if score #slot lg.tmp matches 10000 run scoreboard players set #slot lg.tmp 0
execute unless score #slot lg.tmp matches 0..9999 run tellraw @s {text:"[GPS] Use um número de 1 a 9999.",color:"red"}
execute if score #slot lg.tmp matches 0..9999 run function lumengps:wp/share
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.share 0
