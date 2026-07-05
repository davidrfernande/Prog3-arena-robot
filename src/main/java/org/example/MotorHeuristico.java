package org.example;

import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class MotorHeuristico {
    private static final List<Movimento> MOVIMENTOS = List.of(
            new Movimento("MOVER_NORTE", 0, 1),
            new Movimento("MOVER_SUL", 0, -1),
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

        List<Movimento> movimentosValidos = new ArrayList<>();
        for (Movimento movimento : MOVIMENTOS) {
            int destinoX = xAtual + movimento.dx;
            int destinoY = yAtual + movimento.dy;
            if (!memoria.existeParedeEm(destinoX, destinoY)) {
                movimentosValidos.add(movimento);
            }
        }

        return movimentosValidos.stream()
                .min(Comparator.comparingInt(movimento ->
                        memoria.visitasEm(xAtual + movimento.dx, yAtual + movimento.dy)))
                .map(movimento -> movimento.acao)
                .orElse(null);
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
}
