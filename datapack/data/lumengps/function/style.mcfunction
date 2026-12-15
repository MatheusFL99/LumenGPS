execute unless score #slot lg.tmp matches 1..5 run return run tellraw @s {text:"[GPS] 1 glow • 2 fire • 3 soul • 4 end • 5 emerald"}
execute if score #slot lg.tmp matches 1 run data modify storage lumengps:io user.style set value "glow"
execute if score #slot lg.tmp matches 2 run data modify storage lumengps:io user.style set value "fire"
execute if score #slot lg.tmp matches 3 run data modify storage lumengps:io user.style set value "soul"
execute if score #slot lg.tmp matches 4 run data modify storage lumengps:io user.style set value "end"
execute if score #slot lg.tmp matches 5 run data modify storage lumengps:io user.style set value "emerald"
tellraw @s [{text:"[GPS] Estilo para novos pontos: ",color:"gold"},{nbt:"user.style",storage:"lumengps:io"}]
