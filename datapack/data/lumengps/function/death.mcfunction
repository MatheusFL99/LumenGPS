scoreboard players reset @s lg.dead
execute unless score #enableDeathWaypoint lg.cfg matches 1 run return 0
execute unless data entity @s LastDeathLocation.pos run return 0
function lumengps:open
data modify storage lumengps:io point set value {slot:0,style:"soul",name:"death"}
data modify storage lumengps:io point.dim set from entity @s LastDeathLocation.dimension
data modify storage lumengps:io point.x set from entity @s LastDeathLocation.pos[0]
data modify storage lumengps:io point.y set from entity @s LastDeathLocation.pos[1]
data modify storage lumengps:io point.z set from entity @s LastDeathLocation.pos[2]
data remove storage lumengps:io user.points[{slot:0}]
data modify storage lumengps:io user.points append from storage lumengps:io point
function lumengps:save with storage lumengps:io key
tellraw @s {text:"[GPS] death salvo • clique para voltar",color:"aqua",click_event:{action:"run_command",command:"/trigger gps.go set 10000"}}
