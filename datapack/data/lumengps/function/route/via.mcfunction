execute if data storage lumengps:io user.route.portal run function lumengps:route/check_portal with storage lumengps:io user.route.portal
execute unless data storage lumengps:io user.route.via run return 0
data modify storage lumengps:io target set from storage lumengps:io user.route.via
function lumengps:dimension
execute store success score #other lg.tmp run data modify storage lumengps:io here set from storage lumengps:io target.dim
execute if score #other lg.tmp matches 1 run return 0
execute if data storage lumengps:io user.route.portal run data modify storage lumengps:io target set from storage lumengps:io user.route.portal
return 1
