# LumenGPS sem Fabric — Java Edition 26.2 a 26.4.1

O [datapack](../datapack) é independente do mod. Funciona no servidor vanilla ou em um mundo local, sem instalação no cliente. A interface é em português. Não é para Bedrock.

## Instalação

1. Use o ZIP **lumengps-datapack-1.4.0.zip** gerado em `build/libs` ou copie a pasta [datapack](../datapack) inteira com o nome `lumengps`. Coloque **uma só** dessas opções em `<mundo>/datapacks/`. O arquivo `pack.mcmeta` deve estar na raiz do ZIP ou da pasta.
2. Abra o mundo ou execute `/reload` como operador. Confira `/datapack list enabled`.
3. Como jogador, abra **`/trigger gps`**. Para testar, salve sua posição com `/trigger gps.add set 1`, afaste-se mais de sete blocos e use `/trigger gps.go set 1`.

Não é necessário habilitar blocos de comando. Os dados ficam no mundo (command storage e placares), não nos JSON do Fabric. Não há importação automática. Faça backup do mundo antes de instalar ou atualizar. Para desativar, remova o ZIP com o servidor parado; os dados persistidos não são apagados.

## Comandos dos jogadores

O identificador de um ponto é um número **N de 1 a 9999**. Para dar um nome visível, segure na mão principal um item renomeado na bigorna ao salvar. O item não é consumido. O nome é só um rótulo, não uma chave. Cada jogador tem seus próprios números e há uma lista global separada.

| Comando | Ação |
| --- | --- |
| `/trigger gps` | Abrir o menu com botões e exemplos. |
| `/trigger gps.add set N` | Salvar a posição atual. |
| `/trigger gps.style set N` | Estilo de novos pontos: 1 glow, 2 fire, 3 soul, 4 end, 5 emerald. |
| `/trigger gps.list` ou `/trigger gps.servers` | Listar todos ou só globais. Use os botões ou acrescente `set P` para a página P (8 itens por lista). |
| `/trigger gps.go set N` | Ir ao ponto. Em caso de conflito, escolher o escopo no chat. |
| `/trigger gps.share set N` | Publicar uma cópia no chat. O botão Adicionar vale enquanto a cópia estiver entre os últimos 64 compartilhamentos do mundo. |
| `/trigger gps.remove set N` | Solicitar remoção pessoal. Confirmar ou cancelar no chat. |
| `/trigger gps.players` | Listar outros jogadores online. Clique ou use `/trigger gps.follow set ID` na mesma dimensão. |
| `/trigger gps.clear` | Encerrar a navegação ou o rastreamento. |
| `/trigger gps.config` | Consultar as regras do servidor e alternar as sugestões pessoais de construção. |
| `/trigger gps.build` | Ligar ou desligar as sugestões de construção para você. |

Para escolher explicitamente, use número negativo em `gps.go` ou `gps.share` para o pessoal; para o global, use `gps.servergo` ou `gps.servershare` com número positivo. O ponto automático **death** usa o número especial **10000** nos comandos e aparece como #0 na lista. Ao importar a morte de outra pessoa, a cópia vai para 9999, não para a sua morte.

Para salvar coordenadas na dimensão atual, execute em sequência:

```mcfunction
/trigger gps.x set 800
/trigger gps.y set 72
/trigger gps.z set -400
/trigger gps.coords set 2
```

Os três valores permanecem até serem alterados; informe todos, inclusive zeros. Limites de entrada: X/Z entre −29999984 e 29999984, Y entre −64 e 319. Confira a altura da dimensão e a borda do seu servidor.

## Sugestões de construção

Com `intelligentMode` ligado, leve blocos como terra, pedra, pedregulho ou tábuas na barra rápida, no inventário ou na mão secundária. Quando construir compensar o desvio, você verá **um contorno ciano** a até oito blocos. Coloque o bloco indicado manualmente. O GPS reavalia a passagem e o estoque a cada 10 ticks e aponta a próxima posição. Só você vê essas partículas. O datapack não coloca blocos nem consome itens.

Cada busca local compara os caminhos a pé com uma construção de **até quatro blocos** e favorece desvios curtos que poupem material.

- **Ponte** para cruzar em linha reta entre margens na mesma altura.
- **Degrau** para vencer uma subida de dois blocos ou **escada** para uma subida de três. A escada usa uma coluna de um bloco e outra de dois, ambas apoiadas no chão. Construa a segunda coluna de baixo para cima.
- **Pilar** para alcançar uma saída lateral firme. Posicione-se no contorno, pule e coloque o bloco sob os pés. Com o HUD ligado, a barra indica quando pular. Repita até conseguir saltar para o destino. Se a plataforma estiver diretamente acima, siga a trilha até uma posição livre ao lado dela.

O cálculo exige espaço para os saltos, apoios reconhecidos e posições de ar em chunks carregados. Não há sugestões durante o voo, nos modos Aventura e Espectador ou sem material suficiente. Confira a [lista de itens aceitos](../datapack/data/lumengps/tags/item/bridge_blocks.json) e os [blocos de apoio reconhecidos](../datapack/data/lumengps/tags/block/bridge_support.json). Proteções de terreno podem impedir a colocação.

## Administração

As sugestões começam ligadas para todos. No painel administrativo, alterne `allowBuildHints` para permitir ou bloquear pontes, degraus e pilares nas rotas. O bloqueio vale para todos, inclusive OPs, e preserva a preferência de cada UUID. Quando o recurso é liberado, quem já havia desligado as sugestões continua com elas desligadas.

As funções administrativas exigem permissão vanilla para `/function`. Execute como jogador, não pelo console sem executor. Os botões globais de remoção podem aparecer para todos, mas não concedem permissão.

```mcfunction
/function lumengps:admin/add {slot:1}
/function lumengps:admin/coords {slot:2}
/function lumengps:admin/remove {slot:1}
/function lumengps:admin/config
```

O segundo comando usa os três placares de coordenadas do operador. O painel alterna as opções por clique. Inicialmente estão **ligadas** `intelligentMode`, `allowBuildHints`, `enableDeathWaypoint`, `showHud`, `confirmOverwrite` e `enablePlayerTracking`. Começam **desligadas** `allowWater`, `allowLava`, `enableLightPillar`, `requireCompass` e `enableDimensionAssist`. A bússola, quando exigida, deve estar em uma das mãos ao iniciar a rota para um ponto.

## Diferenças em relação ao mod

- Funções vanilla não registram a raiz Brigadier `/gps` nem recebem nomes livres via `/trigger`. O menu, os números e os rótulos substituem o comando e seu autocompletar.
- O A* ponderado é **local e síncrono**, não lê arquivos de região nem força chunks. A cada 10 ticks por jogador, com fases escalonadas, avalia até 20 nós e 72 tentativas de fila. A trilha é redesenhada a partir da posição atual. A continuação elevada (até 16 passos) indica a direção, **não** um caminho garantido. Tags aproximam colisões, degraus, escalada e líquidos. Voar de elytra ou desligar o modo inteligente permite trajetos sem apoio. Avalie o custo antes de usar com muitos jogadores.
- A barra mostra distância aproximada em blocos. A chegada encerra a rota em até 7 blocos para pontos e 3 para jogadores. A pé, a diferença de altura deve ser de até 1,5 bloco e não pode haver uma colocação indicada. Quando a subida termina no nível do destino, a rota aguarda o salto até esse piso, mesmo que o último bloco do pilar já esteja colocado. O rastreamento atualiza a posição a cada ciclo e termina se o alvo sair ou mudar de dimensão.
- Com assistência, Overworld ↔ Nether procura o portal ativo mais próximo na caixa de **±8 em X/Z e ±4 em Y** ao iniciar, não no raio de 64 em toda a altura do mod. Sem portal, indica uma estimativa 8:1 na altura atual, respeitando limites fixos, não bordas personalizadas. Atravesse manualmente. A rota retoma no destino se o ponto não mudou. O End não tem conversão. A saída do jogador limpa a rota na próxima entrada.

## Build e verificação

```powershell
.\gradlew.bat datapackZip
.\scripts\verify-datapack.ps1 -Version 26.4.1 -DatapackPath build/libs/lumengps-datapack-1.4.0.zip
.\scripts\verify-datapack.ps1 -Version 26.3 -DatapackPath build/libs/lumengps-datapack-1.4.0.zip
.\scripts\verify-datapack.ps1 -Version 26.2 -DatapackPath build/libs/lumengps-datapack-1.4.0.zip
```

O build normal também produz o ZIP. O [teste](../scripts/verify-datapack.ps1) requer Java 25, o JAR vanilla da versão no cache do Loom e a [EULA](https://aka.ms/MinecraftEULA) previamente aceita em `run/eula.txt`. Usa mundos descartáveis em `build/verification`, loopback, porta dinâmica e suportes de armadura. Não aceita a EULA automaticamente.

**Checklist com dois clientes:** testar o menu sem OP e o painel com OP; salvar pontos homônimos em escopos diferentes; compartilhar e recusar uma sobrescrita; caminhar, voar, conferir partículas privadas, pilar e HUD; morrer e usar o atalho; seguir outro jogador e desconectá-lo; atravessar um portal e conferir a retomada; reiniciar o mundo e conferir a persistência.

Para conferir o contorno, abra uma vala de dois blocos de largura e quatro de profundidade, com um desvio longo pelas laterais. Inicie uma rota até a outra margem com uma pedra na barra e outra no inventário. Confira se apenas o jogador em rota vê a primeira posição. Retire uma pedra e confirme que o contorno some. Reponha a pedra, construa a ponte e confira se a indicação avança uma posição por vez.
