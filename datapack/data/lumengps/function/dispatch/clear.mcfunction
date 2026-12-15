function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.clear
function lumengps:route/clear
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.clear 0
