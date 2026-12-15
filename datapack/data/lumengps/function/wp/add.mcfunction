execute unless score #slot lg.tmp matches 1..9999 run return 0
execute unless score #scope lg.tmp matches 2 run scoreboard players set #scope lg.tmp 1
execute if score #scope lg.tmp matches 2 unless score #admin lg.tmp matches 1 run return 0
execute unless data storage lumengps:io point.x run return 0
function lumengps:wp/query
data modify storage lumengps:io point.slot set from storage lumengps:io query.slot
data remove storage lumengps:io user.pending
execute if data storage lumengps:io found if score #confirmOverwrite lg.cfg matches 1 run return run function lumengps:wp/overwrite
function lumengps:wp/save with storage lumengps:io query
