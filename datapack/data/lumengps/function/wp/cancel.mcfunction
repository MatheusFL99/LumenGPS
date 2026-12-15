execute store result score #wp.expected lg.tmp run data get storage lumengps:io user.pending.id
execute unless score #wp.expected lg.tmp matches 1.. run return run function lumengps:wp/expired
execute unless score @s gps.cancel = #wp.expected lg.tmp run return run function lumengps:wp/expired
data remove storage lumengps:io user.pending
tellraw @s {text:"GPS • Operação cancelada.",color:"gray"}
