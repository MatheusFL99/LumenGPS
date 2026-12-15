function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.follow
function lumengps:route/follow
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.follow 0
