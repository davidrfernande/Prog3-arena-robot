package org.example;

public class Main {
    public static void main(String[] args) {
        ConfiguracaoInicial configuracao = ConfiguracaoInicial.obter(args);
        new AgenteExplorador(
                configuracao.roomId(),
                configuracao.robotId(),
                configuracao.modoBatalha()
        ).iniciar();
    }
}
