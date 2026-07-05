package org.example;

import org.example.api.ArenaClient;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;
import org.example.rag.MotorRAG;
import org.example.rag.RespostaRAG;

public class AgenteExplorador {
    private static final long LOOP_DELAY_MS = 400L;

    private final ArenaClient arenaClient;
    private final MotorHeuristico motorHeuristico;
    private final MapaMemoria mapaMemoria;
    private final MotorRAG motorRAG;
    private final String roomId;
    private final String robotId;

    public AgenteExplorador(String roomId, String robotId) {
        this.arenaClient = new ArenaClient();
        this.motorHeuristico = new MotorHeuristico();
        this.mapaMemoria = new MapaMemoria();
        this.motorRAG = new MotorRAG();
        this.roomId = roomId;
        this.robotId = robotId;
    }

    public void iniciar() {
        registarRobo();
        prepararManualTecnico();
        executarLoopPrincipal();
    }

    private void registarRobo() {
        try {
            System.out.println("A registar robo '" + robotId + "' na sala '" + roomId + "'...");
            System.out.println(arenaClient.register(roomId, robotId));
        } catch (Exception e) {
            System.out.println("Nao foi possivel registar o robo: " + e.getMessage());
        }
    }

    private void prepararManualTecnico() {
        try {
            System.out.println("A descarregar manual tecnico...");
            String manual = arenaClient.downloadManual(roomId);
            motorRAG.prepararManual(manual);
            System.out.println("Manual preparado com " + motorRAG.totalDocumentos() + " chunks.");
        } catch (Exception e) {
            System.out.println("RAG indisponivel por agora: " + e.getMessage());
        }
    }

    private void executarLoopPrincipal() {
        System.out.println("A iniciar ciclo Sense -> Think -> Act.");

        while (!Thread.currentThread().isInterrupted()) {
            try {
                PerceptionResponse percepcao = arenaClient.perceive(roomId, robotId);

                if (!percepcaoValida(percepcao)) {
                    System.out.println("Percecao invalida ou robo sem estado. A terminar.");
                    return;
                }

                if (percepcao.game_over) {
                    System.out.println("Jogo terminado. Vencedor: " + percepcao.vencedor);
                    return;
                }

                if (!percepcao.game_started) {
                    System.out.println("Jogo ainda nao iniciou. A aguardar...");
                    dormir();
                    continue;
                }

                RobotState estado = percepcao.o_meu_estado;
                if (estado.energia <= 0) {
                    System.out.println("Robo eliminado ou sem energia. A terminar.");
                    return;
                }

                mapaMemoria.atualizar(percepcao);
                mostrarResumo(percepcao);

                VaultInfo cofreAtual = mapaMemoria.cofreNaPosicaoAtual(percepcao);
                if (cofreAtual != null && temDesafio(cofreAtual) && !mapaMemoria.cofreNaBlacklist(cofreAtual)) {
                    tentarAbrirCofre(cofreAtual);
                } else {
                    mover(percepcao);
                }

                dormir();
            } catch (Exception e) {
                System.out.println("Falha no ciclo principal: " + e.getMessage());
                dormir();
            }
        }
    }

    private boolean percepcaoValida(PerceptionResponse percepcao) {
        return percepcao != null && percepcao.o_meu_estado != null;
    }

    private boolean temDesafio(VaultInfo cofre) {
        return cofre.terminal_desafio != null && !cofre.terminal_desafio.isBlank();
    }

    private void tentarAbrirCofre(VaultInfo cofre) {
        if (mapaMemoria.cofreNaBlacklist(cofre)) {
            System.out.println("Cofre ja falhado nesta posicao. A ignorar.");
            return;
        }

        try {
            RespostaRAG resposta = motorRAG.responder(cofre.terminal_desafio);
            if (resposta == null || resposta.codigo().isBlank()) {
                System.out.println("Nao foi possivel calcular codigo para o cofre.");
                mapaMemoria.adicionarCofreFalhado(cofre);
                return;
            }

            System.out.println("A tentar abrir cofre com codigo: " + resposta.codigo());
            System.out.println(arenaClient.unlock(
                    roomId,
                    robotId,
                    resposta.codigo(),
                    resposta.chunkUsado(),
                    resposta.respostaBruta()
            ));
        } catch (Exception e) {
            System.out.println("Falha ao abrir cofre: " + e.getMessage());
            mapaMemoria.adicionarCofreFalhado(cofre);
        }
    }

    private void mover(PerceptionResponse percepcao) throws Exception {
        String acao = motorHeuristico.decidirMovimento(percepcao, mapaMemoria);
        if (acao == null) {
            System.out.println("Sem movimento valido neste ciclo.");
            return;
        }

        System.out.println("Acao escolhida: " + acao);
        System.out.println(arenaClient.sendAction(roomId, robotId, acao));
        mapaMemoria.registrarTentativaMovimento(percepcao, acao);
    }

    private void mostrarResumo(PerceptionResponse percepcao) {
        RobotState estado = percepcao.o_meu_estado;
        System.out.println("Posicao=(" + arredondar(estado.x) + "," + arredondar(estado.y) + ")"
                + " Energia=" + estado.energia
                + " Visitas=" + mapaMemoria.visitasNaPosicaoAtual(percepcao));
    }

    private int arredondar(double valor) {
        return (int) Math.round(valor);
    }

    private void dormir() {
        try {
            Thread.sleep(LOOP_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
