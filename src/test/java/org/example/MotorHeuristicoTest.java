package org.example;

import org.example.dto.ArenaObject;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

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
        registarFalhas(memoria, cofre, 1);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void colocaCofreNaBlacklistDepoisDaPrimeiraFalha() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.recursos_no_mundo = List.of(objeto(1, 0));

        VaultInfo cofreFalhado = cofre(0, 0);

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);
        registarFalhas(memoria, cofreFalhado, 1);

        assertTrue(memoria.cofreNaBlacklist(cofreFalhado));
    }

    @Test
    void procuraOutroCofreDepoisDaPrimeiraFalhaNoCofre() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.recursos_no_mundo = List.of(objeto(1, 0));

        VaultInfo cofreFalhado = cofre(0, 0);
        VaultInfo outroCofre = cofre(0, -1);
        percepcao.cofres_no_mundo = List.of(cofreFalhado, outroCofre);

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);
        registarFalhas(memoria, cofreFalhado, 1);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertTrue(memoria.cofreNaBlacklist(cofreFalhado));
        assertEquals("MOVER_NORTE", movimento);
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
    void respeitaRaioMaximoDoRadar() {
        MapaMemoria memoria = new MapaMemoria();

        assertTrue(memoria.dentroDoRaioRadar(new Coordenada(0, 0), new Coordenada(4, 2)));
        assertFalse(memoria.dentroDoRaioRadar(new Coordenada(0, 0), new Coordenada(5, 0)));
    }

    @Test
    void memoriaGuardaTodasAsPosicoesPercorridas() {
        MapaMemoria memoria = new MapaMemoria();

        memoria.atualizar(percepcaoEm(2, 3));
        memoria.atualizar(percepcaoEm(2, 4));

        assertTrue(memoria.posicaoJaPercorrida(new Coordenada(2, 3)));
        assertTrue(memoria.posicaoJaPercorrida(new Coordenada(2, 4)));
        assertFalse(memoria.posicaoJaPercorrida(new Coordenada(3, 4)));
    }

    @Test
    void paredeBloqueiaLinhaDeVisaoDoRadar() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.objetos_fixos = List.of(objeto(1, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        assertFalse(memoria.temLinhaDeVisao(new Coordenada(0, 0), new Coordenada(2, 0)));
        assertTrue(memoria.temLinhaDeVisao(new Coordenada(0, 0), new Coordenada(0, 2)));
    }

    @Test
    void ignoraCofreAtrasDeParedeAoEscolherAlvo() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.objetos_fixos = List.of(objeto(1, 0));
        percepcao.cofres_no_mundo = List.of(cofre(2, 0), cofre(-3, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_OESTE", movimento);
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

    @Test
    void vaiParaRecursoMaisPertoQuandoAindaAproveitaEnergia() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 170);
        percepcao.recursos_no_mundo = List.of(objeto(2, 0));
        percepcao.cofres_no_mundo = List.of(cofre(0, 3));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void comEnergiaBaixaPriorizaRecursoMesmoComCofreVisivel() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.recursos_no_mundo = List.of(objeto(1, 0));
        percepcao.cofres_no_mundo = List.of(cofre(0, 3));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void naoRepeteMovimentoBloqueadoImediatamente() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 130);
        percepcao.objetos_fixos = List.of(objeto(0, -1), objeto(0, 1));
        percepcao.cofres_no_mundo = List.of(cofre(2, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);
        memoria.registrarTentativaMovimento(percepcao, "MOVER_ESTE");
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void comEnergiaMediaPriorizaCofreMesmoComRecursoVisivel() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 150);
        percepcao.recursos_no_mundo = List.of(objeto(1, 0));
        percepcao.cofres_no_mundo = List.of(cofre(0, 1));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_SUL", movimento);
    }

    @Test
    void vaiDiretoAoRecursoVisivelMesmoSePosicaoJaFoiPercorrida() {
        PerceptionResponse anterior = new PerceptionResponse();
        anterior.o_meu_estado = estado(1, 0, 120);

        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 120);
        percepcao.recursos_no_mundo = List.of(objeto(1, 0));
        percepcao.objetos_fixos = List.of(objeto(0, -1), objeto(0, 1));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(anterior);
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void preferePassarPorCasaVisitadaParaChegarAFronteiraUtil() {
        PerceptionResponse anterior = new PerceptionResponse();
        anterior.o_meu_estado = estado(-1, 0, 120);

        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 120);
        percepcao.objetos_fixos = List.of(
                objeto(0, -1),
                objeto(0, 1),
                objeto(2, 0),
                objeto(1, -1),
                objeto(1, 1)
        );

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(anterior);
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void emMissaoPrefereDestinoAindaNaoPercorrido() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 120);
        percepcao.objetos_fixos = List.of(objeto(0, -1), objeto(0, 1));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcaoEm(1, 0));
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, false);

        assertTrue(memoria.posicaoJaPercorrida(new Coordenada(1, 0)));
        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void saiDeLoopRecenteEmCantoEmVezDeVoltarAoRamoMorto() {
        List<ArenaObject> paredes = List.of(
                objeto(18, 0),
                objeto(17, 1),
                objeto(19, 1),
                objeto(18, 3),
                objeto(20, 2),
                objeto(20, 3),
                objeto(19, 4)
        );

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao(19, 2, 87, paredes));
        memoria.atualizar(percepcao(18, 2, 86, paredes));
        memoria.atualizar(percepcao(18, 1, 85, paredes));
        memoria.atualizar(percepcao(18, 2, 84, paredes));
        memoria.atualizar(percepcao(19, 2, 83, paredes));
        memoria.atualizar(percepcao(19, 3, 82, paredes));
        memoria.atualizar(percepcao(19, 2, 81, paredes));

        PerceptionResponse percepcao = percepcao(18, 2, 80, paredes);
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void evitaAproximarDeParedeContinuaSemObjetivo() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 120);
        percepcao.objetos_fixos = List.of(
                objeto(3, -1),
                objeto(3, 0),
                objeto(3, 1)
        );

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertFalse("MOVER_ESTE".equals(movimento));
    }

    @Test
    void emMissaoSegueCofreVisivelMesmoPassandoPorCasaPercorrida() {
        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcaoEm(1, 0));
        for (int y = 10; y < 19; y++) {
            memoria.atualizar(percepcaoEm(10, y));
        }

        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 120);
        percepcao.cofres_no_mundo = List.of(cofre(2, 0));
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, false);

        assertTrue(memoria.posicaoJaPercorrida(new Coordenada(1, 0)));
        assertFalse(memoria.visitadaRecentemente(new Coordenada(1, 0)));
        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void emMissaoProcuraCasaVisivelAindaNaoPercorridaAoSairDeLoop() {
        List<ArenaObject> paredes = List.of(
                objeto(0, -2),
                objeto(0, 2),
                objeto(-2, 0),
                objeto(-1, -1),
                objeto(-1, 1),
                objeto(1, -1),
                objeto(1, 1)
        );

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao(1, 0, 120, paredes));
        memoria.atualizar(percepcao(0, 1, 120, paredes));
        memoria.atualizar(percepcao(-1, 0, 120, paredes));
        memoria.atualizar(percepcao(0, -1, 120, paredes));
        memoria.atualizar(percepcao(0, 0, 120, paredes));
        memoria.atualizar(percepcao(1, 0, 120, paredes));
        memoria.atualizar(percepcao(0, 0, 120, paredes));

        PerceptionResponse percepcao = percepcao(0, 0, 120, paredes);
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, false);

        assertTrue(memoria.posicaoJaPercorrida(new Coordenada(1, 0)));
        assertFalse(memoria.posicaoJaPercorrida(new Coordenada(2, 0)));
        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void ignoraRecursoQuandoEnergiaSeriaDesperdicada() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 240);
        percepcao.recursos_no_mundo = List.of(objeto(1, 0));
        percepcao.cofres_no_mundo = List.of(cofre(0, 1));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_SUL", movimento);
    }

    @Test
    void segueAlvoVisivelMesmoQuandoPrecisaVoltar() {
        PerceptionResponse anterior = new PerceptionResponse();
        anterior.o_meu_estado = estado(0, 0, 80);

        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(1, 0, 80);
        percepcao.cofres_no_mundo = List.of(cofre(-2, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(anterior);
        memoria.registrarTentativaMovimento(anterior, "MOVER_ESTE");
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void usaMemoriaGlobalParaVoltarAFronteiraDistante() {
        MapaMemoria memoria = new MapaMemoria();
        for (int x = 0; x <= 8; x++) {
            memoria.atualizar(percepcao(x, 0, 120, List.of(
                    objeto(x, -1),
                    objeto(x, 1)
            )));
        }

        PerceptionResponse percepcao = percepcao(0, 0, 120, List.of(
                objeto(0, -1),
                objeto(0, 1),
                objeto(-1, -1),
                objeto(-1, 1),
                objeto(-2, 0)
        ));
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void naoConfundeCasaVistaMasNaoVisitadaComFronteiraNova() {
        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao(0, -1, 120, List.of()));
        memoria.atualizar(percepcao(0, 1, 120, List.of()));
        memoria.atualizar(percepcao(-1, 0, 120, List.of()));
        memoria.atualizar(percepcao(1, 0, 120, List.of()));

        PerceptionResponse percepcao = percepcao(0, 0, 120, List.of(
                objeto(0, -2),
                objeto(-1, -1),
                objeto(1, -1),
                objeto(0, 1),
                objeto(-1, 0)
        ));
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void quandoFicaEmCicloSegueFronteiraGlobalEmVezDeLimparZonaLocal() {
        MapaMemoria memoria = new MapaMemoria();
        List<ArenaObject> paredes = List.of(
                objeto(0, -1),
                objeto(0, 1),
                objeto(-1, 0),
                objeto(1, -1),
                objeto(1, 1)
        );

        memoria.atualizar(percepcao(0, 0, 120, paredes));
        memoria.atualizar(percepcao(1, 0, 119, paredes));
        memoria.atualizar(percepcao(2, 0, 118, paredes));
        memoria.atualizar(percepcao(1, 0, 117, paredes));
        memoria.atualizar(percepcao(0, 0, 116, paredes));
        memoria.atualizar(percepcao(1, 0, 115, paredes));
        memoria.atualizar(percepcao(2, 0, 114, paredes));

        PerceptionResponse percepcao = percepcao(1, 0, 113, paredes);
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void emBatalhaFogeDeInimigoPertoComMaisEnergia() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 80);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 130));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertTrue(List.of("MOVER_NORTE", "MOVER_SUL", "MOVER_OESTE").contains(movimento));
        assertFalse("MOVER_ESTE".equals(movimento));
    }

    @Test
    void emBatalhaComEnergiaCriticaFogeMesmoSemGrandeDesvantagem() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 35);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 40));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertTrue(List.of("MOVER_NORTE", "MOVER_SUL", "MOVER_OESTE").contains(movimento));
        assertFalse("MOVER_ESTE".equals(movimento));
    }

    @Test
    void emBatalhaFogeEvitandoCantoSemSaida() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 70);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 120));
        percepcao.objetos_fixos = List.of(
                objeto(0, -1),
                objeto(-2, 0),
                objeto(-1, -1),
                objeto(-1, 1)
        );

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_SUL", movimento);
    }

    @Test
    void emBatalhaComPoucaEnergiaFogeEmDirecaoAoRecurso() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 50);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 95));
        percepcao.recursos_no_mundo = List.of(objeto(-1, 0));
        percepcao.objetos_fixos = List.of(objeto(0, -1), objeto(0, 1));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void emBatalhaApanhaRecursoPertoMesmoComEnergiaAlta() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 240);
        percepcao.outros_robots = Map.of("inimigo", estado(4, 0, 120));
        percepcao.recursos_no_mundo = List.of(objeto(-1, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void emBatalhaPriorizaRecursoPertoAntesDeAtacarParaNegarVantagem() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 160);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 80));
        percepcao.recursos_no_mundo = List.of(objeto(-1, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void emBatalhaApanhaRecursoMesmoComEnergiaMediaSeVirarDesvantagem() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 170);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 185));
        percepcao.recursos_no_mundo = List.of(objeto(-1, 0));
        percepcao.objetos_fixos = List.of(objeto(0, -1), objeto(0, 1));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void emBatalhaVaiAoCofreSePodeVirarDesvantagemDeEnergia() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 130);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 190));
        percepcao.cofres_no_mundo = List.of(cofre(-1, 0));
        percepcao.objetos_fixos = List.of(objeto(0, -1), objeto(0, 1));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_OESTE", movimento);
    }

    @Test
    void emBatalhaPriorizaSobrevivenciaAntesDeAbrirCofre() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 35);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 55));
        percepcao.cofres_no_mundo = List.of(cofre(0, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        assertTrue(new MotorHeuristico().devePriorizarSobrevivencia(percepcao, memoria));
    }

    @Test
    void emBatalhaNaoUsaCofreResolvidoComoRotaDeFuga() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 60);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 120));
        percepcao.objetos_fixos = List.of(objeto(0, 1));

        VaultInfo cofreFalhado = cofre(-1, 0);
        percepcao.cofres_no_mundo = List.of(cofreFalhado);

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);
        memoria.adicionarCofreFalhado(cofreFalhado);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_NORTE", movimento);
    }

    @Test
    void emFimDeBatalhaComEnergiaBaixaEvitaConfrontoMesmoSemDesvantagemGrande() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 85);
        percepcao.outros_robots = Map.of("inimigo", estado(2, 0, 90));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertTrue(List.of("MOVER_NORTE", "MOVER_SUL", "MOVER_OESTE").contains(movimento));
        assertFalse("ATACAR".equals(movimento));
        assertFalse("MOVER_ESTE".equals(movimento));
    }

    @Test
    void emBatalhaEvitaRotaPrevistaDoInimigoAoFugir() {
        PerceptionResponse percepcaoAnterior = new PerceptionResponse();
        percepcaoAnterior.o_meu_estado = estado(0, 0, 40);
        percepcaoAnterior.outros_robots = Map.of("inimigo", estado(0, 3, 90));

        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 40);
        percepcao.outros_robots = Map.of("inimigo", estado(0, 2, 90));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcaoAnterior);
        MotorHeuristico motor = new MotorHeuristico();
        motor.decidirMovimento(percepcaoAnterior, memoria, true);

        memoria.atualizar(percepcao);
        String movimento = motor.decidirMovimento(percepcao, memoria, true);

        assertFalse("MOVER_SUL".equals(movimento));
    }

    @Test
    void emBatalhaConsideraAmeacaMemorizadaMesmoQuandoSaiDoRadarDireto() {
        PerceptionResponse percepcaoAnterior = new PerceptionResponse();
        percepcaoAnterior.o_meu_estado = estado(0, 0, 40);
        percepcaoAnterior.outros_robots = Map.of("inimigo", estado(2, 0, 90));
        percepcaoAnterior.objetos_fixos = List.of(objeto(1, 0));

        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 40);
        percepcao.outros_robots = Map.of();
        percepcao.objetos_fixos = List.of(objeto(1, 0));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcaoAnterior);
        MotorHeuristico motor = new MotorHeuristico();
        motor.decidirMovimento(percepcaoAnterior, memoria, true);

        memoria.atualizar(percepcao);
        String movimento = motor.decidirMovimento(percepcao, memoria, true);

        assertTrue(List.of("MOVER_NORTE", "MOVER_SUL", "MOVER_OESTE").contains(movimento));
    }

    @Test
    void emBatalhaApanhaRecursoPertoMesmoExpostoAInimigoSuperior() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 30);
        percepcao.outros_robots = Map.of("inimigo", estado(2, 0, 90));
        percepcao.recursos_no_mundo = List.of(objeto(1, 0));
        percepcao.objetos_fixos = List.of(objeto(0, -1), objeto(0, 1));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void emBatalhaAproximaSeDeInimigoPertoComMenosEnergia() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 160);
        percepcao.outros_robots = Map.of("inimigo", estado(3, 0, 80));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void emBatalhaAtacaInimigoAdjacenteComMenosEnergia() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 160);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 80));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("ATACAR", movimento);
    }

    @Test
    void emBatalhaEvitaAtaqueQuePerdeNaSimulacaoDeTrocas() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 56);
        percepcao.outros_robots = Map.of("inimigo", estado(1, 0, 65));
        percepcao.objetos_fixos = List.of(objeto(1, -1), objeto(1, 1));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertFalse("ATACAR".equals(movimento));
    }

    @Test
    void emBatalhaDepoisDeAtaqueForaDeAlcanceAproximaAntesDeAtacarOutraVez() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 120);
        percepcao.outros_robots = Map.of("inimigo", estado(2, 0, 100));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);
        MotorHeuristico motor = new MotorHeuristico();

        assertEquals("ATACAR", motor.decidirMovimento(percepcao, memoria, true));

        motor.registarResultadoAcao("ATACAR", "{\"success\":false,\"message\":\"out of range\"}");
        String movimento = motor.decidirMovimento(percepcao, memoria, true);

        assertEquals("MOVER_ESTE", movimento);
    }

    @Test
    void emBatalhaFalhaDeAtaqueSoBloqueiaMesmoAlvo() {
        PerceptionResponse primeiraPercepcao = new PerceptionResponse();
        primeiraPercepcao.o_meu_estado = estado(0, 0, 120);
        primeiraPercepcao.outros_robots = Map.of("inimigoA", estado(2, 0, 100));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(primeiraPercepcao);
        MotorHeuristico motor = new MotorHeuristico();

        assertEquals("ATACAR", motor.decidirMovimento(primeiraPercepcao, memoria, true));
        motor.registarResultadoAcao("ATACAR", "{\"success\":false,\"message\":\"out of range\"}");

        PerceptionResponse segundaPercepcao = new PerceptionResponse();
        segundaPercepcao.o_meu_estado = estado(0, 0, 120);
        segundaPercepcao.outros_robots = Map.of("inimigoB", estado(-2, 0, 80));
        memoria.atualizar(segundaPercepcao);

        assertEquals("ATACAR", motor.decidirMovimento(segundaPercepcao, memoria, true));
    }

    @Test
    void emBatalhaAtacaInimigoEmAlcanceCurtoComEnergiaSemelhante() {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(0, 0, 120);
        percepcao.outros_robots = Map.of("inimigo", estado(2, 0, 125));

        MapaMemoria memoria = new MapaMemoria();
        memoria.atualizar(percepcao);

        String movimento = new MotorHeuristico().decidirMovimento(percepcao, memoria, true);

        assertEquals("ATACAR", movimento);
    }

    private RobotState estado(double x, double y, int energia) {
        RobotState estado = new RobotState();
        estado.x = x;
        estado.y = y;
        estado.energia = energia;
        return estado;
    }

    private PerceptionResponse percepcaoEm(double x, double y) {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(x, y, 120);
        return percepcao;
    }

    private ArenaObject objeto(double x, double y) {
        ArenaObject objeto = new ArenaObject();
        objeto.x = x;
        objeto.y = y;
        return objeto;
    }

    private PerceptionResponse percepcao(double x, double y, int energia, List<ArenaObject> paredes) {
        PerceptionResponse percepcao = new PerceptionResponse();
        percepcao.o_meu_estado = estado(x, y, energia);
        percepcao.objetos_fixos = paredes;
        return percepcao;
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
