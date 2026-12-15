execute unless score #slot lg.tmp matches 0..9999 run return 0
execute unless score #scope lg.tmp matches 2 run scoreboard players set #scope lg.tmp 1
execute if score #scope lg.tmp matches 2 unless score #admin lg.tmp matches 1 run return 0
execute unless function lumengps:wp/resolve run return 0
data modify storage lumengps:io user.pending set value {action:"delete"}
tellraw @s {text:"GPS • Remover este ponto?",color:"yellow"}
function lumengps:wp/prompt
