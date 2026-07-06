package org.example;

import org.example.dto.ArenaObject;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public class MotorHeuristico {
    private static final int ENERGIA_MAXIMA = 250;
    private static final int ENERGIA_RECUPERADA_POR_RECURSO = 50;
    private static final int LIMITE_BATERIA_RECOLHER_RECURSO = 155;
    private static final int DISTANCIA_RECURSO_OPORTUNISTA = 4;
    private static final int DISTANCIA_INIMIGO_PERIGOSO = 3;
    private static final int DISTANCIA_INIMIGO_ATACAVEL = 4;
    private static final int DISTANCIA_ATAQUE = 2;
    private static final int ENERGIA_CRITICA_BATALHA = 45;
    private static final int ENERGIA_SOBREVIVENCIA_FINAL = 90;
    private static final int DISTANCIA_RECURSO_FUGA = 7;
    private static final int VANTAGEM_ENERGIA_INIMIGO = 20;
    private static final int VANTAGEM_ENERGIA_PROPRIA = 25;
    private static final int MARGEM_ATAQUE_SEGURO = 10;
    private static final String ACAO_ATACAR = "ATACAR";

    private final Map<String, Coordenada> posicoesAnterioresInimigos = new HashMap<>();
    private int ataquesFalhadosConsecutivos;

    private static final List<Movimento> MOVIMENTOS = List.of(
            new Movimento("MOVER_NORTE", 0, -1),
            new Movimento("MOVER_SUL", 0, 1),
            new Movimento("MOVER_ESTE", 1, 0),
            new Movimento("MOVER_OESTE", -1, 0)
    );

    public String decidirMovimento(PerceptionResponse percepcao, MapaMemoria memoria) {
        return decidirMovimento(percepcao, memoria, false);
    }

    public String decidirMovimento(PerceptionResponse percepcao, MapaMemoria memoria, boolean modoBatalha) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return null;
        }

        RobotState estado = percepcao.o_meu_estado;
        int xAtual = (int) Math.round(estado.x);
        int yAtual = (int) Math.round(estado.y);
        Coordenada atual = new Coordenada(xAtual, yAtual);

        if (modoBatalha) {
            String movimentoBatalha = decidirAcaoBatalha(percepcao, memoria);
            if (movimentoBatalha != null) {
                return movimentoBatalha;
            }
        }

        String movimentoDireto = movimentoDiretoParaAlvo(percepcao, memoria, atual);
        if (movimentoDireto != null) {
            return movimentoDireto;
        }

        List<CandidatoMovimento> candidatos = new ArrayList<>();
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destino = new Coordenada(xAtual + movimento.dx, yAtual + movimento.dy);
            if (!memoria.existeParedeEm(destino.getX(), destino.getY())) {
                candidatos.add(new CandidatoMovimento(
                        movimento,
                        pontuarMovimento(percepcao, memoria, atual, destino, movimento.acao)
                ));
            }
        }

        return candidatos.stream()
                .max(Comparator.comparingInt(CandidatoMovimento::pontuacao))
                .map(candidato -> candidato.movimento.acao)
                .orElse(null);
    }

    public String decidirAcaoBatalha(PerceptionResponse percepcao, MapaMemoria memoria) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return null;
        }

        Coordenada atual = Coordenada.de(percepcao.o_meu_estado.x, percepcao.o_meu_estado.y);
        InimigoDetectado inimigo = inimigoMaisProximo(percepcao, memoria, atual);
        if (inimigo == null) {
            memorizarInimigos(percepcao);
            return null;
        }

        int distancia = atual.distanciaA(inimigo.posicaoAtual);
        int minhaEnergia = percepcao.o_meu_estado.energia;

        if (distancia <= DISTANCIA_INIMIGO_PERIGOSO
                && deveFugir(minhaEnergia, inimigo.estado.energia)) {
            System.out.println("Combate: inimigo mais forte a distancia "
                    + distancia
                    + ". A fugir.");
            String acao = movimentoDeFuga(percepcao, memoria, atual, inimigo);
            memorizarInimigos(percepcao);
            return acao;
        }

        if (modoSobrevivencia(percepcao, minhaEnergia, inimigo.estado.energia, distancia)) {
            System.out.println("Combate: modo sobrevivencia ativo. A evitar confronto.");
            String acao = movimentoDeFuga(percepcao, memoria, atual, inimigo);
            memorizarInimigos(percepcao);
            return acao;
        }

        if (distancia <= DISTANCIA_ATAQUE
                && ataquesFalhadosConsecutivos == 0
                && inimigo.estado.energia <= minhaEnergia + MARGEM_ATAQUE_SEGURO
                && temRotaDeFuga(memoria, atual)) {
            System.out.println("Combate: inimigo em alcance curto a distancia "
                    + distancia
                    + ". A atacar.");
            memorizarInimigos(percepcao);
            return ACAO_ATACAR;
        }

        if (distancia <= DISTANCIA_INIMIGO_ATACAVEL
                && minhaEnergia + MARGEM_ATAQUE_SEGURO >= inimigo.estado.energia) {
            System.out.println("Combate: inimigo favoravel a distancia "
                    + distancia
                    + ". A aproximar para atacar.");
            String acao = movimentoDeAproximacaoSegura(memoria, atual, inimigo);
            memorizarInimigos(percepcao);
            return acao;
        }

        memorizarInimigos(percepcao);
        return null;
    }

    public void registarResultadoAcao(String acao, String resposta) {
        if (!ACAO_ATACAR.equals(acao)) {
            return;
        }

        if (respostaIndicaFalhaAtaque(resposta)) {
            ataquesFalhadosConsecutivos++;
            System.out.println("Combate: ataque falhou. Vou aproximar antes de atacar novamente.");
            return;
        }

        ataquesFalhadosConsecutivos = 0;
    }

    private boolean deveFugir(int minhaEnergia, int energiaInimigo) {
        return energiaInimigo > minhaEnergia + VANTAGEM_ENERGIA_INIMIGO
                || (minhaEnergia <= ENERGIA_CRITICA_BATALHA && energiaInimigo >= minhaEnergia);
    }

    private boolean modoSobrevivencia(
            PerceptionResponse percepcao,
            int minhaEnergia,
            int energiaInimigo,
            int distancia
    ) {
        boolean fimDeJogo = percepcao.outros_robots != null && percepcao.outros_robots.size() <= 2;
        return fimDeJogo
                && minhaEnergia <= ENERGIA_SOBREVIVENCIA_FINAL
                && energiaInimigo >= minhaEnergia - MARGEM_ATAQUE_SEGURO
                && distancia <= DISTANCIA_INIMIGO_ATACAVEL;
    }

    private InimigoDetectado inimigoMaisProximo(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        if (percepcao.outros_robots == null || percepcao.outros_robots.isEmpty()) {
            return null;
        }

        return percepcao.outros_robots.entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .map(entry -> criarInimigoDetectado(entry.getKey(), entry.getValue()))
                .filter(inimigo -> memoria.alvoVisivel(atual, inimigo.posicaoAtual))
                .min(Comparator.comparingInt(inimigo -> atual.distanciaA(inimigo.posicaoAtual)))
                .orElse(null);
    }

    private InimigoDetectado criarInimigoDetectado(String id, RobotState estado) {
        Coordenada posicaoAtual = Coordenada.de(estado.x, estado.y);
        Coordenada posicaoAnterior = posicoesAnterioresInimigos.get(id);
        Coordenada posicaoPrevista = posicaoAtual;
        if (posicaoAnterior != null) {
            int dx = posicaoAtual.getX() - posicaoAnterior.getX();
            int dy = posicaoAtual.getY() - posicaoAnterior.getY();
            posicaoPrevista = new Coordenada(posicaoAtual.getX() + dx, posicaoAtual.getY() + dy);
        }

        return new InimigoDetectado(estado, posicaoAtual, posicaoPrevista);
    }

    private void memorizarInimigos(PerceptionResponse percepcao) {
        posicoesAnterioresInimigos.clear();
        if (percepcao.outros_robots == null) {
            return;
        }

        for (Map.Entry<String, RobotState> entry : percepcao.outros_robots.entrySet()) {
            RobotState inimigo = entry.getValue();
            if (inimigo != null) {
                posicoesAnterioresInimigos.put(entry.getKey(), Coordenada.de(inimigo.x, inimigo.y));
            }
        }
    }

    private String movimentoQueMaximizaDistancia(
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada posicaoInimigo
    ) {
        return movimentosValidos(memoria, atual).stream()
                .max(Comparator
                        .comparingInt((Movimento movimento) ->
                                calcularDestino(atual, movimento.acao).distanciaA(posicaoInimigo))
                        .thenComparingInt(movimento ->
                                -memoria.visitasEm(calcularDestino(atual, movimento.acao))))
                .map(movimento -> movimento.acao)
                .orElse(null);
    }

    private String movimentoDeFuga(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            InimigoDetectado inimigo
    ) {
        return movimentosValidos(memoria, atual).stream()
                .max(Comparator.comparingInt(movimento ->
                        pontuarFuga(percepcao, memoria, atual, calcularDestino(atual, movimento.acao), movimento.acao, inimigo)))
                .map(movimento -> movimento.acao)
                .orElseGet(() -> movimentoQueMaximizaDistancia(memoria, atual, inimigo.posicaoAtual));
    }

    private int pontuarFuga(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino,
            String acao,
            InimigoDetectado inimigo
    ) {
        int pontuacao = 0;
        int distanciaAtual = atual.distanciaA(inimigo.posicaoAtual);
        int distanciaDestino = destino.distanciaA(inimigo.posicaoAtual);
        int distanciaPrevista = destino.distanciaA(inimigo.posicaoPrevista);

        pontuacao += distanciaDestino * 45;
        pontuacao += distanciaPrevista * 25;
        pontuacao += Math.max(0, distanciaDestino - distanciaAtual) * 40;
        pontuacao += saidasLivres(memoria, destino) * 35;
        pontuacao -= paredesAdjacentes(memoria, destino) * 28;
        pontuacao -= memoria.visitasEm(destino) * 10;

        if (memoria.visitadaRecentemente(destino)) {
            pontuacao -= 30;
        }
        if (movimentoInverso(acao, memoria.ultimaAcao())) {
            pontuacao -= 12;
        }
        if (distanciaDestino <= DISTANCIA_ATAQUE) {
            pontuacao -= 85;
        }
        if (distanciaPrevista <= DISTANCIA_ATAQUE) {
            pontuacao -= 70;
        }

        ArenaObject recurso = encontrarRecursoMaisProximo(percepcao, memoria, atual);
        if (recurso != null && deveFugirParaRecurso(percepcao, atual, recurso)) {
            Coordenada coordenadaRecurso = Coordenada.de(recurso.x, recurso.y);
            int distanciaRecursoAtual = atual.distanciaA(coordenadaRecurso);
            int distanciaRecursoDestino = destino.distanciaA(coordenadaRecurso);
            pontuacao += Math.max(-2, distanciaRecursoAtual - distanciaRecursoDestino) * 45;
            if (distanciaRecursoDestino == 0) {
                pontuacao += 130;
            }
        }

        return pontuacao;
    }

    private String movimentoQueMinimizaDistancia(
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada posicaoInimigo
    ) {
        return movimentosValidos(memoria, atual).stream()
                .min(Comparator
                        .comparingInt((Movimento movimento) ->
                                calcularDestino(atual, movimento.acao).distanciaA(posicaoInimigo))
                        .thenComparingInt(movimento ->
                                memoria.visitasEm(calcularDestino(atual, movimento.acao))))
                .map(movimento -> movimento.acao)
                .orElse(null);
    }

    private String movimentoDeAproximacaoSegura(
            MapaMemoria memoria,
            Coordenada atual,
            InimigoDetectado inimigo
    ) {
        return movimentosValidos(memoria, atual).stream()
                .filter(movimento -> {
                    Coordenada destino = calcularDestino(atual, movimento.acao);
                    return destino.distanciaA(inimigo.posicaoPrevista) > 0
                            && saidasLivres(memoria, destino) >= 2;
                })
                .min(Comparator
                        .comparingInt((Movimento movimento) ->
                                calcularDestino(atual, movimento.acao).distanciaA(inimigo.posicaoAtual))
                        .thenComparingInt(movimento ->
                                memoria.visitasEm(calcularDestino(atual, movimento.acao))))
                .map(movimento -> movimento.acao)
                .orElseGet(() -> movimentoQueMinimizaDistancia(memoria, atual, inimigo.posicaoAtual));
    }

    private boolean temRotaDeFuga(MapaMemoria memoria, Coordenada atual) {
        return saidasLivres(memoria, atual) >= 2;
    }

    private int saidasLivres(MapaMemoria memoria, Coordenada coordenada) {
        int saidas = 0;
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destino = calcularDestino(coordenada, movimento.acao);
            if (!memoria.existeParedeEm(destino.getX(), destino.getY())) {
                saidas++;
            }
        }
        return saidas;
    }

    private int paredesAdjacentes(MapaMemoria memoria, Coordenada coordenada) {
        return MOVIMENTOS.size() - saidasLivres(memoria, coordenada);
    }

    private boolean deveFugirParaRecurso(
            PerceptionResponse percepcao,
            Coordenada atual,
            ArenaObject recurso
    ) {
        int energia = percepcao.o_meu_estado.energia;
        return energia <= LIMITE_BATERIA_RECOLHER_RECURSO
                && atual.distanciaA(Coordenada.de(recurso.x, recurso.y)) <= DISTANCIA_RECURSO_FUGA
                && podeRecolherRecursoSemDesperdicio(energia);
    }

    private boolean respostaIndicaFalhaAtaque(String resposta) {
        if (resposta == null || resposta.isBlank()) {
            return false;
        }

        String normalizada = resposta.toLowerCase();
        return normalizada.contains("\"success\":false")
                || normalizada.contains("\"ok\":false")
                || normalizada.contains("out of range")
                || normalizada.contains("fora de alcance")
                || normalizada.contains("falhou")
                || normalizada.contains("failed")
                || normalizada.contains("invalid")
                || normalizada.contains("invalido")
                || normalizada.contains("inválido");
    }

    private List<Movimento> movimentosValidos(MapaMemoria memoria, Coordenada atual) {
        List<Movimento> movimentosValidos = new ArrayList<>();
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destino = calcularDestino(atual, movimento.acao);
            if (!memoria.existeParedeEm(destino.getX(), destino.getY())) {
                movimentosValidos.add(movimento);
            }
        }

        return movimentosValidos;
    }

    private String movimentoDiretoParaAlvo(PerceptionResponse percepcao, MapaMemoria memoria, Coordenada atual) {
        Coordenada alvo = escolherAlvoVisivel(percepcao, memoria, atual);
        if (alvo == null || alvo.equals(atual)) {
            return null;
        }

        String acao = primeiroPassoPara(percepcao, memoria, atual, alvo);
        if (deveEvitarMovimentoDireto(memoria, atual, alvo, acao)) {
            return null;
        }

        return acao;
    }

    private Coordenada escolherAlvoVisivel(PerceptionResponse percepcao, MapaMemoria memoria, Coordenada atual) {
        VaultInfo cofre = encontrarCofreMaisProximo(percepcao, memoria, atual);
        if (cofre != null) {
            return Coordenada.de(cofre.x, cofre.y);
        }

        return null;
    }

    private boolean deveRecolherRecurso(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            ArenaObject recurso
    ) {
        if (recurso == null) {
            return false;
        }

        int energia = percepcao.o_meu_estado.energia;
        if (!podeRecolherRecursoSemDesperdicio(energia)) {
            return false;
        }

        int distancia = atual.distanciaA(Coordenada.de(recurso.x, recurso.y));
        return energia <= LIMITE_BATERIA_RECOLHER_RECURSO
                || (energia < 195 && distancia <= DISTANCIA_RECURSO_OPORTUNISTA);
    }

    private String primeiroPassoPara(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada origem,
            Coordenada alvo
    ) {
        Set<Coordenada> bloqueadas = coordenadasBloqueadas(percepcao, memoria);
        Queue<Coordenada> fronteira = new ArrayDeque<>();
        Set<Coordenada> visitadas = new HashSet<>();
        Map<Coordenada, Coordenada> anterior = new HashMap<>();
        Map<Coordenada, String> acaoAnterior = new HashMap<>();

        fronteira.add(origem);
        visitadas.add(origem);

        while (!fronteira.isEmpty()) {
            Coordenada atual = fronteira.poll();
            if (atual.equals(alvo)) {
                return reconstruirPrimeiraAcao(origem, alvo, anterior, acaoAnterior);
            }

            for (Movimento movimento : MOVIMENTOS) {
                Coordenada proxima = new Coordenada(
                        atual.getX() + movimento.dx,
                        atual.getY() + movimento.dy
                );

                if (visitadas.contains(proxima) || bloqueadas.contains(proxima)) {
                    continue;
                }

                if (foraDaAreaVisivel(percepcao, proxima, origem, alvo)) {
                    continue;
                }

                visitadas.add(proxima);
                anterior.put(proxima, atual);
                acaoAnterior.put(proxima, movimento.acao);
                fronteira.add(proxima);
            }
        }

        return null;
    }

    private String reconstruirPrimeiraAcao(
            Coordenada origem,
            Coordenada alvo,
            Map<Coordenada, Coordenada> anterior,
            Map<Coordenada, String> acaoAnterior
    ) {
        Coordenada passo = alvo;
        Coordenada anteriorPasso = anterior.get(passo);

        while (anteriorPasso != null && !anteriorPasso.equals(origem)) {
            passo = anteriorPasso;
            anteriorPasso = anterior.get(passo);
        }

        return acaoAnterior.get(passo);
    }

    private Set<Coordenada> coordenadasBloqueadas(PerceptionResponse percepcao, MapaMemoria memoria) {
        Set<Coordenada> bloqueadas = new HashSet<>();
        for (ArenaObject objeto : listaSegura(percepcao.objetos_fixos)) {
            bloqueadas.add(Coordenada.de(objeto.x, objeto.y));
        }

        for (VaultInfo cofre : listaSegura(percepcao.cofres_no_mundo)) {
            Coordenada coordenada = Coordenada.de(cofre.x, cofre.y);
            if (memoria.cofreResolvido(coordenada)) {
                bloqueadas.add(coordenada);
            }
        }

        return bloqueadas;
    }

    private boolean foraDaAreaVisivel(
            PerceptionResponse percepcao,
            Coordenada coordenada,
            Coordenada origem,
            Coordenada alvo
    ) {
        Limites limites = calcularLimites(percepcao, origem, alvo);
        return coordenada.getX() < limites.minX
                || coordenada.getX() > limites.maxX
                || coordenada.getY() < limites.minY
                || coordenada.getY() > limites.maxY;
    }

    private Limites calcularLimites(PerceptionResponse percepcao, Coordenada origem, Coordenada alvo) {
        int minX = Math.min(origem.getX(), alvo.getX()) - 2;
        int maxX = Math.max(origem.getX(), alvo.getX()) + 2;
        int minY = Math.min(origem.getY(), alvo.getY()) - 2;
        int maxY = Math.max(origem.getY(), alvo.getY()) + 2;

        for (ArenaObject objeto : listaSegura(percepcao.objetos_fixos)) {
            Coordenada coordenada = Coordenada.de(objeto.x, objeto.y);
            minX = Math.min(minX, coordenada.getX() - 1);
            maxX = Math.max(maxX, coordenada.getX() + 1);
            minY = Math.min(minY, coordenada.getY() - 1);
            maxY = Math.max(maxY, coordenada.getY() + 1);
        }

        return new Limites(minX, maxX, minY, maxY);
    }

    private int pontuarMovimento(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino,
            String acao
    ) {
        int pontuacao = 0;
        int visitasDestino = memoria.visitasEm(destino);

        pontuacao += Math.max(0, 30 - visitasDestino * 10);

        if (visitasDestino == 0) {
            pontuacao += 25;
        }

        if (memoria.visitadaRecentemente(destino)) {
            pontuacao -= 45;
        }

        pontuacao -= memoria.repeticoesRecentes(acao) * 12;
        if (acao.equals(memoria.ultimaAcao())) {
            pontuacao -= 25;
        }
        if (movimentoInverso(acao, memoria.ultimaAcao())) {
            pontuacao -= 55;
        }

        pontuacao += pontuarAfastamentoCofreAberto(percepcao, memoria, atual, destino);
        pontuacao += pontuarAfastamentoCofreFalhado(memoria, atual, destino);
        pontuacao += pontuarRecursos(percepcao, memoria, atual, destino);
        pontuacao += pontuarCofres(percepcao, memoria, atual, destino);

        return pontuacao;
    }

    private boolean deveEvitarMovimentoDireto(
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada alvo,
            String acao
    ) {
        if (acao == null) {
            return false;
        }

        Coordenada destino = calcularDestino(atual, acao);
        if (destino.equals(alvo)) {
            return false;
        }

        return memoria.visitadaRecentemente(destino)
                || movimentoInverso(acao, memoria.ultimaAcao());
    }

    private int pontuarAfastamentoCofreAberto(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino
    ) {
        VaultInfo cofreAbertoMaisProximo = listaSegura(percepcao.cofres_no_mundo).stream()
                .filter(cofre -> memoria.cofreAberto(Coordenada.de(cofre.x, cofre.y)))
                .filter(cofre -> memoria.alvoVisivel(atual, Coordenada.de(cofre.x, cofre.y)))
                .min(Comparator.comparingInt(cofre ->
                        atual.distanciaA(Coordenada.de(cofre.x, cofre.y))))
                .orElse(null);

        if (cofreAbertoMaisProximo == null) {
            return 0;
        }

        Coordenada cofre = Coordenada.de(cofreAbertoMaisProximo.x, cofreAbertoMaisProximo.y);
        if (atual.distanciaA(cofre) > 1) {
            return 0;
        }

        int distanciaAtual = atual.distanciaA(cofre);
        int distanciaDestino = destino.distanciaA(cofre);
        if (distanciaDestino > distanciaAtual) {
            return 100;
        }

        if (distanciaDestino < distanciaAtual) {
            return -120;
        }

        return -35;
    }

    private int pontuarAfastamentoCofreFalhado(MapaMemoria memoria, Coordenada atual, Coordenada destino) {
        Coordenada cofreFalhado = memoria.cofreFalhadoMaisProximo(atual);
        if (cofreFalhado == null || atual.distanciaA(cofreFalhado) > 2) {
            return 0;
        }

        int distanciaAtual = atual.distanciaA(cofreFalhado);
        int distanciaDestino = destino.distanciaA(cofreFalhado);

        if (distanciaDestino > distanciaAtual) {
            return distanciaAtual == 0 ? 180 : 60;
        }

        if (distanciaDestino < distanciaAtual) {
            return -90;
        }

        return -20;
    }

    private int pontuarRecursos(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino
    ) {
        ArenaObject recursoMaisProximo = encontrarRecursoMaisProximo(percepcao, memoria, atual);
        if (!deveRecolherRecurso(percepcao, memoria, atual, recursoMaisProximo)) {
            return 0;
        }

        if (recursoMaisProximo == null) {
            return 0;
        }

        Coordenada recurso = Coordenada.de(recursoMaisProximo.x, recursoMaisProximo.y);
        int distanciaAtual = atual.distanciaA(recurso);
        int distanciaDestino = destino.distanciaA(recurso);

        if (distanciaDestino == 0) {
            return 18;
        }

        if (distanciaDestino < distanciaAtual) {
            return Math.max(4, 16 - distanciaDestino * 4);
        }

        return 0;
    }

    private int pontuarCofres(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino
    ) {
        VaultInfo cofreMaisProximo = encontrarCofreMaisProximo(percepcao, memoria, atual);
        if (cofreMaisProximo == null) {
            return 0;
        }

        Coordenada cofre = Coordenada.de(cofreMaisProximo.x, cofreMaisProximo.y);
        int distanciaAtual = atual.distanciaA(cofre);
        int distanciaDestino = destino.distanciaA(cofre);

        if (distanciaDestino == 0) {
            return 130;
        }

        if (distanciaDestino < distanciaAtual) {
            return Math.max(20, 75 - distanciaDestino * 6);
        }

        return 0;
    }

    private boolean podeRecolherRecursoSemDesperdicio(int energia) {
        return energia + ENERGIA_RECUPERADA_POR_RECURSO <= ENERGIA_MAXIMA;
    }

    private boolean movimentoInverso(String acao, String ultimaAcao) {
        if (ultimaAcao == null) {
            return false;
        }

        return ("MOVER_NORTE".equals(acao) && "MOVER_SUL".equals(ultimaAcao))
                || ("MOVER_SUL".equals(acao) && "MOVER_NORTE".equals(ultimaAcao))
                || ("MOVER_ESTE".equals(acao) && "MOVER_OESTE".equals(ultimaAcao))
                || ("MOVER_OESTE".equals(acao) && "MOVER_ESTE".equals(ultimaAcao));
    }

    private Coordenada calcularDestino(Coordenada origem, String acao) {
        switch (acao) {
            case "MOVER_NORTE":
                return new Coordenada(origem.getX(), origem.getY() - 1);
            case "MOVER_SUL":
                return new Coordenada(origem.getX(), origem.getY() + 1);
            case "MOVER_ESTE":
                return new Coordenada(origem.getX() + 1, origem.getY());
            case "MOVER_OESTE":
                return new Coordenada(origem.getX() - 1, origem.getY());
            default:
                return origem;
        }
    }

    private ArenaObject encontrarRecursoMaisProximo(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        return listaSegura(percepcao.recursos_no_mundo).stream()
                .filter(recurso -> memoria.alvoVisivel(atual, Coordenada.de(recurso.x, recurso.y)))
                .min(Comparator.comparingInt(recurso -> atual.distanciaA(Coordenada.de(recurso.x, recurso.y))))
                .orElse(null);
    }

    private VaultInfo encontrarCofreMaisProximo(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        return listaSegura(percepcao.cofres_no_mundo).stream()
                .filter(cofre -> !memoria.cofreResolvido(Coordenada.de(cofre.x, cofre.y)))
                .filter(cofre -> memoria.alvoVisivel(atual, Coordenada.de(cofre.x, cofre.y)))
                .min(Comparator.comparingInt(cofre -> atual.distanciaA(Coordenada.de(cofre.x, cofre.y))))
                .orElse(null);
    }

    private <T> List<T> listaSegura(List<T> lista) {
        return lista == null ? List.of() : lista;
    }

    private static class Movimento {
        private final String acao;
        private final int dx;
        private final int dy;

        private Movimento(String acao, int dx, int dy) {
            this.acao = acao;
            this.dx = dx;
            this.dy = dy;
        }
    }

    private static class CandidatoMovimento {
        private final Movimento movimento;
        private final int pontuacao;

        private CandidatoMovimento(Movimento movimento, int pontuacao) {
            this.movimento = movimento;
            this.pontuacao = pontuacao;
        }

        private int pontuacao() {
            return pontuacao;
        }
    }

    private static class InimigoDetectado {
        private final RobotState estado;
        private final Coordenada posicaoAtual;
        private final Coordenada posicaoPrevista;

        private InimigoDetectado(
                RobotState estado,
                Coordenada posicaoAtual,
                Coordenada posicaoPrevista
        ) {
            this.estado = estado;
            this.posicaoAtual = posicaoAtual;
            this.posicaoPrevista = posicaoPrevista;
        }
    }

    private static class Limites {
        private final int minX;
        private final int maxX;
        private final int minY;
        private final int maxY;

        private Limites(int minX, int maxX, int minY, int maxY) {
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
        }
    }
}
