# Como testar o LumenGPS a pé

## Em um mundo individual pelo Prism Launcher

Crie uma instância separada com Minecraft Java 26.4.1, Java 25 e Fabric Loader 0.20.1. Na pasta `mods` dessa instância, coloque o Fabric API 0.170.0+26.4.1 e [lumengps-1.3.0.jar](../build/libs/lumengps-1.3.0.jar). Abra um mundo novo em Sobrevivência. Nesse caso, o mod roda no servidor integrado do jogo.

## No projeto

Com o JDK 25, abra o PowerShell na pasta do LumenGPS e execute `.\gradlew.bat runClient`. O Gradle inicia o Minecraft com o mod no ambiente de desenvolvimento. Crie um mundo novo, escolha Sobrevivência e habilite comandos se quiser testar opções de administrador.

## Com cliente vanilla

Para conferir o que um jogador sem mods vê, use um servidor de testes Fabric separado. As versões usadas nesta rodada foram Minecraft Java 26.4.1, Fabric Loader 0.20.1, Fabric API 0.170.0+26.4.1 e Java 25.

1. Execute `.\gradlew.bat build` para gerar o JAR.
2. Com o servidor desligado, coloque o Fabric API e [lumengps-1.3.0.jar](../build/libs/lumengps-1.3.0.jar) na pasta `mods` do servidor. Mantenha apenas uma versão do LumenGPS. O arquivo `-sources.jar` contém o código-fonte.
3. Inicie o servidor. No Minecraft Java 26.4.1 sem mods, abra **Multijogador → Conexão direta**. Para servidor na mesma máquina com a porta padrão, use `localhost:25565`.

## Caminhada

No chat, execute um comando de cada vez.

```text
/gps add inicio
/gps addcord leste ~1100 ~ ~
/gps go leste
```

O destino fica 1.100 blocos a leste, na altura inicial. A altura da superfície distante ainda é desconhecida. Para testar outra direção a partir do ponto atual, use `/gps addcord norte ~ ~ ~-1300` e `/gps go norte`. Escolha nomes novos se já tiver esses pontos.

Para reproduzir as caminhadas, use a seed `84235492`, tipo de mundo **Biomas grandes**, dificuldade pacífica e comandos habilitados. Em um mundo novo para cada percurso, use `/tp @s -9993.5 63 -9988.5` apenas para chegar à partida. Espere o terreno aparecer. A altura abaixo já considera o solo encontrado no teste.

| Percurso | Salvar | Navegar |
| --- | --- | --- |
| Tundra, 1.100 blocos | `/gps addcord tundra -8894 68 -9989` | `/gps go tundra` |
| Polar, 1.300 blocos | `/gps addcord polar -9994 66 -11289` | `/gps go polar` |

- Deixe as partículas em **Todas**, mantenha a interface visível e caminhe sem correr, montar ou usar efeitos. Ative o salto automático se preferir.
- Siga a trilha. A seta dourada indica esquerda, frente ou direita em relação à câmera. A seta branca com metros indica o desnível até o destino. A distância deve continuar apontando para o destino durante a troca de trechos.
- Verifique curvas junto a árvores, subidas e descidas. Se sair da trilha, aproxime-se dela novamente. Se o GPS informar que não encontrou passagem, tente um ponto em outra direção. Um rio pode interromper o caminho quando a passagem por água está desativada.
- Se o destino estiver dentro de uma montanha ou no ar, a chegada pode não ser confirmada. Para testar um ponto no solo com altura conhecida, salve-o com `/gps add` no local e navegue de volta mais tarde.
- Para interromper, use `/gps clear`. Para voltar, use `/gps go inicio`.

## Verificação opcional

Use um mundo novo e deixe o jogo carregar o terreno normalmente. Em servidor de teste com OP, `/forceload query` informa se existem chunks mantidos à força na dimensão. Esse comando sozinho não comprova que o terreno é inédito. Compare as estatísticas de caminhada, corrida, natação e saltos antes e depois. O contador de caminhada pode ser menor que o deslocamento total porque parte do percurso ocorre no ar.

Se o HUD estiver desativado, confira `/gps config`. Alterações como `/gps config set showHud true` e `/gps config set intelligentMode true` afetam o servidor inteiro e exigem permissão.
