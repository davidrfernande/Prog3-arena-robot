package org.example;

import org.example.api.ArenaClient;
import org.example.dto.PerceptionResponse;

public class Main {
    public static void main(String[] args) {
        ArenaClient arenaClient = new ArenaClient();

        String roomId = "ACA9F0";
        String robotId = "grupo_teste_001";

        try {
            System.out.println("Registo:");
            System.out.println(arenaClient.register(roomId, robotId));

            System.out.println("\nPercecao:");
            PerceptionResponse perception = arenaClient.perceive(roomId, robotId);
            printPerception(perception);

            System.out.println("\nAcao:");
            System.out.println(arenaClient.sendAction(roomId, robotId, "MOVER_NORTE"));

            Thread.sleep(400);

            System.out.println("\nPercecao depois do movimento:");
            PerceptionResponse perceptionAfterMove = arenaClient.perceive(roomId, robotId);
            printPerception(perceptionAfterMove);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Mostra apenas os campos mais importantes da percecao.
    private static void printPerception(PerceptionResponse perception) {
        System.out.println("Jogo iniciado: " + perception.game_started);
        System.out.println("Jogo terminado: " + perception.game_over);
        System.out.println("Energia: " + perception.o_meu_estado.energia);
        System.out.println("Posicao: x=" + perception.o_meu_estado.x + ", y=" + perception.o_meu_estado.y);
        System.out.println("Paredes/objetos fixos visiveis: " + perception.objetos_fixos.size());
        System.out.println("Recursos visiveis: " + perception.recursos_no_mundo.size());
        System.out.println("Cofres visiveis: " + perception.cofres_no_mundo.size());
        System.out.println("Outros robots visiveis: " + perception.outros_robots.size());
    }
}
