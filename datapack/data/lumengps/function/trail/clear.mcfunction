# Fluid permissions apply to both feet and head, including swimming.
execute unless block ~ ~ ~ #lumengps:open unless function lumengps:trail/fluid run return 0
execute if block ~ ~1 ~ #lumengps:open run return 1
execute positioned ~ ~1 ~ run return run function lumengps:trail/fluid
