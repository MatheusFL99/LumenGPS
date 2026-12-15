function lumengps:open
execute unless function lumengps:route/resolve run function lumengps:route/clear
execute if score @s lg.active matches 1 run function lumengps:route/draw with storage lumengps:io target
function lumengps:save with storage lumengps:io key
