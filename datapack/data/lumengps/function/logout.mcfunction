function lumengps:open
data remove storage lumengps:io user.pending
data remove storage lumengps:io user.route
scoreboard players reset @s lg.left
scoreboard players set @s lg.active 0
function lumengps:save with storage lumengps:io key
