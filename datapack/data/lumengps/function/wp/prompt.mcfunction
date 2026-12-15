function lumengps:wp/next_id
execute store result storage lumengps:io user.pending.id int 1 run scoreboard players get #wp.id lg.cfg
data modify storage lumengps:io user.pending.before set from storage lumengps:io found
function lumengps:wp/buttons with storage lumengps:io user.pending
