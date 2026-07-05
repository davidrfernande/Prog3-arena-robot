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
    private static final int LIMITE_HISTORICO_RECENTE = 8;
    private static final int LIMITE_HISTORICO_ACOES = 6;
    private static final int MAX_TENTATIVAS_COFRE = 6;

    private final Map<Coordenada, Integer> visitasPorCoordenada = new HashMap<>();
    private final Set<Coordenada> paredesConhecidas = new HashSet<>();
    private final Set<Coordenada> cofresFalhados = new HashSet<>();
    private final Set<Coordenada> cofresAbertos = new HashSet<>();
    private final Map<Coordenada, Integer> tentativasFalhadasPorCofre = new HashMap<>();
    private final Map<Coordenada, Integer> bloqueiosSuspeitos = new HashMap<>();
    private final Deque<Coordenada> historicoRecente = new ArrayDeque<>();
    private final Deque<String> historicoAcoes = new ArrayDeque<>();
    private boolean procurarRecursoAposCofreFalhado;
    private Coordenada origemTentativaMovimento;
    private Coordenada destinoTentativaMovimento;

    public void atualizar(PerceptionResponse percepcao) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return;
        }

        Coordenada atual = Coordenada.de(percepcao.o_meu_estado.x, percepcao.o_meu_estado.y);
        aprenderComTentativaAnterior(atual);
        atualizarObjetivoEnergia(percepcao, atual);

        visitasPorCoordenada.merge(atual, 1, Integer::sum);
        historicoRecente.addLast(atual);
        while (historicoRecente.size() > LIMITE_HISTORICO_RECENTE) {
            historicoRecente.removeFirst();
        }

        for (ArenaObject objeto : listaSegura(percepcao.objetos_fixos)) {
            paredesConhecidas.add(Coordenada.de(objeto.x, objeto.y));
        }
    }

    public boolean existeParedeEm(int x, int y) {
        return paredesConhecidas.contains(new Coordenada(x, y));
    }

    public int visitasEm(int x, int y) {
        return visitasPorCoordenada.getOrDefault(new Coordenada(x, y), 0);
    }

    public int visitasEm(Coordenada coordenada) {
        return visitasPorCoordenada.getOrDefault(coordenada, 0);
    }

    public boolean visitadaRecentemente(Coordenada coordenada) {
        return historicoRecente.contains(coordenada);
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
        procurarRecursoAposCofreFalhado = false;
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
            procurarRecursoAposCofreFalhado = true;
            System.out.println("Cofre falhou " + tentativas
                    + " vezes. A procurar uma bola de energia antes de continuar.");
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

    public boolean devePriorizarRecurso() {
        return procurarRecursoAposCofreFalhado;
    }

    public int tentativasFalhadasCofre(VaultInfo cofre) {
        return tentativasFalhadasPorCofre.getOrDefault(Coordenada.de(cofre.x, cofre.y), 0);
    }

    private void atualizarObjetivoEnergia(PerceptionResponse percepcao, Coordenada atual) {
        if (!procurarRecursoAposCofreFalhado) {
            return;
        }

        for (ArenaObject recurso : listaSegura(percepcao.recursos_no_mundo)) {
            if (atual.equals(Coordenada.de(recurso.x, recurso.y))) {
                procurarRecursoAposCofreFalhado = false;
                System.out.println("Recurso alcancado. A retomar procura por cofres.");
                return;
            }
        }
    }

    private void aprenderComTentativaAnterior(Coordenada atual) {
        if (origemTentativaMovimento == null || destinoTentativaMovimento == null) {
            return;
        }

        if (atual.equals(origemTentativaMovimento)) {
            int tentativasBloqueadas = bloqueiosSuspeitos.merge(destinoTentativaMovimento, 1, Integer::sum);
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
        }

        origemTentativaMovimento = null;
        destinoTentativaMovimento = null;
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
