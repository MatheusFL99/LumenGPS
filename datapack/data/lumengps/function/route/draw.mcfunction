scoreboard players set #arrived lg.tmp 0
$execute positioned $(x) $(y) $(z) if data storage lumengps:io user.route.via if entity @s[distance=..2] unless data storage lumengps:io user.notified run function lumengps:route/ready
$execute positioned $(x) $(y) $(z) unless data storage lumengps:io user.route.via unless data storage lumengps:io user.route.follow if entity @s[distance=..7] run scoreboard players set #arrived lg.tmp 1
$execute positioned $(x) $(y) $(z) if data storage lumengps:io user.route.follow if entity @s[distance=..3] run scoreboard players set #arrived lg.tmp 1
execute if score #arrived lg.tmp matches 1 run tellraw @s {text:"[GPS] Você chegou!",color:"green"}
execute if score #arrived lg.tmp matches 1 run return run function lumengps:route/clear
execute if score #showHud lg.cfg matches 1 run function lumengps:route/hud
function lumengps:trail/render
