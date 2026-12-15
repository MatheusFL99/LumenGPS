function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.style
function lumengps:style
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.style 0
