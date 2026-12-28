scoreboard players set #arrived lg.tmp 0
$execute positioned $(x) $(y) $(z) if data storage lumengps:io user.route.via if entity @s[distance=..2] unless data storage lumengps:io user.notified run function lumengps:route/ready
$execute positioned $(x) $(y) $(z) unless data storage lumengps:io user.route.via unless data storage lumengps:io user.route.follow if entity @s[distance=..7] run scoreboard players set #arrived lg.tmp 1
$execute positioned $(x) $(y) $(z) if data storage lumengps:io user.route.follow if entity @s[distance=..3] run scoreboard players set #arrived lg.tmp 1
function lumengps:trail/render
execute if score #arrived lg.tmp matches 1 unless data entity @s {FallFlying:1b} unless data entity @s {abilities:{flying:1b}} run function lumengps:route/check_height
# A nearby destination may still be across a gap.
execute if score #br.shown lg.tmp matches 1.. run scoreboard players set #arrived lg.tmp 0
execute if score #arrived lg.tmp matches 1 run tellraw @s {text:"[GPS] Você chegou!",color:"green"}
execute if score #arrived lg.tmp matches 1 run return run function lumengps:route/clear
execute if score #showHud lg.cfg matches 1 run function lumengps:route/hud
