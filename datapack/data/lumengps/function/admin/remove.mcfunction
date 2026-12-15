function lumengps:open
scoreboard players set #admin lg.tmp 1
scoreboard players set #scope lg.tmp 2
$scoreboard players set #slot lg.tmp $(slot)
execute unless score #slot lg.tmp matches 1..9999 run return run tellraw @s {text:"[GPS] Slot inválido.",color:"red"}
function lumengps:wp/remove
function lumengps:save with storage lumengps:io key
