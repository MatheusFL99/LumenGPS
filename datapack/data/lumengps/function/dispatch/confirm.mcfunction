function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.confirm
function lumengps:wp/confirm
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.confirm 0
