package org.example;

import org.example.api.ArenaClient;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;
import org.example.rag.MotorRAG;
import org.example.rag.RespostaRAG;

public class AgenteExplorador {
    private static final long LOOP_DELAY_MS = 650L;
    private static final long LOBBY_DELAY_MS = 1_000L;
    private static final long FLOOD_DELAY_MS = 5_500L;
    private static final double SIMILARIDADE_MINIMA_RAG = 0.18;

    private final ArenaClient arenaClient;
    private final MotorHeuristico motorHeuristico;
    private final MapaMemoria mapaMemoria;
    private final MotorRAG motorRAG;
    private final PainelMapaCalor painelMapaCalor;
    private final String roomId;
    private final String robotId;
    private final boolean modoBatalha;

    public AgenteExplorador(String roomId, String robotId) {
        this(roomId, robotId, false);
    }

    public AgenteExplorador(String roomId, String robotId, boolean modoBatalha) {
        this.arenaClient = new ArenaClient();
        this.motorHeuristico = new MotorHeuristico();
        this.mapaMemoria = new MapaMemoria();
        this.motorRAG = new MotorRAG();
        this.painelMapaCalor = new PainelMapaCalor(mapaMemoria);
        this.roomId = roomId;
        this.robotId = robotId;
        this.modoBatalha = modoBatalha;
    }

    public void iniciar() {
        painelMapaCalor.mostrar();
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
        System.out.println("A iniciar ciclo Sense -> Think -> Act."
                + " Modo: " + (modoBatalha ? "Battle Royale" : "Missao"));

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
                    dormir(LOBBY_DELAY_MS);
                    continue;
                }

                RobotState estado = percepcao.o_meu_estado;
                if (estado.energia <= 0) {
                    System.out.println("Robo eliminado ou sem energia. A terminar.");
                    return;
                }

                mapaMemoria.atualizar(percepcao);
                painelMapaCalor.atualizar(percepcao);
                mostrarResumo(percepcao);

                String acaoCombate = acaoCombatePrioritaria(percepcao);
                VaultInfo cofreAtual = mapaMemoria.cofreNaPosicaoAtual(percepcao);
                if (cofreAtual != null
                        && temDesafio(cofreAtual)
                        && !mapaMemoria.cofreNaBlacklist(cofreAtual)
                        && !deveAdiarCofrePorCombate(percepcao)) {
                    tentarAbrirCofre(percepcao, cofreAtual);
                } else if (acaoCombate != null) {
                    enviarAcao(percepcao, acaoCombate);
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

    private boolean deveAdiarCofrePorCombate(PerceptionResponse percepcao) {
        if (!modoBatalhaAtivo(percepcao)) {
            return false;
        }

        if (motorHeuristico.devePriorizarSobrevivencia(percepcao, mapaMemoria)) {
            System.out.println("Combate: perigo imediato detetado. A adiar abertura do cofre.");
            return true;
        }

        return false;
    }

    private void tentarAbrirCofre(PerceptionResponse percepcao, VaultInfo cofre) {
        if (mapaMemoria.cofreNaBlacklist(cofre)) {
            System.out.println("Cofre excedeu o limite de tentativas. A procurar outro cofre.");
            return;
        }

        try {
            int tentativa = mapaMemoria.tentativasFalhadasCofre(cofre) + 1;
            System.out.println("Desafio do cofre " + cofre.id + ": " + cofre.terminal_desafio);
            RespostaRAG resposta = motorRAG.responder(cofre.terminal_desafio, cofre.id, tentativa);
            if (resposta == null || resposta.codigo().isBlank()) {
                System.out.println("Nao foi possivel calcular codigo para o cofre.");
                falharCofreEFugir(percepcao, cofre);
                return;
            }

            if (!respostaRagConfiavel(resposta)) {
                System.out.println("Resposta RAG com baixa confianca. Cofre colocado na blacklist para evitar penalizacao.");
                falharCofreEFugir(percepcao, cofre);
                return;
            }

            System.out.println("A tentar abrir cofre com codigo: " + resposta.codigo());
            System.out.println("Tentativa " + tentativa
                    + "/1 neste cofre. Chunks usados: " + resposta.chunksUsados()
                    + " Similaridade melhor chunk: " + String.format("%.4f", resposta.similaridade()));
            String respostaUnlock = arenaClient.unlock(
                    roomId,
                    robotId,
                    resposta.codigo(),
                    resposta.chunkUsado(),
                    resposta.respostaBruta()
            );
            System.out.println(respostaUnlock);
            if (!desbloqueioBemSucedido(respostaUnlock)) {
                System.out.println("Codigo recusado pelo cofre.");
                falharCofreEFugir(percepcao, cofre);
            } else {
                mapaMemoria.marcarCofreAberto(cofre);
            }
        } catch (Exception e) {
            System.out.println("Falha ao abrir cofre: " + e.getMessage());
            falharCofreEFugir(percepcao, cofre);
        }
    }

    private void falharCofreEFugir(PerceptionResponse percepcao, VaultInfo cofre) {
        mapaMemoria.adicionarCofreFalhado(cofre);
        try {
            String acaoFuga = motorHeuristico.decidirMovimento(percepcao, mapaMemoria, modoBatalhaAtivo(percepcao));
            if (acaoFuga == null) {
                System.out.println("Sem movimento de fuga valido apos falha no cofre.");
                return;
            }

            System.out.println("A fugir do cofre falhado.");
            enviarAcao(percepcao, acaoFuga);
        } catch (Exception e) {
            System.out.println("Nao foi possivel fugir do cofre falhado neste ciclo: " + e.getMessage());
        }
    }

    private boolean respostaRagConfiavel(RespostaRAG resposta) {
        if (resposta.codigo() == null || resposta.codigo().isBlank()) {
            return false;
        }

        boolean extraidaDiretamenteDoManual = resposta.respostaBruta() != null
                && resposta.respostaBruta().startsWith("Codigo extraido diretamente do manual");
        double limite = extraidaDiretamenteDoManual ? SIMILARIDADE_MINIMA_RAG * 0.65 : SIMILARIDADE_MINIMA_RAG;
        return resposta.similaridade() >= limite;
    }

    static boolean desbloqueioBemSucedido(String respostaUnlock) {
        if (respostaUnlock == null || respostaUnlock.isBlank()) {
            return false;
        }

        String resposta = respostaUnlock.toLowerCase();
        if (resposta.contains("\"success\":false")
                || resposta.contains("\"sucesso\":false")
                || resposta.contains("\"ok\":false")
                || resposta.contains("incorrect")
                || resposta.contains("wrong")
                || resposta.contains("errado")
                || resposta.contains("invalido")
                || resposta.contains("inválido")
                || resposta.contains("falh")
                || resposta.contains("erro")
                || resposta.contains("denied")) {
            return false;
        }

        return resposta.contains("\"success\":true")
                || resposta.contains("\"sucesso\":true")
                || resposta.contains("\"ok\":true")
                || resposta.contains("success")
                || resposta.contains("sucesso")
                || resposta.contains("desbloqueado")
                || resposta.contains("aberto")
                || resposta.contains("unlocked")
                || resposta.contains("opened")
                || resposta.contains("correct")
                || resposta.contains("correto");
    }

    private void mover(PerceptionResponse percepcao) throws Exception {
        String acao = motorHeuristico.decidirMovimento(percepcao, mapaMemoria, modoBatalhaAtivo(percepcao));
        if (acao == null) {
            System.out.println("Sem movimento valido neste ciclo.");
            return;
        }

        enviarAcao(percepcao, acao);
    }

    private String acaoCombatePrioritaria(PerceptionResponse percepcao) {
        if (!modoBatalhaAtivo(percepcao)) {
            return null;
        }

        return motorHeuristico.decidirAcaoBatalha(percepcao, mapaMemoria);
    }

    private void enviarAcao(PerceptionResponse percepcao, String acao) throws Exception {
        System.out.println("Acao escolhida: " + acao);
        String respostaAcao = arenaClient.sendAction(roomId, robotId, acao);
        System.out.println(respostaAcao);
        motorHeuristico.registarResultadoAcao(acao, respostaAcao);
        if (respostaIndicaFlood(respostaAcao)) {
            System.out.println("Flood detetado pela Arena. A aguardar antes de nova acao.");
            dormir(FLOOD_DELAY_MS);
            return;
        }

        if (acaoEhMovimento(acao)) {
            mapaMemoria.registrarTentativaMovimento(percepcao, acao);
        }
    }

    private boolean respostaIndicaFlood(String respostaAcao) {
        if (respostaAcao == null || respostaAcao.isBlank()) {
            return false;
        }

        String resposta = respostaAcao.toLowerCase();
        return resposta.contains("flood")
                || resposta.contains("bloqueio ativo")
                || resposta.contains("aguarde");
    }

    private boolean acaoEhMovimento(String acao) {
        return "MOVER_NORTE".equals(acao)
                || "MOVER_SUL".equals(acao)
                || "MOVER_ESTE".equals(acao)
                || "MOVER_OESTE".equals(acao);
    }

    private boolean modoBatalhaAtivo(PerceptionResponse percepcao) {
        if (modoBatalha) {
            return true;
        }

        if (percepcao == null || percepcao.tipo_jogo == null) {
            return false;
        }

        String tipoJogo = percepcao.tipo_jogo.toLowerCase();
        return tipoJogo.contains("battle")
                || tipoJogo.contains("batalha")
                || tipoJogo.contains("royale");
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
        dormir(LOOP_DELAY_MS);
    }

    private void dormir(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
