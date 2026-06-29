package org.example;

import org.example.api.ArenaClient;

public class Main {
    public static void main(String[] args) {
        ArenaClient arenaClient = new ArenaClient();

        String roomId = "ACA9F0";
        String robotId = "grupo_teste_001";

        try {
            System.out.println("Registo:");
            System.out.println(arenaClient.register(roomId, robotId));

            System.out.println("\nPercecao:");
            System.out.println(arenaClient.perceive(roomId, robotId));

            System.out.println("\nAcao:");
            System.out.println(arenaClient.sendAction(roomId, robotId, "MOVER_NORTE"));

            Thread.sleep(400);

            System.out.println("\nPercecao depois do movimento:");
            System.out.println(arenaClient.perceive(roomId, robotId));

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}