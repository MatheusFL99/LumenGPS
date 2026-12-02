# LumenGPS 🗺️✨

*Read this in other languages: [English](#english), [Português](#português)*

---

<h2 id="english">🇬🇧 English</h2>

LumenGPS is a **server-side** mod for Minecraft Fabric that adds a GPS routing system using glowing particles. The mod uses an asynchronous A* (A-Star) pathfinding algorithm to guide players to saved waypoints.

Since it is a **server-side** mod, **players do not need to install the mod on their client** to see the particle trail and use the commands! It runs fully on the server tick.

### 🌟 Features

- **Fully Server-Side:** No client mod required! Players can see the glowing trail and use all commands using their vanilla Minecraft client.
- **Offline Chunk Pathfinding:** Calculates paths even through unloaded or unexplored chunks by reading `.mca` region files directly from the server disk asynchronously.
- **Visual Navigation (Glowing Trail):** Particles guide you along the correct path, avoiding obstacles, descending cliffs, and climbing blocks.
- **Server Waypoints (Global):** Operators (OPs) can register global waypoints (like `/spawn`, `/village`) that any player can view and navigate to.
- **Interactive Prompts (Emoteless & Safe):** Clickable chat actions with overwrite confirmations, removal prompts, and smart conflict resolution when personal and server waypoints share the same name.
- **Optimized A\* Pathfinding:** Runs on Virtual Threads with an increased node limit (400k nodes) and an 8-second timeout, ensuring the server main thread **never freezes**.
- **Aerial Fallback & Extension:** Generates straight elevated paths if A* fails, or extends a partial ground path with a straight line to guide you all the way.
- **Persistent Storage:** Waypoints are stored in JSON format per-player and per-server in the server `config` directory.
- **Automatic Route Cleanup:** The trail gradually disappears behind you as you walk.

### Assisted dimension crossing (1.2.0, opt-in)

An OP can enable `/gps config set enableDimensionAssist true` (default: `false`). `/gps go` then offers an **estimated crossing approach** for Overworld ↔ Nether destinations, using the selected personal/server waypoint and its style. It converts the destination's X/Z into your **current** dimension: an Overworld target `(800, -400)` gives Nether `(100, -50)`; a Nether target `(100, -50)` gives Overworld `(800, -400)`. Negative division rounds down (`-1 / 8 → -1`). Y uses your current block height, constrained to the current build limits; out-of-border/range estimates are rejected instead of clamped.

This does not locate, create or guarantee a portal or safe passage. Chat/HUD label the estimate, and reaching it is **not** arrival at the waypoint. Cross a portal manually, then run `/gps go` again. End/custom dimension pairs remain unsupported; same-dimension navigation is unchanged. Tracking remains same-dimension only. Changing dimension cancels routes and pending calculations; clearing/replacing a request or disconnecting prevents stale calculations from restoring it. Existing waypoint files are unchanged, and legacy config files keep assistance disabled. Only OPs can change the flag; other players can view its value without controls.

### 🎮 Commands

All commands are under the `/gps` root. The mod uses the Fabric command API, offering integrated auto-completion.

| Command | Description |
|---------|-------------|
| `/gps <name>` | Shortcut for `/gps go <name>`. Navigate instantly! |
| `/gps add <name>` | Saves your current position as a personal waypoint. |
| `/gps addcord <name> <coordinates>` | Saves specific coordinates as a personal waypoint. |
| `/gps list` | Lists personal and server waypoints with clickable `[Ir]`, `[Compartilhar]`, and `[Remover]` (OP only) buttons. |
| `/gps go <name> [scope]` | Calculates and displays the particle trail to the waypoint. |
| `/gps share <name> [scope]` | Shares the waypoint in public chat with an `[Adicionar]` button. |
| `/gps remove <name>` | Deletes a saved personal waypoint (with confirmation). |
| `/gps clear` | Clears the active visual trail from the screen. |
| `/gps config` | Shows the shared server configuration; only OPs see toggle controls. |
| `/gps config set <key> <true\|false>` | Changes shared server configuration (OP only, enforced on the server). |
| `/gps server list` | Lists all server-wide waypoints. |
| `/gps server add <name>` | Saves current position as a server-wide waypoint (OP only). |
| `/gps server addcord <name> <coordinates>` | Saves coordinates as a server-wide waypoint (OP only). |
| `/gps server remove <name>` | Deletes a server-wide waypoint (OP only). |
| `/gps` or `/gps help` | Shows the in-game command help menu. |

### 🛠️ How to Install (Servers)

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) on your server compatible with Minecraft **26.3**.
2. Download [Fabric API](https://modrinth.com/mod/fabric-api) (version compatible with 26.3).
3. Place the Fabric API `.jar` and the LumenGPS `.jar` in your server's `mods` folder.
4. Start the server and enjoy! Players can connect with vanilla clients and use all features.

### 💻 Development (Developers)

LumenGPS is built using modern modding tools from the Fabric ecosystem for Minecraft 26.3 (*unobfuscated* code).

#### Prerequisites
- **Java 25** (JDK)
- Minecraft 26.3 (configured in Gradle)
- Gradle **9.6.0** via the checked-in wrapper; Fabric Loom **1.17.21**, Loader **0.19.3** and Fabric API **0.168.0+26.3**.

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
This builds the release JAR and a separate verification-only mod, downloads the official Fabric server launcher/API, and runs a new server twice on `127.0.0.1:25585`. Worlds, config fixtures and logs stay under a new `build/verification/server-<id>/` directory; both processes stop automatically. It checks command handlers with synthetic players, all ten config keys and six global admin endpoints, non-OP denial without memory/file mutation, OP save/reload, read-only menus, asynchronous routes, timed tracking recalculation, dimension/disconnect cleanup, confirmation and persistence across restart. It does not check real client connections, clickable chat rendering, visible particles or real player movement; those still require an in-game test. No testing framework is installed and the verification mod is never included in the release JAR.

#### Updating from 26.2
Back up your world and the entire server `config/` directory before upgrading Minecraft. LumenGPS **1.2.0** targets **26.3.x**; replace the old mod and Fabric API JARs rather than keeping duplicate versions. The existing `config/lumengps.json`, `config/lumengps/waypoints/<uuid>.json` and `config/lumengps/server_waypoints.json` paths and JSON format are unchanged. Test on a copy first; do not open an upgraded world in an older Minecraft version.

---

<h2 id="português">🇧🇷 Português</h2>

LumenGPS é um mod **server-side** para Minecraft Fabric que adiciona um sistema de rotas por GPS utilizando partículas brilhantes. O mod utiliza o algoritmo de *pathfinding* A* (A-Star) processado de forma assíncrona para guiar o jogador até waypoints salvos.

Como é um mod puramente **server-side**, **os jogadores não precisam instalar o mod em seus computadores** para ver a trilha de partículas e usar os comandos! Ele roda inteiramente no tick do servidor.

### 🌟 Funcionalidades

- **Totalmente Server-Side:** Não requer mod no cliente! Os jogadores conseguem ver a trilha brilhante e usar todos os comandos usando o cliente vanilla do Minecraft.
- **Pathfinding em Chunks Offline:** Calcula caminhos mesmo em chunks descarregados ou não explorados lendo diretamente os arquivos de região `.mca` do disco do servidor de forma assíncrona.
- **Navegação visual (Trilha Brilhante):** Partículas guiam você pelo caminho correto, contornando obstáculos, descendo precipícios e subindo blocos.
- **Waypoints do Servidor (Globais):** Operadores (OPs) podem registrar pontos globais (como `/spawn`, `/vila`) que qualquer jogador pode visualizar e navegar.
- **Prompts Interativos (Sem Emotes & Seguros):** Ações clicáveis no chat com confirmação de sobrescrita, confirmação de exclusão e resolução inteligente de conflitos quando um waypoint pessoal e um do servidor possuem o mesmo nome.
- **Pathfinding A\* otimizado:** Roda em Virtual Threads com limite aumentado (400k nós) e tempo limite de 8 segundos, garantindo que a thread principal do servidor **nunca trave**.
- **Fallback e Extensão Aérea:** Gera uma linha reta elevada se o A* falhar, ou estende um caminho terrestre parcial com uma linha reta aérea para guiar você até o destino final.
- **Armazenamento Persistente:** Waypoints salvos em formato JSON por jogador e por servidor na pasta `config` do servidor.
- **Limpeza automática de rota:** A trilha desaparece gradativamente atrás de você à medida que você caminha.

### Travessia assistida entre dimensões (1.2.0, opcional)

Um OP pode ativar `/gps config set enableDimensionAssist true` (padrão: `false`). `/gps go` passa a oferecer uma **estimativa de aproximação para travessia** entre Overworld ↔ Nether, respeitando o waypoint pessoal/global selecionado e seu estilo. Converte X/Z do destino para sua dimensão **atual**: destino Overworld `(800, -400)` resulta em Nether `(100, -50)`; destino Nether `(100, -50)` resulta em Overworld `(800, -400)`. A divisão negativa arredonda para baixo (`-1 / 8 → -1`). Y usa a altura atual do jogador limitada à altura de construção; estimativas fora da borda/limites são rejeitadas sem ajustar X/Z.

A assistência não localiza, cria nem garante portal ou passagem segura. Chat/HUD identificam a estimativa; alcançá-la **não** significa chegar ao waypoint. Atravesse um portal manualmente e execute `/gps go` novamente. Pares com End/dimensões customizadas continuam sem suporte; navegação na mesma dimensão permanece igual. Tracking continua restrito à mesma dimensão. Trocar de dimensão cancela rotas e cálculos pendentes; limpar/substituir uma solicitação ou desconectar impede que cálculos antigos restaurem a rota. Waypoints existentes não mudam, e configurações legadas mantêm assistência desativada. Só OPs alteram a opção; demais jogadores veem o valor sem controles.

### 🎮 Comandos

Todos os comandos ficam sob a raiz `/gps`. O mod utiliza a API de comandos do Fabric, oferecendo auto-completar integrado.

| Comando | Descrição |
|---------|-----------|
| `/gps <nome>` | Atalho para `/gps go <nome>`. Navegue instantaneamente! |
| `/gps add <nome>` | Salva a sua posição atual como um waypoint pessoal. |
| `/gps addcord <nome> <coordenadas>` | Salva coordenadas específicas como um waypoint pessoal. |
| `/gps list` | Lista waypoints pessoais e de servidor com botões clicáveis `[Ir]`, `[Compartilhar]` e `[Remover]` (OP para globais). |
| `/gps go <nome> [escopo]` | Mostra a trilha de partículas até o waypoint. |
| `/gps share <nome> [escopo]` | Compartilha o waypoint no chat público com botão `[Adicionar]`. |
| `/gps remove <nome>` | Deleta um waypoint pessoal salvo (com confirmação). |
| `/gps clear` | Limpa a trilha visual atual da tela. |
| `/gps config` | Exibe a configuração compartilhada do servidor; só OPs veem controles de alteração. |
| `/gps config set <chave> <true\|false>` | Altera a configuração compartilhada (apenas OP, com autorização no servidor). |
| `/gps server list` | Lista todos os waypoints globais do servidor. |
| `/gps server add <nome>` | Salva a posição atual como waypoint global do servidor (apenas OP). |
| `/gps server addcord <nome> <coordenadas>` | Salva coordenadas como waypoint global do servidor (apenas OP). |
| `/gps server remove <nome>` | Deleta um waypoint global do servidor (apenas OP). |
| `/gps` ou `/gps help` | Exibe o menu de ajuda de comandos dentro do jogo. |

### 🛠️ Como Instalar (Servidores)

1. Instale o [Fabric Loader](https://fabricmc.net/use/installer/) no seu servidor compatível com Minecraft **26.3**.
2. Baixe o [Fabric API](https://modrinth.com/mod/fabric-api) (versão compatível com 26.3).
3. Coloque o `.jar` do Fabric API e o `.jar` do LumenGPS na pasta `mods` do seu servidor.
4. Inicie o servidor e divirta-se! Os jogadores podem se conectar com clientes vanilla e usar todos os recursos.

### 💻 Desenvolvimento (Programadores)

LumenGPS é construído utilizando as ferramentas modernas de modding do ecossistema Fabric para Minecraft 26.3 (código *unobfuscated*).

#### Pré-requisitos
- **Java 25** (JDK)
- Minecraft 26.3 (configurado no Gradle)
- Gradle **9.6.0** pelo wrapper versionado; Fabric Loom **1.17.21**, Loader **0.19.3** e Fabric API **0.168.0+26.3**.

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
O script compila o JAR de distribuição e um mod separado somente de verificação, baixa o launcher oficial do servidor Fabric/API e executa duas vezes um servidor novo em `127.0.0.1:25585`. Mundo, configurações de teste e logs ficam em um novo diretório `build/verification/server-<id>/`; os processos encerram automaticamente. Verifica handlers com jogadores sintéticos, as dez chaves de configuração e seis comandos administrativos globais, negação a não-OP sem alteração em memória/arquivo, gravação/recarga por OP, menu de leitura, rotas assíncronas, recálculo temporizado de tracking, limpeza por dimensão/desconexão, confirmação e persistência após reiniciar. Não verifica conexões reais de clientes, renderização do chat clicável, partículas visíveis ou movimento de jogadores reais; esses pontos ainda exigem teste dentro do jogo. Nenhum framework de testes é instalado e o mod de verificação nunca integra o JAR de distribuição.

#### Atualização a partir da 26.2
Faça backup do mundo e de toda a pasta `config/` do servidor antes de atualizar o Minecraft. O LumenGPS **1.2.0** tem como alvo **26.3.x**; substitua os JARs antigos do mod e Fabric API, sem manter versões duplicadas. Os caminhos e o formato JSON existentes de `config/lumengps.json`, `config/lumengps/waypoints/<uuid>.json` e `config/lumengps/server_waypoints.json` permanecem iguais. Teste primeiro em uma cópia; não abra um mundo atualizado em uma versão anterior do Minecraft.
