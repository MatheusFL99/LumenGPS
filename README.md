# LumenGPS 🗺️✨

*Read this in other languages: [English](#english), [Português](#português)*

**Vanilla Java 26.2 – 26.4.1:** [Standalone datapack / Datapack sem Fabric](docs/datapack.md).
Use `/trigger gps` instead of `/gps`. Local routing only; no offline region access.

---

<h2 id="english">🇬🇧 English</h2>

LumenGPS is a **server-side** mod for Minecraft Fabric that adds a GPS routing system using glowing particles. The mod uses an asynchronous A* (A-Star) pathfinding algorithm to guide players to saved waypoints.

Since it is a **server-side** mod, **players do not need to install the mod on their client** to see the particle trail and use the commands! It runs fully on the server tick.

### 🌟 Features

- **Fully Server-Side:** No client mod required! Players can see the glowing trail and use all commands using their vanilla Minecraft client.
- **Terrain:** The GPS uses snapshots of loaded chunks and reads previously saved chunks asynchronously. If a short route or flight needs a straight aerial line, chat warns that this guidance can cross hazards.
- **Walking on slopes:** Intelligent mode favors gradual descents and avoids unnecessary jumps. A drop of up to three blocks can still be used. The HUD shows the height difference to the destination (↑ above, ↓ below). On foot, a waypoint counts as reached within seven blocks only if the height difference is at most 1.5 blocks.
- **Server Waypoints (Global):** Operators (OPs) can register global waypoints (like `/spawn`, `/village`) that any player can view and navigate to.
- **Interactive Prompts (Emoteless & Safe):** Clickable chat actions with overwrite confirmations, removal prompts, and smart conflict resolution when personal and server waypoints share the same name.
- **Optimized A\* Pathfinding:** Runs on Virtual Threads with an increased node limit (400k nodes) and an 8-second timeout, ensuring the server main thread **never freezes**.
- **Exploring on foot:** In intelligent mode, long walks use ground routes of about 64 blocks. Within 24 blocks of a leg's end, the GPS can plan the next leg using newly explored terrain. It keeps the original destination on the HUD, never forces chunks to load and reports when it cannot find a way forward.
- **Walking directions:** Follow the gold arrow for the next turn relative to your view. The white arrow and height show the elevation difference to the destination.
- **Building hints** appear automatically in intelligent walking mode. When building beats a detour, a private cyan particle outline marks the next block within eight blocks of you. Place it manually to advance the outline. The GPS never changes the world or consumes items.
- **Persistent Storage:** Waypoints are stored in JSON format per-player and per-server in the server `config` directory.
- **Automatic Route Cleanup:** The trail fades behind you as you walk. If you miss a point around a bend, the GPS can pick up the next nearby stretch on your level.

### Crossing gaps and climbing ledges

Building hints are on by default. Toggle **My building hints** in `/gps config`. An OP can block them for everyone with `/gps config set allowBuildHints false` and restore access with `true`. Each player's choice is saved with their player data, including while access is blocked. When hints are off, the planner skips routes that require building.

Carry common building blocks such as cobblestone, dirt or planks in your inventory, hotbar or offhand. Sand, gravel, slabs and stairs do not count. A* budgets up to four placements per route leg and charges for each placement to favor short walking detours. The [standalone datapack](docs/datapack.md) considers one construction per local search.

- **Bridge** across a level gap between solid banks.
- **Steps** up a two- or three-block ledge. Follow the outline and build the taller step from the bottom up.
- **Pillar** beside a solid ledge up to five blocks higher. Step into the outline, jump and place a block under your feet. Repeat until you can jump sideways onto the ledge. For an overhead platform, follow the trail to an open column beside it. The planner checks headroom for the jumps.

The server checks planned crossings every four ticks. If materials run out or the span becomes obstructed, it recalculates without building. Picking up more materials can enable a new shortcut on an active walk. There are no placement hints while flying or in Adventure or Spectator mode. Server protections may still prevent building.

### Assisted dimension crossing (1.2.0, opt-in)

An OP can enable `/gps config set enableDimensionAssist true` (default `false`). For Overworld ↔ Nether trips, `/gps go` and `/gps <name>` look for active Nether portal blocks within 64 horizontal blocks of your starting position, at any height. The GPS chooses the closest by 3D distance inside the world border. It searches loaded chunks incrementally, sharing a tick budget across players.

When the search finds no portal, chat and HUD identify an 8:1 estimate. For example, an Overworld waypoint at X 800, Z −400 projects to X 100, Z −50 in the Nether, at your current height. An estimate beyond the border is rejected. Cross a portal manually and the trail resumes from your arrival position toward the original waypoint with its selected scope and style. Clearing or replacing the route, disconnecting, entering an unexpected dimension, disabling assistance before crossing, or changing or removing the waypoint cancels the continuation.

### 🎮 Commands

All commands are under the `/gps` root. The mod uses the Fabric command API, offering integrated auto-completion.

| Command | Description |
|---------|-------------|
| `/gps <name>` | Shortcut for `/gps go <name>`. Navigate instantly! |
| `/gps add <name>` | Saves your current position as a personal waypoint. |
| `/gps addcord <name> <coordinates>` | Saves specific coordinates as a personal waypoint. |
| `/gps list` | Lists personal and server waypoints. Only operators can remove global waypoints. |
| `/gps follow <player>` | Tracks an online player in your dimension every five seconds. Disabling tracking stops active tracking routes. |
| `/gps go <name> [scope]` | Calculates and displays the particle trail to the waypoint. |
| `/gps share <name> [scope]` | Shares the waypoint in public chat with an `[Adicionar]` button. |
| `/gps remove <name>` | Deletes a saved personal waypoint (with confirmation). |
| `/gps clear` | Clears the active visual trail from the screen. |
| `/gps config` | Shows your building preference and the shared settings. Only OPs can edit shared settings. |
| `/gps config buildHints <true\|false>` | Turns your building hints on or off when the server permits them. |
| `/gps config set <key> <true\|false>` | Changes shared server configuration (OP only, enforced on the server). |
| `/gps server list` | Lists all server-wide waypoints. |
| `/gps server add <name>` | Saves current position as a server-wide waypoint (OP only). |
| `/gps server addcord <name> <coordinates>` | Saves coordinates as a server-wide waypoint (OP only). |
| `/gps server remove <name>` | Deletes a server-wide waypoint (OP only). |
| `/gps` or `/gps help` | Shows the in-game command help menu. |

### 🛠️ How to Install (Servers)

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) on your server compatible with Minecraft **26.4.1**.
2. Download [Fabric API](https://modrinth.com/mod/fabric-api) (version compatible with 26.4.1).
3. Place the Fabric API `.jar` and the LumenGPS `.jar` in your server's `mods` folder.
4. Start the server and enjoy! Players can connect with vanilla clients and use all features.

### 💻 Development (Developers)

LumenGPS is built using modern modding tools from the Fabric ecosystem for Minecraft 26.4.1 (*unobfuscated* code).

#### Prerequisites
- **Java 25** (JDK)
- Minecraft 26.4.1 (configured in Gradle)
- Gradle **9.9.2** via the checked-in wrapper; Fabric Loom **1.20.1**, Loader **0.20.1** and Fabric API **0.170.0+26.4.1**.

#### Setup
1. Clone the repository:
   ```bash
   git clone https://github.com/MatheusFL99/LumenGPS.git
   cd LumenGPS
   ```
2. Rebuild and generate VS Code / IntelliJ files:
   ```bash
   .\gradlew.bat genSources
   ```

#### Useful Scripts (Gradle)
- `.\gradlew.bat build` - Compiles the project and generates the `.jar` in `build/libs/`.
- `.\gradlew.bat runClient` - Starts a test Minecraft client with the mod already injected.

#### Headless tests (no game startup)
```powershell
.\gradlew.bat unitTest
.\gradlew.bat build verificationJar
```
`unitTest` exercises production conversion/planning, request invalidation, legacy config, production config-menu rows and bilingual fallbacks without starting a client, server or world. It is wired into `check`/`build`; the verification JAR is compiled only. For the dimension-assistance change, in-game validation is left to the owner; see [acceptance and manual checklist](docs/dimension-navigation.md).

#### Isolated server verification
After reading the [Minecraft EULA](https://aka.ms/MinecraftEULA), run:
```powershell
.\scripts\verify-server.ps1 -AcceptMinecraftEula
```
This builds the release JAR and a separate verification-only mod, downloads the official Fabric server launcher/API, and runs a new server twice on `127.0.0.1:25585`. Worlds, config fixtures and logs stay under a new `build/verification/server-<id>/` directory; both processes stop automatically. It checks command handlers with synthetic players, all eleven shared config keys and six global admin endpoints, non-OP denial without memory/file mutation, OP save/reload, personal and OP menus, asynchronous routes, timed tracking recalculation, dimension/disconnect cleanup, confirmation and persistence across restart. It does not check real client connections, clickable chat rendering, visible particles or real player movement; those still require an in-game test. No testing framework is installed and the verification mod is never included in the release JAR.

#### Updating from 26.2 or 26.3
Back up your world and the entire server `config/` directory before upgrading Minecraft. LumenGPS **1.4.0** targets **26.4.1**; replace the old mod and Fabric API JARs rather than keeping duplicate versions. The existing `config/lumengps.json`, `config/lumengps/waypoints/<uuid>.json` and `config/lumengps/server_waypoints.json` paths and JSON format are unchanged. Test on a copy first; do not open an upgraded world in an older Minecraft version.

---

<h2 id="português">🇧🇷 Português</h2>

LumenGPS é um mod **server-side** para Minecraft Fabric que adiciona um sistema de rotas por GPS utilizando partículas brilhantes. O mod utiliza o algoritmo de *pathfinding* A* (A-Star) processado de forma assíncrona para guiar o jogador até waypoints salvos.

Como é um mod puramente **server-side**, **os jogadores não precisam instalar o mod em seus computadores** para ver a trilha de partículas e usar os comandos! Ele roda inteiramente no tick do servidor.

### 🌟 Funcionalidades

- **Totalmente Server-Side:** Não requer mod no cliente! Os jogadores conseguem ver a trilha brilhante e usar todos os comandos usando o cliente vanilla do Minecraft.
- **Terreno:** O GPS usa cópias dos chunks carregados e lê os já salvos em segundo plano. Se uma rota curta ou um voo precisar de uma linha aérea, o chat avisa que ela indica apenas a direção e pode atravessar perigos.
- **Subidas e descidas:** O modo inteligente dá preferência a descidas graduais e evita saltos desnecessários. A rota ainda pode incluir quedas de até três blocos. O HUD indica quanto o destino está acima (↑) ou abaixo (↓). A pé, o GPS só anuncia a chegada dentro do raio de sete blocos quando a diferença de altura é de até 1,5 bloco.
- **Waypoints do Servidor (Globais):** Operadores (OPs) podem registrar pontos globais (como `/spawn`, `/vila`) que qualquer jogador pode visualizar e navegar.
- **Prompts Interativos (Sem Emotes & Seguros):** Ações clicáveis no chat com confirmação de sobrescrita, confirmação de exclusão e resolução inteligente de conflitos quando um waypoint pessoal e um do servidor possuem o mesmo nome.
- **Pathfinding A\* otimizado:** Roda em Virtual Threads com limite aumentado (400k nós) e tempo limite de 8 segundos, garantindo que a thread principal do servidor **nunca trave**.
- **Exploração a pé:** No modo inteligente, caminhadas longas usam trechos terrestres de cerca de 64 blocos. A até 24 blocos do fim de cada trecho, o GPS pode calcular o próximo com o terreno recém-explorado. Ele mantém o destino original no HUD, não força o carregamento de chunks e avisa quando não encontra como avançar.
- **Orientação a pé:** A seta dourada mostra a direção do próximo trecho em relação à câmera. A seta branca com a altura indica o desnível até o destino. Veja [como testar no seu PC](docs/teste-a-pe.md).
- **Sugestões de construção** aparecem automaticamente no modo inteligente a pé. Quando construir compensa o desvio, um contorno ciano de partículas marca o próximo bloco a até oito blocos de você. Coloque o bloco manualmente para avançar a indicação. Só você vê o contorno. O GPS não altera o mundo nem consome itens.
- **Armazenamento Persistente:** Waypoints salvos em formato JSON por jogador e por servidor na pasta `config` do servidor.
- **Limpeza automática de rota:** A trilha desaparece atrás de você enquanto caminha. Se você pular um ponto numa curva, o GPS pode retomar a trilha logo adiante, no mesmo nível.

### Como atravessar valas e subir paredões

As sugestões começam ligadas. Alterne **Minhas sugestões de construção** em `/gps config`. Um OP pode bloquear o recurso para todos com `/gps config set allowBuildHints false` e liberá-lo com `true`. A escolha fica salva nos dados de cada jogador, inclusive durante o bloqueio. Com as sugestões desligadas, o GPS exclui do cálculo os trechos que exigem construção.

Leve blocos comuns, como pedregulho, terra ou tábuas, no inventário, na barra rápida ou na mão secundária. Areia, cascalho, lajes e escadas não contam. O A* considera até quatro colocações por trecho de rota e atribui um custo a cada uma para dar preferência a desvios curtos a pé. O [datapack independente](docs/datapack.md) considera uma construção por busca local.

- **Ponte** para atravessar uma vala entre margens sólidas da mesma altura.
- **Degraus** para subir dois ou três blocos. Siga o contorno e monte o degrau mais alto de baixo para cima.
- **Pilar** ao lado de uma borda firme até cinco blocos acima. Entre no contorno, pule e coloque um bloco sob os pés. Repita até conseguir saltar para a borda. Se a plataforma estiver diretamente acima, siga a trilha até uma coluna livre ao lado dela. O cálculo verifica o espaço necessário para os saltos.

O servidor confere as travessias planejadas a cada quatro ticks. Se o material acabar ou a passagem ficar bloqueada, ele recalcula a rota sem construção. Recolher mais blocos pode liberar um atalho durante uma caminhada em andamento. As sugestões ficam desativadas durante o voo e nos modos Aventura e Espectador. Proteções de terreno ainda podem impedir a construção.

### Travessia assistida entre dimensões (1.2.0, opcional)

Um OP pode ativar `/gps config set enableDimensionAssist true` (padrão `false`). Para viajar entre Overworld e Nether, `/gps go` e `/gps <nome>` procuram blocos de portal do Nether acesos num raio horizontal de 64 blocos da posição inicial, em qualquer altura. O GPS escolhe o mais próximo em distância 3D dentro da borda do mundo. A busca percorre chunks carregados aos poucos, com tempo de processamento compartilhado entre os jogadores a cada tick.

Se a busca terminar sem encontrar portal, o chat e o HUD identificam a estimativa 8:1. Por exemplo, um waypoint do Overworld em X 800, Z −400 corresponde a X 100, Z −50 no Nether, na altura atual do jogador. Uma estimativa fora da borda é rejeitada. Ao atravessar um portal, a trilha recomeça da posição de chegada até o waypoint original, com o escopo e o estilo selecionados. Limpar ou substituir a rota, desconectar, entrar em uma dimensão inesperada, desativar a assistência antes da travessia ou alterar ou remover o waypoint cancela a retomada.

### 🎮 Comandos

Todos os comandos ficam sob a raiz `/gps`. O mod utiliza a API de comandos do Fabric, oferecendo auto-completar integrado.

| Comando | Descrição |
|---------|-----------|
| `/gps <nome>` | Atalho para `/gps go <nome>`. Navegue instantaneamente! |
| `/gps add <nome>` | Salva a sua posição atual como um waypoint pessoal. |
| `/gps addcord <nome> <coordenadas>` | Salva coordenadas específicas como um waypoint pessoal. |
| `/gps list` | Lista waypoints pessoais e de servidor com botões clicáveis `[Ir]`, `[Compartilhar]` e `[Remover]` (OP para globais). |
| `/gps follow <jogador>` | Recalcula a rota a cada cinco segundos para um jogador online na mesma dimensão. Desativar o rastreamento encerra as rotas de acompanhamento. |
| `/gps go <nome> [escopo]` | Mostra a trilha de partículas até o waypoint. |
| `/gps share <nome> [escopo]` | Compartilha o waypoint no chat público com botão `[Adicionar]`. |
| `/gps remove <nome>` | Deleta um waypoint pessoal salvo (com confirmação). |
| `/gps clear` | Limpa a trilha visual atual da tela. |
| `/gps config` | Mostra sua preferência de construção e as configurações compartilhadas. Só OPs podem alterar as regras do servidor. |
| `/gps config buildHints <true\|false>` | Liga ou desliga suas sugestões de construção quando o servidor permite. |
| `/gps config set <chave> <true\|false>` | Altera a configuração compartilhada (apenas OP, com autorização no servidor). |
| `/gps server list` | Lista todos os waypoints globais do servidor. |
| `/gps server add <nome>` | Salva a posição atual como waypoint global do servidor (apenas OP). |
| `/gps server addcord <nome> <coordenadas>` | Salva coordenadas como waypoint global do servidor (apenas OP). |
| `/gps server remove <nome>` | Deleta um waypoint global do servidor (apenas OP). |
| `/gps` ou `/gps help` | Exibe o menu de ajuda de comandos dentro do jogo. |

### 🛠️ Como Instalar (Servidores)

1. Instale o [Fabric Loader](https://fabricmc.net/use/installer/) no seu servidor compatível com Minecraft **26.4.1**.
2. Baixe o [Fabric API](https://modrinth.com/mod/fabric-api) (versão compatível com 26.4.1).
3. Coloque o `.jar` do Fabric API e o `.jar` do LumenGPS na pasta `mods` do seu servidor.
4. Inicie o servidor e divirta-se! Os jogadores podem se conectar com clientes vanilla e usar todos os recursos.

### 💻 Desenvolvimento (Programadores)

LumenGPS é construído utilizando as ferramentas modernas de modding do ecossistema Fabric para Minecraft 26.4.1 (código *unobfuscated*).

#### Pré-requisitos
- **Java 25** (JDK)
- Minecraft 26.4.1 (configurado no Gradle)
- Gradle **9.9.2** pelo wrapper versionado; Fabric Loom **1.20.1**, Loader **0.20.1** e Fabric API **0.170.0+26.4.1**.

#### Setup
1. Clone o repositório:
   ```bash
   git clone https://github.com/MatheusFL99/LumenGPS.git
   cd LumenGPS
   ```
2. Reconstrua e gere os arquivos do VS Code / IntelliJ:
   ```bash
   .\gradlew.bat genSources
   ```

#### Scripts Úteis (Gradle)
- `.\gradlew.bat build` - Compila o projeto e gera o `.jar` em `build/libs/`.
- `.\gradlew.bat runClient` - Inicia um cliente Minecraft de testes com o mod já injetado.

#### Testes headless (sem iniciar o jogo)
```powershell
.\gradlew.bat unitTest
.\gradlew.bat build verificationJar
```
`unitTest` exercita a lógica real de conversão/planejamento, invalidação de requisições, configuração legada, linhas reais do menu de configuração e fallbacks bilíngues sem iniciar cliente, servidor ou mundo. Integra `check`/`build`; o JAR do probe é apenas compilado. Nesta feature a validação no jogo fica a cargo do usuário; veja [aceitação e checklist manual](docs/dimension-navigation.md).

#### Verificação em servidor isolado
Depois de ler a [EULA do Minecraft](https://aka.ms/MinecraftEULA), execute:
```powershell
.\scripts\verify-server.ps1 -AcceptMinecraftEula
```
O script compila o JAR de distribuição e um mod separado somente de verificação, baixa o launcher oficial do servidor Fabric/API e executa duas vezes um servidor novo em `127.0.0.1:25585`. Mundo, configurações de teste e logs ficam em um novo diretório `build/verification/server-<id>/`; os processos encerram automaticamente. Verifica handlers com jogadores sintéticos, as onze chaves de configuração compartilhada e seis comandos administrativos globais, negação a não-OP sem alteração em memória/arquivo, gravação/recarga por OP, menus pessoais e de OP, rotas assíncronas, recálculo temporizado de tracking, limpeza por dimensão/desconexão, confirmação e persistência após reiniciar. Não verifica conexões reais de clientes, renderização do chat clicável, partículas visíveis ou movimento de jogadores reais; esses pontos ainda exigem teste dentro do jogo. Nenhum framework de testes é instalado e o mod de verificação nunca integra o JAR de distribuição.

#### Atualização a partir da 26.2 ou 26.3
Faça backup do mundo e de toda a pasta `config/` do servidor antes de atualizar o Minecraft. O LumenGPS **1.4.0** tem como alvo **26.4.1**; substitua os JARs antigos do mod e Fabric API, sem manter versões duplicadas. Os caminhos e o formato JSON existentes de `config/lumengps.json`, `config/lumengps/waypoints/<uuid>.json` e `config/lumengps/server_waypoints.json` permanecem iguais. Teste primeiro em uma cópia; não abra um mundo atualizado em uma versão anterior do Minecraft.
