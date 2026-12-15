execute unless score #enablePlayerTracking lg.cfg matches 1 run return 0
execute store result score #slot lg.tmp run data get storage lumengps:io user.route.follow
execute unless function lumengps:route/find run return run function lumengps:route/lost
execute store success score #different lg.tmp run data modify storage lumengps:io target.uuid set from storage lumengps:io user.route.uuid
execute if score #different lg.tmp matches 1 run return run function lumengps:route/lost
return 1
