package org.example;

import javax.swing.JLabel;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.GridLayout;

public class ConfiguracaoInicial {
    private static final String DEFAULT_ROBOT_ID = "grupo_teste_001";
    private static final String DEFAULT_TIPO_ARENA = "Missao";

    private final String roomId;
    private final String robotId;
    private final String tipoArena;

    private ConfiguracaoInicial(String roomId, String robotId, String tipoArena) {
        this.roomId = roomId;
        this.robotId = robotId;
        this.tipoArena = tipoArena;
    }

    public static ConfiguracaoInicial obter(String[] args) {
        if (args.length > 0) {
            String roomId = args[0].trim();
            String robotId = args.length > 1 ? args[1].trim() : DEFAULT_ROBOT_ID;
            String tipoArena = args.length > 2 ? args[2].trim() : DEFAULT_TIPO_ARENA;
            return new ConfiguracaoInicial(roomId, robotId, tipoArena);
        }

        return pedirNaJanela();
    }

    public String roomId() {
        return roomId;
    }

    public String robotId() {
        return robotId;
    }

    public String tipoArena() {
        return tipoArena;
    }

    public boolean modoBatalha() {
        return "Battle Royale".equalsIgnoreCase(tipoArena)
                || "Batalha".equalsIgnoreCase(tipoArena)
                || "battle".equalsIgnoreCase(tipoArena);
    }

    private static ConfiguracaoInicial pedirNaJanela() {
        JTextField roomField = new JTextField();
        JTextField robotField = new JTextField(DEFAULT_ROBOT_ID);
        JComboBox<String> tipoArenaField = new JComboBox<>(new String[]{
                "Missao",
                "Battle Royale"
        });

        JPanel panel = new JPanel(new GridLayout(0, 1, 4, 4));
        panel.add(new JLabel("Codigo da arena/sala:"));
        panel.add(roomField);
        panel.add(new JLabel("ID do robo:"));
        panel.add(robotField);
        panel.add(new JLabel("Tipo de arena:"));
        panel.add(tipoArenaField);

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
            String tipoArena = (String) tipoArenaField.getSelectedItem();

            if (!roomId.isBlank() && !robotId.isBlank()) {
                return new ConfiguracaoInicial(roomId, robotId, tipoArena);
            }

            JOptionPane.showMessageDialog(
                    null,
                    "Preenche o codigo da arena, o ID do robo e o tipo de arena.",
                    "Dados em falta",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }
}
