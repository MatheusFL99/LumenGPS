data remove storage lumengps:io user.notified
data modify storage lumengps:io user.route.via set from storage lumengps:io estimate
function lumengps:route/search
execute if data storage lumengps:io user.route.portal run return run tellraw @s {text:"[GPS] Siga até o portal próximo e atravesse.",color:"light_purple"}
tellraw @s {text:"[GPS] Estimativa 8:1 • atravesse um portal para continuar.",color:"yellow"}
