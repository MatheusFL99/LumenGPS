function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.players
function lumengps:players
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.players 0
