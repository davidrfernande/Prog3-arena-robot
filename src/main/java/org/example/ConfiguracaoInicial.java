package org.example;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.GridLayout;

public class ConfiguracaoInicial {
    private static final String DEFAULT_ROBOT_ID = "grupo_teste_001";

    private final String roomId;
    private final String robotId;

    private ConfiguracaoInicial(String roomId, String robotId) {
        this.roomId = roomId;
        this.robotId = robotId;
    }

    public static ConfiguracaoInicial obter(String[] args) {
        if (args.length > 0) {
            String roomId = args[0].trim();
            String robotId = args.length > 1 ? args[1].trim() : DEFAULT_ROBOT_ID;
            return new ConfiguracaoInicial(roomId, robotId);
        }

        return pedirNaJanela();
    }

    public String roomId() {
        return roomId;
    }

    public String robotId() {
        return robotId;
    }

    private static ConfiguracaoInicial pedirNaJanela() {
        JTextField roomField = new JTextField();
        JTextField robotField = new JTextField(DEFAULT_ROBOT_ID);

        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
        panel.add(new JLabel("Codigo da arena/sala:"));
        panel.add(roomField);
        panel.add(new JLabel("ID do robo:"));
        panel.add(robotField);

        while (true) {
            int opcao = JOptionPane.showConfirmDialog(
                    null,
                    panel,
                    "Configuracao da Arena",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE
            );

            if (opcao != JOptionPane.OK_OPTION) {
                System.out.println("Arranque cancelado pelo utilizador.");
                System.exit(0);
            }

            String roomId = roomField.getText().trim();
            String robotId = robotField.getText().trim();

            if (!roomId.isBlank() && !robotId.isBlank()) {
                return new ConfiguracaoInicial(roomId, robotId);
            }

            JOptionPane.showMessageDialog(
                    null,
                    "Preenche o codigo da arena e o ID do robo.",
                    "Dados em falta",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }
}
