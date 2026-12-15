function lumengps:open
scoreboard players operation #slot lg.tmp = @s gps.servers
scoreboard players set #scope lg.tmp 2
function lumengps:wp/list
function lumengps:save with storage lumengps:io key
scoreboard players set @s gps.servers 0
