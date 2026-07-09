# Checklist de Entrega

## Codigo

- [x] Projeto Maven Java com Gson.
- [x] Classes obrigatorias: `AgenteExplorador`, `ArenaClient`, `OllamaClient`, `DocumentoVetorial`, `PainelMapaCalor`.
- [x] DTOs para mapear JSON da Arena.
- [x] Ciclo `Sense -> Think -> Act`.
- [x] `Thread.sleep` e tratamento de anti-flood.
- [x] Mapa de calor, memoria de paredes, cofres falhados e cofres abertos.
- [x] Heuristica de recursos, cofres, exploracao e combate.
- [x] Pipeline RAG com embeddings, cosine similarity e Ollama.
- [x] Testes unitarios para heuristica, RAG e respostas de cofre.
- [x] `mvn test` passa localmente.

## Validacao Manual

- [ ] Confirmar Ollama ativo em `http://localhost:11434`.
- [ ] Confirmar modelos instalados:
  - [ ] `ollama pull qwen2.5-coder:0.5b-instruct-q4_K_M`
  - [ ] `ollama pull nomic-embed-text`
- [ ] Testar modo Missao na sala `aluno_treino_2026`.
- [ ] Validar registo, percecao, movimento, recolha de recursos e abertura de cofres.
- [ ] Testar modo Battle Royale na sala `arena_batalha_global`.
- [ ] Validar fuga de inimigos fortes e ataque com vantagem de energia.
- [ ] Confirmar no Swagger se os endpoints continuam iguais aos usados em `ArenaClient`.

## GitHub e Entrega

- [ ] Fazer commits progressivos antes da entrega final.
- [ ] Confirmar contribuicoes dos dois elementos do grupo.
- [ ] Repositorio privado no GitHub.
- [ ] Adicionar o professor `pscm@ipt.pt` como colaborador/leitor.
- [ ] Criar um ficheiro individual de auditoria de IA por aluno.
- [ ] Nomear cada auditoria no formato `Auditoria_IA_GrupoX_Numero_Nome.md` ou `.pdf`.
