execute unless data storage lumengps:io user.route run return 0
execute if data storage lumengps:io user.route.follow run return run function lumengps:route/track
function lumengps:wp/lookup with storage lumengps:io user.route
execute unless data storage lumengps:io found run return 0
data modify storage lumengps:io target set from storage lumengps:io user.route
data remove storage lumengps:io target.via
data remove storage lumengps:io target.portal
data remove storage lumengps:io target.landing
execute store success score #changed lg.tmp run data modify storage lumengps:io target set from storage lumengps:io found
execute if score #changed lg.tmp matches 1 run return 0
function lumengps:dimension
execute store success score #other lg.tmp run data modify storage lumengps:io here set from storage lumengps:io target.dim
execute if data storage lumengps:io user.route.via unless score #enableDimensionAssist lg.cfg matches 1 run return 0
execute if score #other lg.tmp matches 1 run return run function lumengps:route/via
execute if data storage lumengps:io user.route.via run tellraw @s {text:"[GPS] Travessia concluída. Rota retomada.",color:"green"}
data remove storage lumengps:io user.route.via
data remove storage lumengps:io user.route.portal
return 1
