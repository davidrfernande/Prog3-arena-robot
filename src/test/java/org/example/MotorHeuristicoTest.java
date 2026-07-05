package org.example;

import org.example.dto.ArenaObject;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MotorHeuristicoTest {
    @Test
    void afastaSeDeCofreFalhadoQuandoEstaEmCimaDele() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.objetos_fixos = List.of(
                objeto(0, -1),
                objeto(0, 1),
                objeto(1, 0)
        );

        VaultInfo cofre = new VaultInfo();
        cofre.x = 0;
        cofre.y = 0;
        cofre.terminal_desafio = "desafio";
        percepcao.cofres_no_mundo = List.of(cofre);

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);
        registarFalhas(memoria, cofre, 6);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void aindaNaoPriorizaRecursoAntesDaSextaFalha() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.recursos_no_mundo = List.of(objeto(1, 0));

        VaultInfo cofreFalhado = cofre(0, 0);

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);
        registarFalhas(memoria, cofreFalhado, 5);

        assertFalse(memoria.cofreNaBlacklist(cofreFalhado));
        assertFalse(memoria.devePriorizarRecurso());
    }

    @Test
    void procuraRecursoDepoisDeSeisFalhasNoCofre() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.recursos_no_mundo = List.of(objeto(1, 0));

        VaultInfo cofreFalhado = cofre(0, 0);
        VaultInfo outroCofre = cofre(0, -1);
        percepcao.cofres_no_mundo = List.of(cofreFalhado, outroCofre);

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);
        registarFalhas(memoria, cofreFalhado, 6);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertTrue(memoria.cofreNaBlacklist(cofreFalhado));
        assertTrue(memoria.devePriorizarRecurso());
        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void deixaDePriorizarRecursoDepoisDeAlcancarBolaDeEnergia() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.recursos_no_mundo = List.of(objeto(0, 0));

        MapaMemoria memoria = new MapaMemoria();
        registarFalhas(memoria, cofre(1, 0), 6);
        memoria.atualizar(percepcao);

        assertFalse(memoria.devePriorizarRecurso());
    }

    @Test
    void ignoraCofreJaAbertoAoEscolherAlvo() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);

        VaultInfo cofreAberto = cofre(1, 0);
        VaultInfo cofreNovo = cofre(0, 1);
        percepcao.cofres_no_mundo = List.of(cofreAberto, cofreNovo);

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);
        memoria.marcarCofreAberto(cofreAberto);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_SUL", movimento);
    }

    @Test
    void cofreAbertoNaoETratadoComoCofreAtual() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(2, 3, 80);
        VaultInfo cofreAberto = cofre(2, 3);
        percepcao.cofres_no_mundo = List.of(cofreAberto);

        MapaMemoria memoria = new MapaMemoria();
        memoria.marcarCofreAberto(cofreAberto);

        assertNull(memoria.cofreNaPosicaoAtual(percepcao));
    }

    @Test
    void vaiDiretoParaCofreVisivel() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.cofres_no_mundo = List.of(cofre(2, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void contornaParedeParaChegarAoRecurso() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 20);
        percepcao.recursos_no_mundo = List.of(objeto(2, 0));
        percepcao.objetos_fixos = List.of(objeto(1, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_NORTE", movimento);
    }

    private RobotState estado(double x, double y, int energia) {
        RobotState estado = new RobotState();
        estado.x = x;
        estado.y = y;
        estado.energia = energia;
        return estado;
    }

    private ArenaObject objeto(double x, double y) {
        ArenaObject objeto = new ArenaObject();
        objeto.x = x;
        objeto.y = y;
        return objeto;
    }

    private VaultInfo cofre(double x, double y) {
        VaultInfo cofre = new VaultInfo();
        cofre.x = x;
        cofre.y = y;
        cofre.terminal_desafio = "desafio";
        return cofre;
    }

    private void registarFalhas(MapaMemoria memoria, VaultInfo cofre, int total) {
        for (int i = 0; i < total; i++) {
            memoria.adicionarCofreFalhado(cofre);
        }
    }
}
