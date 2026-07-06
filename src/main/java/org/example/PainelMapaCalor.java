package org.example;

import org.example.dto.ArenaObject;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;
import java.util.Map;

public class PainelMapaCalor extends JPanel {
    private static final int TAMANHO_CELULA = 24;
    private static final int MARGEM = 56;
    private static final int RAIO_MINIMO_GRELHA = 8;
    private static final int DIAMETRO_RADAR_CELULAS = 9;

    private final MapaMemoria memoria;
    private final JLabel resumo = new JLabel("A aguardar percecao...", SwingConstants.CENTER);
    private PerceptionResponse percepcaoAtual;
    private Coordenada centroRenderizacao = new Coordenada(0, 0);

    public PainelMapaCalor(MapaMemoria memoria) {
        this.memoria = memoria;
        setBackground(new Color(245, 247, 250));
        setPreferredSize(new Dimension(760, 620));
    }

    public void mostrar() {
        SwingUtilities.invokeLater(() -> {
            JFrame janela = new JFrame("Mapa da Arena - Radar");
            janela.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            janela.setLayout(new BorderLayout());

            resumo.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            resumo.setOpaque(true);
            resumo.setBackground(new Color(28, 35, 43));
            resumo.setForeground(Color.WHITE);
            resumo.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 12, 10, 12));

            janela.add(resumo, BorderLayout.NORTH);
            janela.add(this, BorderLayout.CENTER);
            janela.pack();
            janela.setLocationByPlatform(true);
            janela.setVisible(true);
        });
    }

    public void atualizar(PerceptionResponse percepcao) {
        SwingUtilities.invokeLater(() -> {
            this.percepcaoAtual = percepcao;
            atualizarResumo();
            repaint();
        });
    }

    private void atualizarResumo() {
        if (percepcaoAtual == null || percepcaoAtual.o_meu_estado == null) {
            resumo.setText("A aguardar percecao...");
            return;
        }

        RobotState estado = percepcaoAtual.o_meu_estado;
        resumo.setText("Posicao: (" + arredondar(estado.x) + "," + arredondar(estado.y) + ")"
                + " | Energia: " + estado.energia
                + " | Paredes: " + memoria.paredesConhecidas().size()
                + " | Casas visitadas: " + memoria.visitasConhecidas().size());
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        Coordenada centro = centroDoMapa();
        centroRenderizacao = centro;
        Limites limites = calcularLimites(centro);
        desenharGrelha(g, limites);
        desenharRadar(g, centro);
        desenharVisitas(g);
        desenharParedes(g);
        desenharObjetosVisiveis(g);
        desenharRobo(g);
        desenharLegenda(g);

        g.dispose();
    }

    private Coordenada centroDoMapa() {
        if (percepcaoAtual != null && percepcaoAtual.o_meu_estado != null) {
            return Coordenada.de(percepcaoAtual.o_meu_estado.x, percepcaoAtual.o_meu_estado.y);
        }

        return new Coordenada(0, 0);
    }

    private Limites calcularLimites(Coordenada centro) {
        int minX = centro.getX() - RAIO_MINIMO_GRELHA;
        int maxX = centro.getX() + RAIO_MINIMO_GRELHA;
        int minY = centro.getY() - RAIO_MINIMO_GRELHA;
        int maxY = centro.getY() + RAIO_MINIMO_GRELHA;

        for (Coordenada coordenada : memoria.visitasConhecidas().keySet()) {
            minX = Math.min(minX, coordenada.getX());
            maxX = Math.max(maxX, coordenada.getX());
            minY = Math.min(minY, coordenada.getY());
            maxY = Math.max(maxY, coordenada.getY());
        }

        for (Coordenada coordenada : memoria.paredesConhecidas()) {
            minX = Math.min(minX, coordenada.getX());
            maxX = Math.max(maxX, coordenada.getX());
            minY = Math.min(minY, coordenada.getY());
            maxY = Math.max(maxY, coordenada.getY());
        }

        return new Limites(minX - 1, maxX + 1, minY - 1, maxY + 1);
    }

    private void desenharGrelha(Graphics2D g, Limites limites) {
        g.setColor(new Color(221, 226, 232));
        for (int x = limites.minX; x <= limites.maxX; x++) {
            int telaX = telaX(x);
            g.drawLine(telaX, MARGEM, telaX, getHeight() - MARGEM);
        }
        for (int y = limites.minY; y <= limites.maxY; y++) {
            int telaY = telaY(y);
            g.drawLine(MARGEM, telaY, getWidth() - MARGEM, telaY);
        }
    }

    private void desenharRadar(Graphics2D g, Coordenada centro) {
        int x = telaX(centro.getX()) - (DIAMETRO_RADAR_CELULAS * TAMANHO_CELULA) / 2;
        int y = telaY(centro.getY()) - (DIAMETRO_RADAR_CELULAS * TAMANHO_CELULA) / 2;
        int tamanho = DIAMETRO_RADAR_CELULAS * TAMANHO_CELULA;

        g.setColor(new Color(28, 122, 177, 30));
        g.fillOval(x, y, tamanho, tamanho);
        g.setColor(new Color(28, 122, 177, 140));
        g.setStroke(new BasicStroke(2f));
        g.drawOval(x, y, tamanho, tamanho);
    }

    private void desenharVisitas(Graphics2D g) {
        for (Map.Entry<Coordenada, Integer> entry : memoria.visitasConhecidas().entrySet()) {
            int visitas = entry.getValue();
            int intensidade = Math.min(180, 40 + visitas * 28);
            g.setColor(new Color(250, 166, 53, intensidade));
            preencherCelula(g, entry.getKey(), 2);
        }
    }

    private void desenharParedes(Graphics2D g) {
        g.setColor(new Color(48, 56, 65));
        for (Coordenada parede : memoria.paredesConhecidas()) {
            preencherCelula(g, parede, 1);
        }
    }

    private void desenharObjetosVisiveis(Graphics2D g) {
        if (percepcaoAtual == null) {
            return;
        }

        for (ArenaObject recurso : listaSegura(percepcaoAtual.recursos_no_mundo)) {
            desenharCirculo(g, Coordenada.de(recurso.x, recurso.y), new Color(39, 174, 96), "E");
        }

        for (VaultInfo cofre : listaSegura(percepcaoAtual.cofres_no_mundo)) {
            Coordenada coordenada = Coordenada.de(cofre.x, cofre.y);
            Color cor = memoria.cofreAberto(coordenada)
                    ? new Color(96, 125, 139)
                    : memoria.cofreNaBlacklist(coordenada)
                    ? new Color(165, 64, 64)
                    : new Color(142, 68, 173);
            desenharCirculo(g, coordenada, cor, "C");
        }

        if (percepcaoAtual.outros_robots != null) {
            for (RobotState inimigo : percepcaoAtual.outros_robots.values()) {
                if (inimigo != null) {
                    desenharCirculo(g, Coordenada.de(inimigo.x, inimigo.y), new Color(192, 57, 43), "X");
                }
            }
        }
    }

    private void desenharRobo(Graphics2D g) {
        if (percepcaoAtual == null || percepcaoAtual.o_meu_estado == null) {
            return;
        }

        desenharCirculo(g, Coordenada.de(percepcaoAtual.o_meu_estado.x, percepcaoAtual.o_meu_estado.y),
                new Color(41, 128, 185), "R");
    }

    private void desenharLegenda(Graphics2D g) {
        int x = MARGEM;
        int y = getHeight() - 28;
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.setColor(new Color(45, 51, 58));
        g.drawString("R robo | E energia | C cofre | X inimigo | cinzento parede | laranja calor de visitas", x, y);
    }

    private void preencherCelula(Graphics2D g, Coordenada coordenada, int inset) {
        int x = telaX(coordenada.getX()) - TAMANHO_CELULA / 2 + inset;
        int y = telaY(coordenada.getY()) - TAMANHO_CELULA / 2 + inset;
        int tamanho = TAMANHO_CELULA - inset * 2;
        g.fillRect(x, y, tamanho, tamanho);
    }

    private void desenharCirculo(Graphics2D g, Coordenada coordenada, Color cor, String texto) {
        int tamanho = TAMANHO_CELULA - 4;
        int x = telaX(coordenada.getX()) - tamanho / 2;
        int y = telaY(coordenada.getY()) - tamanho / 2;

        g.setColor(cor);
        g.fillOval(x, y, tamanho, tamanho);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        g.drawString(texto, x + tamanho / 2 - 4, y + tamanho / 2 + 5);
    }

    private int telaX(int x) {
        return getWidth() / 2 + (x - centroRenderizacao.getX()) * TAMANHO_CELULA;
    }

    private int telaY(int y) {
        return getHeight() / 2 + (y - centroRenderizacao.getY()) * TAMANHO_CELULA;
    }

    private int arredondar(double valor) {
        return (int) Math.round(valor);
    }

    private <T> List<T> listaSegura(List<T> lista) {
        return lista == null ? List.of() : lista;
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
