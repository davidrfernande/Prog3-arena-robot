# Plano do Projeto: Agente Explorador na Arena 3D RAG

## Resumo

Construir um projeto Java com Maven para controlar um agente autonomo na Arena 3D RAG. O agente deve ligar-se ao servidor `https://arena.pmonteiro.ovh`, perceber o mundo por REST, decidir movimentos sem intervencao humana, evitar paredes, gerir bateria, resolver cofres com RAG via Ollama e funcionar em modo Missao e Battle Royale.

O projeto deve ser desenvolvido de forma progressiva no GitHub, com commits dos dois elementos do grupo e ficheiros individuais de auditoria de uso de IA.

## Estrutura Base

Criar um projeto Maven Java 11+ com Gson no `pom.xml`.

Classes obrigatorias:

- `AgenteExplorador.java`: classe principal, faz registo, inicia o loop `Sense -> Think -> Act`, aplica `Thread.sleep(350-400ms)` e coordena tudo.
- `ArenaClient.java`: cliente HTTP para `/register`, `/perceive`, `/action`, `/unlock` e download do manual tecnico.
- `OllamaClient.java`: cliente HTTP para `localhost:11434`, embeddings com `nomic-embed-text` e geracao com `qwen2.5-coder:0.5b-instruct-q4_K_M`.
- `DocumentoVetorial.java`: representa um chunk do manual com texto e vetor `double[]`.
- `PainelMapaCalor.java`: dashboard Swing/Graphics2D com posicao, radar, bateria, paredes, recursos, cofres e visitas.

Classes recomendadas:

- `MotorHeuristico.java`: decide movimentos.
- `MapaMemoria.java`: guarda paredes vistas, historico de visitas, cofres falhados e mapa de calor.
- `MotorRAG.java`: chunking, cosine similarity, escolha do melhor contexto e prompt final.
- DTOs/modelos para mapear o JSON da Arena com Gson.

## Implementacao

### 1. Preparacao inicial

- Criar projeto Maven e adicionar Gson `2.10.1`.
- Confirmar Java 11+.
- Instalar Ollama.
- Correr:

```bash
ollama pull qwen2.5-coder:0.5b-instruct-q4_K_M
ollama pull nomic-embed-text
```

- Verificar `http://localhost:11434`.

### 2. API da Arena

- Abrir `https://arena.pmonteiro.ovh/docs`.
- Confirmar os formatos exatos de `/register`, `/perceive`, `/action`, `/unlock` e endpoint do manual.
- Criar DTOs Java conforme o Swagger, evitando trabalhar com JSON solto em strings.

### 3. Ciclo principal do agente

- Registar o robo numa sala de treino.
- Descarregar o manual tecnico logo apos o registo.
- Criar embeddings dos chunks do manual e guardar em memoria.
- Repetir:
  - chamar `/perceive`;
  - se `game_started == false`, esperar;
  - se `game_over == true` ou agente eliminado, terminar;
  - atualizar mapa de calor e memoria;
  - se estiver em cima de um cofre com `terminal_desafio`, executar RAG e chamar `/unlock`;
  - caso contrario, decidir movimento e chamar `/action`;
  - esperar 350-400ms para evitar Anti-Flood.

### 4. Heuristica de navegacao

- Comecar com as acoes possiveis: `MOVER_NORTE`, `MOVER_SUL`, `MOVER_ESTE`, `MOVER_OESTE`.
- Remover movimentos que colidem com `objetos_fixos`.
- Priorizar recursos se a bateria estiver baixa.
- Priorizar cofres visiveis que nao estejam na blacklist.
- Usar mapa de calor para preferir casas menos visitadas.
- Evitar loops guardando historico de posicoes recentes.
- Se ficar bloqueado, escolher o movimento valido menos visitado.

### 5. RAG para cofres

- Dividir o manual por linhas/paragrafos.
- Gerar embedding para cada chunk com `nomic-embed-text`.
- Ao receber `terminal_desafio`, gerar embedding do enigma.
- Calcular cosine similarity contra todos os chunks.
- Escolher o chunk mais semelhante.
- Enviar ao modelo de geracao um prompt ChatML rigido:
  - papel: extrator de chave;
  - contexto: chunk escolhido;
  - pergunta: desafio do terminal;
  - regra: responder apenas com a chave, sem explicacoes.
- Usar temperatura `0.0`.
- Limpar a resposta antes de submeter.
- Se `/unlock` falhar, adicionar coordenada do cofre a blacklist e fugir para uma casa adjacente.

### 6. Battle Royale

- Ler `tipo_jogo` e `outros_robots` no JSON.
- Em modo Missao, ignorar combate.
- Em modo Batalha:
  - se inimigo perto e tiver muito mais HP, fugir;
  - se tiver vantagem clara de HP, aproximar/atacar;
  - continuar a valorizar cofres e recursos porque dao vantagem energetica.

### 7. Resiliencia

- Todos os pedidos HTTP devem ter timeout.
- Usar `try-catch` para falhas de rede sem fechar o programa.
- Se o servidor devolver estado bloqueado/anti-flood, esperar mais tempo antes do proximo pedido.
- Nunca fazer loop sem pausa.
- Guardar mensagens importantes no terminal para debug.

## Testes e Validacao

- Testar primeiro sem Arena real:
  - cosine similarity com vetores pequenos conhecidos;
  - blacklist de cofres falhados;
  - selecao de movimento sem bater em paredes;
  - mapa de calor a penalizar casas repetidas.
- Testar Ollama isoladamente:
  - chamada de embeddings;
  - chamada de geracao com temperatura `0.0`;
  - prompt a devolver so a chave.
- Testar na sala `aluno_treino_2026`:
  - registo;
  - percecao;
  - movimento;
  - recolha de recursos;
  - abertura de cofres.
- Testar depois na sala `arena_batalha_global`:
  - detecao de inimigos;
  - fuga com pouca energia;
  - ataque com vantagem.
- Validar antes da entrega:
  - projeto compila com Maven;
  - nao existe "classe Deus";
  - commits sao progressivos;
  - professor `pscm@ipt.pt` tem acesso ao repositorio privado;
  - cada aluno tem o seu ficheiro `Auditoria_IA_GrupoX_Numero_Nome.md` ou `.pdf`.

## Assumptions

- O projeto comeca do zero, porque o workspace atual so contem `.git`.
- A implementacao sera em Java 11+ com Maven e Gson.
- Os nomes finais dos campos JSON devem ser confirmados no Swagger antes de criar os DTOs.
- O primeiro objetivo funcional sera modo Missao; Battle Royale entra depois de navegacao e RAG estarem estaveis.
- A pausa padrao do loop sera 400ms para reduzir risco de Anti-Flood.
