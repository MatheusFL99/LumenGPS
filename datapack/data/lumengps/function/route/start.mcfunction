execute if score #requireCompass lg.cfg matches 1 unless items entity @s weapon.mainhand minecraft:compass unless items entity @s weapon.offhand minecraft:compass run return run tellraw @s {text:"[GPS] Segure uma bússola.",color:"red"}
function lumengps:dimension
execute store success score #other lg.tmp run data modify storage lumengps:io here set from storage lumengps:io target.dim
execute if score #other lg.tmp matches 1 unless function lumengps:route/project run return run tellraw @s {text:"[GPS] Outra dimensão ou projeção fora dos limites.",color:"red"}
data modify storage lumengps:io user.route set from storage lumengps:io target
execute if score #other lg.tmp matches 1 run function lumengps:route/cross
scoreboard players set @s lg.active 1
tellraw @s [{text:"[GPS] Rota iniciada • ",color:"green"},{nbt:"target.slot",storage:"lumengps:io"},{text:" "},{nbt:"target.name",storage:"lumengps:io"}]
