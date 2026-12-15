data modify storage lumengps:io query set value {action:"go"}
execute unless function lumengps:wp/resolve run return 0
data modify storage lumengps:io target set from storage lumengps:io found
function lumengps:route/start
