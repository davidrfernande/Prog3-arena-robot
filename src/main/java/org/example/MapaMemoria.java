package org.example;

import org.example.dto.ArenaObject;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;

public class MapaMemoria {
    private static final double RAIO_RADAR = 4.5;
    private static final int LIMITE_HISTORICO_RECENTE = 8;
    private static final int LIMITE_HISTORICO_ACOES = 6;
    private static final int MAX_TENTATIVAS_COFRE = 1;

    private final Map<Coordenada, Integer> visitasPorCoordenada = new HashMap<>();
    private final Set<Coordenada> casasObservadas = new HashSet<>();
    private final Set<Coordenada> posicoesPercorridas = new HashSet<>();
    private final Set<Coordenada> paredesConhecidas = new HashSet<>();
    private final Set<Coordenada> cofresFalhados = new HashSet<>();
    private final Set<Coordenada> cofresAbertos = new HashSet<>();
    private final Map<Coordenada, Integer> tentativasFalhadasPorCofre = new HashMap<>();
    private final Map<Coordenada, Integer> bloqueiosSuspeitos = new HashMap<>();
    private final Deque<Coordenada> historicoRecente = new ArrayDeque<>();
    private final Deque<String> historicoAcoes = new ArrayDeque<>();
    private Coordenada origemTentativaMovimento;
    private Coordenada destinoTentativaMovimento;
    private String ultimaAcaoBloqueada;
    private Coordenada ultimoDestinoBloqueado;

    public void atualizar(PerceptionResponse percepcao) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return;
        }

        Coordenada atual = Coordenada.de(percepcao.o_meu_estado.x, percepcao.o_meu_estado.y);
        aprenderComTentativaAnterior(atual);

        posicoesPercorridas.add(atual);
        visitasPorCoordenada.merge(atual, 1, Integer::sum);
        historicoRecente.addLast(atual);
        while (historicoRecente.size() > LIMITE_HISTORICO_RECENTE) {
            historicoRecente.removeFirst();
        }

        for (ArenaObject objeto : listaSegura(percepcao.objetos_fixos)) {
            paredesConhecidas.add(Coordenada.de(objeto.x, objeto.y));
        }

        memorizarCasasObservadas(atual);
    }

    public boolean existeParedeEm(int x, int y) {
        return paredesConhecidas.contains(new Coordenada(x, y));
    }

    public boolean alvoVisivel(Coordenada origem, Coordenada alvo) {
        return dentroDoRaioRadar(origem, alvo) && temLinhaDeVisao(origem, alvo);
    }

    public boolean dentroDoRaioRadar(Coordenada origem, Coordenada alvo) {
        int dx = alvo.getX() - origem.getX();
        int dy = alvo.getY() - origem.getY();
        return Math.sqrt(dx * dx + dy * dy) <= RAIO_RADAR;
    }

    public boolean temLinhaDeVisao(Coordenada origem, Coordenada alvo) {
        if (origem.equals(alvo)) {
            return true;
        }

        int dx = alvo.getX() - origem.getX();
        int dy = alvo.getY() - origem.getY();
        int passos = Math.max(Math.abs(dx), Math.abs(dy)) * 4;
        if (passos == 0) {
            return true;
        }

        for (int i = 1; i < passos; i++) {
            double t = i / (double) passos;
            int x = (int) Math.round(origem.getX() + dx * t);
            int y = (int) Math.round(origem.getY() + dy * t);
            Coordenada ponto = new Coordenada(x, y);
            if (!ponto.equals(origem) && !ponto.equals(alvo) && paredesConhecidas.contains(ponto)) {
                return false;
            }
        }

        return true;
    }

    public int visitasEm(int x, int y) {
        return visitasPorCoordenada.getOrDefault(new Coordenada(x, y), 0);
    }

    public int visitasEm(Coordenada coordenada) {
        return visitasPorCoordenada.getOrDefault(coordenada, 0);
    }

    public Map<Coordenada, Integer> visitasConhecidas() {
        return Map.copyOf(visitasPorCoordenada);
    }

    public boolean posicaoJaPercorrida(Coordenada coordenada) {
        return coordenada != null
                && (posicoesPercorridas.contains(coordenada) || visitasPorCoordenada.containsKey(coordenada));
    }

    public Set<Coordenada> posicoesPercorridas() {
        return Set.copyOf(posicoesPercorridas);
    }

    public Set<Coordenada> paredesConhecidas() {
        return Set.copyOf(paredesConhecidas);
    }

    public boolean observada(Coordenada coordenada) {
        return casasObservadas.contains(coordenada);
    }

    public Set<Coordenada> casasObservadas() {
        return Set.copyOf(casasObservadas);
    }

    public boolean visitadaRecentemente(Coordenada coordenada) {
        return historicoRecente.contains(coordenada);
    }

    public int ocorrenciasRecentes(Coordenada coordenada) {
        int ocorrencias = 0;
        for (Coordenada recente : historicoRecente) {
            if (coordenada.equals(recente)) {
                ocorrencias++;
            }
        }

        return ocorrencias;
    }

    public boolean cicloRecenteIntenso() {
        if (historicoRecente.size() < LIMITE_HISTORICO_RECENTE) {
            return false;
        }

        Set<Coordenada> distintas = new HashSet<>(historicoRecente);
        return distintas.size() <= 4;
    }

    public boolean cicloRecenteModerado() {
        if (historicoRecente.size() < LIMITE_HISTORICO_RECENTE) {
            return false;
        }

        Set<Coordenada> distintas = new HashSet<>(historicoRecente);
        return distintas.size() <= 6;
    }

    public void registrarTentativaMovimento(PerceptionResponse percepcao, String acao) {
        if (percepcao == null || percepcao.o_meu_estado == null || acao == null) {
            return;
        }

        origemTentativaMovimento = Coordenada.de(percepcao.o_meu_estado.x, percepcao.o_meu_estado.y);
        destinoTentativaMovimento = calcularDestino(origemTentativaMovimento, acao);

        historicoAcoes.addLast(acao);
        while (historicoAcoes.size() > LIMITE_HISTORICO_ACOES) {
            historicoAcoes.removeFirst();
        }
    }

    public int repeticoesRecentes(String acao) {
        int repeticoes = 0;
        for (String acaoRecente : historicoAcoes) {
            if (acao.equals(acaoRecente)) {
                repeticoes++;
            }
        }
        return repeticoes;
    }

    public int visitasNaPosicaoAtual(PerceptionResponse percepcao) {
        RobotState estado = percepcao.o_meu_estado;
        return visitasEm(arredondar(estado.x), arredondar(estado.y));
    }

    public VaultInfo cofreNaPosicaoAtual(PerceptionResponse percepcao) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return null;
        }

        Coordenada atual = Coordenada.de(percepcao.o_meu_estado.x, percepcao.o_meu_estado.y);
        for (VaultInfo cofre : listaSegura(percepcao.cofres_no_mundo)) {
            Coordenada coordenadaCofre = Coordenada.de(cofre.x, cofre.y);
            if (atual.equals(coordenadaCofre) && !cofreResolvido(coordenadaCofre)) {
                return cofre;
            }
        }
        return null;
    }

    public void marcarCofreAberto(VaultInfo cofre) {
        Coordenada coordenada = Coordenada.de(cofre.x, cofre.y);
        cofresAbertos.add(coordenada);
        cofresFalhados.remove(coordenada);
        tentativasFalhadasPorCofre.remove(coordenada);
        System.out.println("Cofre aberto memorizado em ("
                + coordenada.getX()
                + ","
                + coordenada.getY()
                + ").");
    }

    public void adicionarCofreFalhado(VaultInfo cofre) {
        Coordenada coordenada = Coordenada.de(cofre.x, cofre.y);
        int tentativas = tentativasFalhadasPorCofre.merge(coordenada, 1, Integer::sum);

        if (tentativas >= MAX_TENTATIVAS_COFRE) {
            cofresFalhados.add(coordenada);
            System.out.println("Cofre falhou na primeira tentativa e foi colocado na blacklist.");
        } else {
            System.out.println("Tentativa falhada no cofre (" + tentativas
                    + "/" + MAX_TENTATIVAS_COFRE + ").");
        }
    }

    public boolean cofreNaBlacklist(VaultInfo cofre) {
        return cofresFalhados.contains(Coordenada.de(cofre.x, cofre.y));
    }

    public boolean cofreNaBlacklist(Coordenada coordenada) {
        return cofresFalhados.contains(coordenada);
    }

    public boolean cofreAberto(VaultInfo cofre) {
        return cofresAbertos.contains(Coordenada.de(cofre.x, cofre.y));
    }

    public boolean cofreAberto(Coordenada coordenada) {
        return cofresAbertos.contains(coordenada);
    }

    public boolean cofreResolvido(Coordenada coordenada) {
        return cofreNaBlacklist(coordenada) || cofreAberto(coordenada);
    }

    public String ultimaAcao() {
        return historicoAcoes.peekLast();
    }

    public Coordenada cofreFalhadoMaisProximo(Coordenada atual) {
        Coordenada maisProximo = null;
        int menorDistancia = Integer.MAX_VALUE;

        for (Coordenada cofreFalhado : cofresFalhados) {
            int distancia = atual.distanciaA(cofreFalhado);
            if (distancia < menorDistancia) {
                menorDistancia = distancia;
                maisProximo = cofreFalhado;
            }
        }

        return maisProximo;
    }

    public int tentativasFalhadasCofre(VaultInfo cofre) {
        return tentativasFalhadasPorCofre.getOrDefault(Coordenada.de(cofre.x, cofre.y), 0);
    }

    public boolean movimentoBloqueadoRecentemente(String acao, Coordenada destino) {
        if (acao == null || destino == null) {
            return false;
        }

        return acao.equals(ultimaAcaoBloqueada) || destino.equals(ultimoDestinoBloqueado);
    }

    private void aprenderComTentativaAnterior(Coordenada atual) {
        if (origemTentativaMovimento == null || destinoTentativaMovimento == null) {
            return;
        }

        if (atual.equals(origemTentativaMovimento)) {
            int tentativasBloqueadas = bloqueiosSuspeitos.merge(destinoTentativaMovimento, 1, Integer::sum);
            ultimoDestinoBloqueado = destinoTentativaMovimento;
            ultimaAcaoBloqueada = historicoAcoes.peekLast();
            if (tentativasBloqueadas >= 2) {
                paredesConhecidas.add(destinoTentativaMovimento);
                System.out.println("Movimento bloqueado repetidamente. Nova parede memorizada em ("
                        + destinoTentativaMovimento.getX()
                        + ","
                        + destinoTentativaMovimento.getY()
                        + ").");
            }
        } else {
            bloqueiosSuspeitos.remove(destinoTentativaMovimento);
            ultimoDestinoBloqueado = null;
            ultimaAcaoBloqueada = null;
        }

        origemTentativaMovimento = null;
        destinoTentativaMovimento = null;
    }

    private void memorizarCasasObservadas(Coordenada origem) {
        int raio = (int) Math.ceil(RAIO_RADAR);
        for (int x = origem.getX() - raio; x <= origem.getX() + raio; x++) {
            for (int y = origem.getY() - raio; y <= origem.getY() + raio; y++) {
                Coordenada coordenada = new Coordenada(x, y);
                if (!paredesConhecidas.contains(coordenada) && alvoVisivel(origem, coordenada)) {
                    casasObservadas.add(coordenada);
                }
            }
        }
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

    private <T> List<T> listaSegura(List<T> lista) {
        return lista == null ? List.of() : lista;
    }

    private int arredondar(double valor) {
        return (int) Math.round(valor);
    }
}
