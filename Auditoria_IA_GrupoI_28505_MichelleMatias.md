# Auditoria de IA

## Identificacao

Numero do Grupo: Grupo I

Aluno: Michelle Rose Matias - numero 28505

## Nota de preenchimento

Este ficheiro regista interacoes relevantes com IA usadas para compreender,
planear, gerar, corrigir ou otimizar o projeto. Antes da entrega, substituir os
campos de identificacao pelos dados reais do aluno e, se necessario, ajustar os
prompts para ficarem exatamente iguais aos que foram usados.

## Interacao 1 - Planeamento inicial do projeto

### Prompt

Tenho de desenvolver o projeto final de Programacao III: um agente autonomo em
Java para a Arena 3D RAG. O agente tem de ligar a API REST da Arena, perceber o
mundo, decidir movimentos, evitar paredes, gerir bateria, abrir cofres com RAG
via Ollama e tambem funcionar em modo Battle Royale. Ajuda-me a criar um plano
de implementacao, a estrutura de classes e uma checklist de entrega.

### Resposta da IA

A IA sugeriu uma estrutura Maven com classes separadas para o agente principal,
cliente HTTP da Arena, cliente Ollama, motor RAG, memoria do mapa, motor
heuristico, DTOs e painel de visualizacao. Tambem recomendou o ciclo
`Sense -> Think -> Act`, pausas entre pedidos para evitar anti-flood, testes
unitarios e uma checklist para validar codigo, Ollama, GitHub e entrega.

### Como foi usado no projeto

Foi aceite a organizacao geral do projeto. A partir desta resposta foram criados
o plano do projeto, a checklist de entrega e a divisao principal entre
`AgenteExplorador`, `ArenaClient`, `MotorHeuristico`, `MapaMemoria`,
`MotorRAG`, `OllamaClient` e `PainelMapaCalor`.

## Interacao 2 - Cliente HTTP e DTOs da Arena

### Prompt

Com base na API da Arena 3D, cria um cliente HTTP em Java usando `HttpClient` e
Gson para registar o robo, pedir percecao, enviar acoes, desbloquear cofres e
descarregar o manual tecnico. Sugere tambem DTOs para mapear o JSON recebido sem
trabalhar diretamente com strings soltas.

### Resposta da IA

A IA respondeu com uma proposta de classe `ArenaClient` com timeouts, encoding
dos parametros de URL, validacao de respostas HTTP 2xx e serializacao JSON com
Gson. Tambem indicou DTOs para representar o estado do robo, objetos fixos,
recursos, cofres, outros robos e a resposta de percecao.

### Como foi usado no projeto

A solucao foi adaptada no ficheiro `src/main/java/org/example/api/ArenaClient.java`
e nos DTOs em `src/main/java/org/example/dto`. Foram mantidos os timeouts, a
validacao de status HTTP e o uso de Gson para converter a resposta de percecao
para `PerceptionResponse`.

## Interacao 3 - Ciclo autonomo Sense, Think, Act

### Prompt

Implementa a classe principal do agente explorador. O programa deve registar o
robo, descarregar o manual tecnico, preparar o RAG, entrar num loop
`Sense -> Think -> Act`, aguardar se o jogo ainda nao comecou, terminar se o
jogo acabou, tentar abrir cofres quando estiver em cima deles e mover-se quando
nao houver cofre.

### Resposta da IA

A IA sugeriu separar o arranque em metodos menores: registo do robo, preparacao
do manual tecnico e execucao do loop principal. Tambem sugeriu validar percecoes
nulas, tratar energia zero, atualizar memoria/mapa de calor, escolher entre
combate, cofre ou movimento e aplicar pausas entre ciclos.

### Como foi usado no projeto

A resposta foi usada na classe `AgenteExplorador`. O codigo final manteve a
estrutura proposta, mas foram ajustados valores praticos como delays, mensagens
de debug, tratamento de falhas de rede, confianca minima do RAG e detecao de
respostas de desbloqueio bem sucedidas ou recusadas.

## Interacao 4 - Heuristica de movimento e memoria do mapa

### Prompt

O robo precisa de explorar melhor a arena sem ficar preso. Cria uma heuristica
para escolher entre `MOVER_NORTE`, `MOVER_SUL`, `MOVER_ESTE` e `MOVER_OESTE`,
evitando paredes, movimentos bloqueados e ciclos. Deve priorizar recursos quando
a energia estiver baixa, cofres quando forem vantajosos e casas pouco visitadas
quando estiver apenas a explorar.

### Resposta da IA

A IA sugeriu uma memoria do mapa com posicoes visitadas, paredes conhecidas,
historico recente, tentativas de movimento bloqueadas, cofres falhados e cofres
abertos. Para a heuristica, sugeriu gerar candidatos de movimento, eliminar
destinos bloqueados, pontuar cada destino por recurso, cofre, visitas e risco de
ciclo, e escolher a melhor pontuacao.

### Como foi usado no projeto

A ideia foi implementada em `MapaMemoria` e `MotorHeuristico`. Foram feitas
alteracoes manuais para lidar com radar, linha de visao, cofres em blacklist,
posicoes saturadas e exploracao de fronteiras. Tambem foram adicionados testes
unitarios para validar paredes, recursos, cofres, movimentos bloqueados e
preferencia por casas novas.

## Interacao 5 - RAG local com Ollama para abrir cofres

### Prompt

Implementa um motor RAG local para resolver os desafios dos cofres. O manual
tecnico deve ser dividido em chunks, cada chunk deve ter embedding gerado pelo
Ollama com `nomic-embed-text`, o desafio do terminal deve ser comparado por
similaridade de cosseno e os melhores chunks devem ser enviados a um modelo
local para devolver apenas o codigo do cofre.

### Resposta da IA

A IA sugeriu dividir o manual em chunks com overlap, calcular embeddings, ordenar
chunks por similaridade, montar um contexto com os chunks mais relevantes e
enviar um prompt rigido ao modelo de geracao com temperatura baixa. Tambem
recomendou forcar a resposta em JSON no formato `{"codigo":"CHAVE_AQUI"}` e
limpar a resposta caso o modelo devolvesse texto extra.

### Como foi usado no projeto

A implementacao ficou em `MotorRAG`, `OllamaClient`, `DocumentoVetorial` e
`RespostaRAG`. Foram acrescentadas regras extra para extrair codigos diretamente
do contexto, evitar que o modelo devolva apenas uma palavra repetida do desafio,
comparar textos sem depender de acentos e rejeitar respostas com baixa
similaridade antes de chamar `/unlock`.

## Interacao 6 - Painel visual e mapa de calor

### Prompt

Cria um painel Swing simples para acompanhar o agente durante a execucao. O
painel deve mostrar a grelha da arena, a posicao do robo, o raio de radar,
paredes conhecidas, recursos, cofres, inimigos e um mapa de calor com as casas
mais visitadas.

### Resposta da IA

A IA sugeriu criar um `JPanel` com `Graphics2D`, desenhar a grelha centrada no
robo, usar cores diferentes para cada tipo de objeto e atualizar o painel sempre
que chega uma nova percecao. Tambem sugeriu um resumo no topo com posicao,
energia, numero de paredes conhecidas e casas visitadas.

### Como foi usado no projeto

Foi criado o ficheiro `PainelMapaCalor.java` e integrado no arranque do
`AgenteExplorador`. A resposta foi ajustada para representar cofres abertos ou
em blacklist com cores diferentes e para desenhar inimigos quando existem no
JSON de percecao.

## Interacao 7 - Modo Battle Royale e combate

### Prompt

Adiciona suporte ao modo Battle Royale. O agente deve analisar `outros_robots`,
fugir quando um inimigo mais forte estiver perto, atacar quando tiver vantagem,
aproximar-se de alvos vulneraveis e continuar a valorizar recursos e cofres para
recuperar energia.

### Resposta da IA

A IA sugeriu separar as decisoes de combate da exploracao normal, calcular
distancia e energia relativa dos inimigos, memorizar posicoes anteriores,
verificar linha de visao, decidir entre fuga, perseguicao, ataque ou recolha de
recursos e evitar ataques repetidos quando a acao anterior falhou.

### Como foi usado no projeto

As ideias foram implementadas no `MotorHeuristico`, com chamada a partir do
`AgenteExplorador` quando o modo batalha esta ativo. O codigo final inclui
criterios de sobrevivencia, ataque, perseguicao, fuga, cura tatica e adiamento
de cofres quando existe perigo imediato.

## Interacao 8 - Testes unitarios e correcao de regressao

### Prompt

Cria testes unitarios para validar as partes criticas do projeto: calculo de
similaridade do RAG, extracao de codigos, divisao em chunks, blacklist de cofres,
movimento sem bater em paredes, prioridade de recursos, prioridade de cofres,
linha de visao do radar e deteccao de respostas de cofre aberto ou recusado.

### Resposta da IA

A IA sugeriu testes com objetos DTO criados manualmente, sem depender da Arena
real ou do Ollama. Indicou cenarios pequenos e deterministas para o motor
heuristico, memoria do mapa, motor RAG e metodo que interpreta a resposta do
endpoint `/unlock`.

### Como foi usado no projeto

Foram criados testes em `AgenteExploradorTest`, `MotorHeuristicoTest` e
`MotorRAGTest`. Os testes ajudaram a corrigir decisoes de movimento, evitar
repeticao de movimentos bloqueados, garantir que cofres falhados nao sao
tentados de novo e confirmar que a extracao de codigos funciona em texto livre e
JSON.

## Interacao 9 - Ajustes finais para missao

### Prompt

O robo ainda tem problemas em modo missao: as vezes insiste em movimentos que
nao melhoram a exploracao ou regressa a posicoes ja saturadas. Reve a heuristica
e propoe ajustes para completar a missao de forma mais estavel.

### Resposta da IA

A IA sugeriu penalizar posicoes muito repetidas, reforcar a preferencia por
casas nao percorridas, memorizar tentativas bloqueadas, contornar paredes para
chegar a recursos e escolher fronteiras de exploracao quando nao existe alvo
visivel imediato.

### Como foi usado no projeto

As sugestoes foram aplicadas nas classes `MotorHeuristico` e `MapaMemoria`, com
testes adicionais em `MotorHeuristicoTest`. Estes ajustes correspondem aos
commits finais de correcao de movimento em modo missao.
