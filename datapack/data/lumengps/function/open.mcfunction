# Only UUID integers enter the dynamic storage path.
data modify storage lumengps:io key set value {}
data modify storage lumengps:io key.a set from entity @s UUID[0]
data modify storage lumengps:io key.b set from entity @s UUID[1]
data modify storage lumengps:io key.c set from entity @s UUID[2]
data modify storage lumengps:io key.d set from entity @s UUID[3]
data modify storage lumengps:io user set value {points:[]}
function lumengps:read with storage lumengps:io key
scoreboard players set #admin lg.tmp 0
scoreboard players set #scope lg.tmp 0
