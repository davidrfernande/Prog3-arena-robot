package org.example;

import org.example.dto.ArenaObject;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MapaMemoria {
    private final Map<Coordenada, Integer> visitasPorCoordenada = new HashMap<>();
    private final Set<Coordenada> paredesConhecidas = new HashSet<>();
    private final Set<Coordenada> cofresFalhados = new HashSet<>();

    public void atualizar(PerceptionResponse percepcao) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return;
        }

        Coordenada atual = Coordenada.de(percepcao.o_meu_estado.x, percepcao.o_meu_estado.y);
        visitasPorCoordenada.merge(atual, 1, Integer::sum);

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
            if (atual.equals(Coordenada.de(cofre.x, cofre.y))) {
                return cofre;
            }
        }
        return null;
    }

    public void adicionarCofreFalhado(VaultInfo cofre) {
        cofresFalhados.add(Coordenada.de(cofre.x, cofre.y));
    }

    public boolean cofreNaBlacklist(VaultInfo cofre) {
        return cofresFalhados.contains(Coordenada.de(cofre.x, cofre.y));
    }

    private <T> List<T> listaSegura(List<T> lista) {
        return lista == null ? List.of() : lista;
    }

    private int arredondar(double valor) {
        return (int) Math.round(valor);
    }
}
