function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.cancel
function lumengps:wp/cancel
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.cancel 0
