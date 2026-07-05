package org.example;

import org.example.dto.ArenaObject;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class MotorHeuristico {
    private static final int LIMITE_BATERIA_BAIXA = 35;

    private static final List<Movimento> MOVIMENTOS = List.of(
            new Movimento("MOVER_NORTE", 0, -1),
            new Movimento("MOVER_SUL", 0, 1),
            new Movimento("MOVER_ESTE", 1, 0),
            new Movimento("MOVER_OESTE", -1, 0)
    );

    public String decidirMovimento(PerceptionResponse percepcao, MapaMemoria memoria) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return null;
        }

        RobotState estado = percepcao.o_meu_estado;
        int xAtual = (int) Math.round(estado.x);
        int yAtual = (int) Math.round(estado.y);
        Coordenada atual = new Coordenada(xAtual, yAtual);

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

        pontuacao += pontuarRecursos(percepcao, atual, destino);
        pontuacao += pontuarCofres(percepcao, memoria, atual, destino);

        return pontuacao;
    }

    private int pontuarRecursos(PerceptionResponse percepcao, Coordenada atual, Coordenada destino) {
        if (!bateriaBaixa(percepcao)) {
            return 0;
        }

        ArenaObject recursoMaisProximo = encontrarRecursoMaisProximo(percepcao, atual);
        if (recursoMaisProximo == null) {
            return 0;
        }

        Coordenada recurso = Coordenada.de(recursoMaisProximo.x, recursoMaisProximo.y);
        int distanciaAtual = atual.distanciaA(recurso);
        int distanciaDestino = destino.distanciaA(recurso);

        if (distanciaDestino == 0) {
            return 160;
        }

        if (distanciaDestino < distanciaAtual) {
            return 100 - distanciaDestino * 8;
        }

        return -20;
    }

    private int pontuarCofres(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino
    ) {
        if (bateriaBaixa(percepcao)) {
            return 0;
        }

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

    private boolean bateriaBaixa(PerceptionResponse percepcao) {
        return percepcao.o_meu_estado.energia <= LIMITE_BATERIA_BAIXA;
    }

    private ArenaObject encontrarRecursoMaisProximo(PerceptionResponse percepcao, Coordenada atual) {
        return listaSegura(percepcao.recursos_no_mundo).stream()
                .min(Comparator.comparingInt(recurso ->
                        atual.distanciaA(Coordenada.de(recurso.x, recurso.y))))
                .orElse(null);
    }

    private VaultInfo encontrarCofreMaisProximo(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        return listaSegura(percepcao.cofres_no_mundo).stream()
                .filter(cofre -> !memoria.cofreNaBlacklist(Coordenada.de(cofre.x, cofre.y)))
                .min(Comparator.comparingInt(cofre ->
                        atual.distanciaA(Coordenada.de(cofre.x, cofre.y))))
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
}
