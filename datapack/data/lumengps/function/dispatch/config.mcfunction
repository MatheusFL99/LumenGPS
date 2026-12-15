function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.config
function lumengps:config
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.config 0
