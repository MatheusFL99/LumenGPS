# Piloto Codex no LumenGPS

Abra **a raiz do LumenGPS** em uma nova sessão do Codex no VS Code e use `$coordenar` antes da sua demanda. Com a skill, o chat principal atua como Coordenador; os sete especialistas são definidos em `.codex/agents/`. A skill guarda o roteamento e o guia técnico concentra as regras do mod. O OpenBot, seus históricos e a configuração global não são alterados.

Teste de ponta a ponta, sem alterações no mod: “Como Coordenador de Engenharia, delegue a `qa_validacao` a proposta de checks manuais para confirmar a remoção de um waypoint pessoal e a `revisor_independente` a leitura independente do fluxo de confirmação. Rode em paralelo, só leitura, sem build. Consolide os dois resultados e identifique os especialistas que realmente rodaram.”

Aceite: a sessão tem raiz no LumenGPS; o Codex inicia os perfis pelo nome, aguarda ambos e consolida as evidências; nenhum arquivo do mod muda. Em uma nova sessão, confira o modelo escolhido para o Coordenador. Se um perfil ou modelo não estiver disponível para a conta, não substitua sem avisar.

Para portar para outro projeto, copie apenas as definições e a skill após o piloto; adapte seu `AGENTS.md` e contexto técnico. Não copie a sessão, arquivos pessoais ou estados do OpenBot. Os especialistas reaproveitam descrições, não memória compartilhada.
