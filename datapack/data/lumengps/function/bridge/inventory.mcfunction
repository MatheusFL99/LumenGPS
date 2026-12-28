# Read stack counts without clearing items or counting the selected hotbar slot twice.
execute store result score #br.blocks lg.tmp if items entity @s hotbar.* #lumengps:bridge_blocks
execute store result score #br.extra lg.tmp if items entity @s inventory.* #lumengps:bridge_blocks
scoreboard players operation #br.blocks lg.tmp += #br.extra lg.tmp
execute store result score #br.extra lg.tmp if items entity @s weapon.offhand #lumengps:bridge_blocks
scoreboard players operation #br.blocks lg.tmp += #br.extra lg.tmp
execute if score #br.blocks lg.tmp matches 5.. run scoreboard players set #br.blocks lg.tmp 4
