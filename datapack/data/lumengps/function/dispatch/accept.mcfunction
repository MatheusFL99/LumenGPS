function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.accept
function lumengps:wp/accept
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.accept 0
