# action is one of two literal internal command suffixes, never a user-supplied string.
$tellraw @s [{text:"GPS • Há dois pontos #$(slot). Qual deles? ",color:"yellow"},{text:"[Pessoal]",color:"green",click_event:{action:"run_command",command:"/trigger gps.$(action) set -$(slot)"}},{text:" [Servidor]",color:"light_purple",click_event:{action:"run_command",command:"/trigger gps.server$(action) set $(slot)"}}]
return 0
