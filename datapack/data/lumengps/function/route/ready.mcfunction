data modify storage lumengps:io user.notified set value 1b
execute if data storage lumengps:io user.route.portal run return run tellraw @s {text:"[GPS] Entre no portal para continuar.",color:"light_purple"}
tellraw @s {text:"[GPS] Local estimado. Encontre ou construa um portal e atravesse.",color:"yellow"}
