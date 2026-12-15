function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.list
function lumengps:wp/list
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.list 0
