data modify storage lumengps:io query set value {action:"share"}
execute unless function lumengps:wp/resolve run return 0
function lumengps:wp/next_id
# Snapshot the point: later edits do not silently change a recipient's destination.
data modify storage lumengps:io share set value {}
data modify storage lumengps:io share.point set from storage lumengps:io found
data remove storage lumengps:io share.point.scope
execute store result storage lumengps:io share.id int 1 run scoreboard players get #wp.id lg.cfg
execute unless data storage lumengps:db shares run data modify storage lumengps:db shares set value []
data modify storage lumengps:db shares append from storage lumengps:io share
execute if data storage lumengps:db shares[64] run data remove storage lumengps:db shares[0]
function lumengps:wp/broadcast with storage lumengps:io share
