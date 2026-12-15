$execute if score #wp.page lg.tmp matches 2.. run tellraw @s {text:"[← Anterior]",color:"yellow",click_event:{action:"run_command",command:"/trigger gps.$(command) set $(prev)"}}
$execute if score #wp.more lg.tmp matches 1 run tellraw @s {text:"[Próxima →]",color:"yellow",click_event:{action:"run_command",command:"/trigger gps.$(command) set $(next)"}}
