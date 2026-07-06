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
    private static final int VANTAGEM_ENERGIA_INIMIGO = 20;
    private static final int VANTAGEM_ENERGIA_PROPRIA = 25;
    private static final int MARGEM_ATAQUE_SEGURO = 10;
    private static final String ACAO_ATACAR = "ATACAR";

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
        RobotState inimigo = inimigoMaisProximo(percepcao, atual);
        if (inimigo == null) {
            return null;
        }

        Coordenada posicaoInimigo = Coordenada.de(inimigo.x, inimigo.y);
        int distancia = atual.distanciaA(posicaoInimigo);
        int minhaEnergia = percepcao.o_meu_estado.energia;

        if (distancia <= DISTANCIA_INIMIGO_PERIGOSO
                && deveFugir(minhaEnergia, inimigo.energia)) {
            System.out.println("Combate: inimigo mais forte a distancia "
                    + distancia
                    + ". A fugir.");
            return movimentoQueMaximizaDistancia(memoria, atual, posicaoInimigo);
        }

        if (distancia <= DISTANCIA_ATAQUE
                && inimigo.energia <= minhaEnergia + MARGEM_ATAQUE_SEGURO) {
            System.out.println("Combate: inimigo em alcance curto a distancia "
                    + distancia
                    + ". A atacar.");
            return ACAO_ATACAR;
        }

        if (distancia <= DISTANCIA_INIMIGO_ATACAVEL
                && minhaEnergia + MARGEM_ATAQUE_SEGURO >= inimigo.energia) {
            System.out.println("Combate: inimigo favoravel a distancia "
                    + distancia
                    + ". A aproximar para atacar.");
            return movimentoQueMinimizaDistancia(memoria, atual, posicaoInimigo);
        }

        return null;
    }

    private boolean deveFugir(int minhaEnergia, int energiaInimigo) {
        return energiaInimigo > minhaEnergia + VANTAGEM_ENERGIA_INIMIGO
                || (minhaEnergia <= ENERGIA_CRITICA_BATALHA && energiaInimigo >= minhaEnergia);
    }

    private RobotState inimigoMaisProximo(PerceptionResponse percepcao, Coordenada atual) {
        if (percepcao.outros_robots == null || percepcao.outros_robots.isEmpty()) {
            return null;
        }

        return percepcao.outros_robots.values().stream()
                .filter(inimigo -> inimigo != null)
                .min(Comparator.comparingInt(inimigo -> atual.distanciaA(Coordenada.de(inimigo.x, inimigo.y))))
                .orElse(null);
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
