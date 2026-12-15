data modify storage lumengps:io user.pending set value {action:"save"}
data modify storage lumengps:io user.pending.point set from storage lumengps:io point
tellraw @s {text:"GPS • Substituir o ponto existente?",color:"yellow"}
function lumengps:wp/prompt
