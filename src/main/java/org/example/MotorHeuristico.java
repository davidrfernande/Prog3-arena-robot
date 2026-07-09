package org.example;

import org.example.dto.ArenaObject;
import org.example.dto.PerceptionResponse;
import org.example.dto.RobotState;
import org.example.dto.VaultInfo;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public class MotorHeuristico {
    private static final int ENERGIA_MAXIMA = 250;
    private static final int ENERGIA_RECUPERADA_POR_RECURSO = 20;
    private static final int ENERGIA_ESTIMADA_COFRE = 80;
    private static final int DANO_ATAQUE = 15;
    private static final int CUSTO_ATAQUE = 1;
    private static final int LIMITE_ENERGIA_BAIXA = 105;
    private static final int LIMITE_BATERIA_RECOLHER_RECURSO = 155;
    private static final int DISTANCIA_RECURSO_OPORTUNISTA = 4;
    private static final int DISTANCIA_INIMIGO_PERIGOSO = 3;
    private static final int DISTANCIA_INIMIGO_ATACAVEL = 4;
    private static final int DISTANCIA_ATAQUE = 2;
    private static final int ENERGIA_CRITICA_BATALHA = 45;
    private static final int ENERGIA_SOBREVIVENCIA_FINAL = 90;
    private static final int DISTANCIA_RECURSO_FUGA = 7;
    private static final int DISTANCIA_COFRE_TATICO = 5;
    private static final int VANTAGEM_ENERGIA_INIMIGO = 20;
    private static final int VANTAGEM_ENERGIA_PROPRIA = 25;
    private static final int MARGEM_ATAQUE_SEGURO = 10;
    private static final int ENERGIA_MINIMA_PARA_CACAR = 55;
    private static final int DISTANCIA_PERSEGUICAO = 5;
    private static final int RAIO_BUSCA_FRONTEIRA = 5;
    private static final int RAIO_BUSCA_FRONTEIRA_GLOBAL = 14;
    private static final int PROFUNDIDADE_SIMULACAO_COMBATE = 3;
    private static final int ENERGIA_MINIMA_APOS_TROCA = 20;
    private static final int VISITAS_POSICAO_SATURADA = 12;
    private static final int DISTANCIA_PAREDE_FECHADA = 4;
    private static final int TURNOS_MEMORIA_INIMIGO = 3;
    private static final int DISTANCIA_AMEACA_MEMORIZADA = 4;
    private static final String ACAO_ATACAR = "ATACAR";

    private final Map<String, Coordenada> posicoesAnterioresInimigos = new HashMap<>();
    private final Map<String, MemoriaInimigo> memoriaInimigos = new HashMap<>();
    private int ataquesFalhadosConsecutivos;
    private String ultimoAlvoAtaque;

    private static final List<Movimento> MOVIMENTOS = List.of(
            new Movimento("MOVER_NORTE", 0, -1),
            new Movimento("MOVER_SUL", 0, 1),
            new Movimento("MOVER_ESTE", 1, 0),
            new Movimento("MOVER_OESTE", -1, 0)
    );

    public String decidirMovimento(PerceptionResponse percepcao, MapaMemoria memoria) {
        return decidirMovimento(percepcao, memoria, false);
    }

    public String decidirMovimento(PerceptionResponse percepcao, MapaMemoria memoria, boolean modoBatalha) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return null;
        }

        RobotState estado = percepcao.o_meu_estado;
        int xAtual = (int) Math.round(estado.x);
        int yAtual = (int) Math.round(estado.y);
        Coordenada atual = new Coordenada(xAtual, yAtual);

        if (modoBatalha) {
            String movimentoBatalha = decidirAcaoBatalha(percepcao, memoria);
            if (movimentoBatalha != null) {
                return movimentoBatalha;
            }
        }

        String movimentoDireto = movimentoDiretoParaAlvo(percepcao, memoria, atual);
        if (movimentoDireto != null) {
            return movimentoDireto;
        }

        if (!modoBatalha) {
            String movimentoDescoberta = movimentoParaDescobertaVisivel(percepcao, memoria, atual);
            if (movimentoDescoberta != null) {
                return movimentoDescoberta;
            }
        }

        String movimentoDesencravar = movimentoParaDesencravarExploracao(percepcao, memoria, atual);
        if (movimentoDesencravar != null) {
            return movimentoDesencravar;
        }

        List<CandidatoMovimento> candidatos = criarCandidatosMovimento(percepcao, memoria, atual);
        return escolherMelhorMovimento(memoria, candidatos, !modoBatalha);
    }

    private List<CandidatoMovimento> criarCandidatosMovimento(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        List<CandidatoMovimento> candidatos = new ArrayList<>();
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destino = calcularDestino(atual, movimento.acao);
            if (!destinoBloqueado(percepcao, memoria, destino)
                    && !memoria.movimentoBloqueadoRecentemente(movimento.acao, destino)) {
                candidatos.add(new CandidatoMovimento(
                        movimento,
                        destino,
                        pontuarMovimento(percepcao, memoria, atual, destino, movimento.acao)
                ));
            }
        }

        return candidatos;
    }

    private String escolherMelhorMovimento(
            MapaMemoria memoria,
            List<CandidatoMovimento> candidatos,
            boolean preferirPosicoesNovas
    ) {
        return candidatos.stream()
                .max(Comparator.comparingInt(candidato ->
                        pontuacaoComPreferenciaExploracao(memoria, candidato, preferirPosicoesNovas)))
                .map(candidato -> candidato.movimento.acao)
                .orElse(null);
    }

    private String movimentoParaDesencravarExploracao(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        if (!memoria.cicloRecenteModerado()
                && memoria.visitasEm(atual) < VISITAS_POSICAO_SATURADA / 2) {
            return null;
        }

        String passo = primeiroPassoParaFronteiraGlobal(percepcao, memoria, atual);
        if (passo == null || destinoBloqueado(percepcao, memoria, calcularDestino(atual, passo))) {
            return null;
        }

        System.out.println("Exploracao: ciclo detetado. A seguir rota para fronteira global.");
        return passo;
    }

    private int pontuacaoComPreferenciaExploracao(
            MapaMemoria memoria,
            CandidatoMovimento candidato,
            boolean preferirPosicoesNovas
    ) {
        int pontuacao = candidato.pontuacao;
        if (preferirPosicoesNovas && !memoria.posicaoJaPercorrida(candidato.destino)) {
            pontuacao += 80;
        }

        return pontuacao;
    }

    public String decidirAcaoBatalha(PerceptionResponse percepcao, MapaMemoria memoria) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return null;
        }

        Coordenada atual = Coordenada.de(percepcao.o_meu_estado.x, percepcao.o_meu_estado.y);
        List<InimigoDetectado> inimigosVisiveis = inimigosVisiveis(percepcao, memoria, atual);
        List<InimigoDetectado> inimigos = inimigosRelevantes(percepcao, memoria, atual, inimigosVisiveis);

        String recursoPrioritario = movimentoParaRecursoPrioritarioBatalha(percepcao, memoria, atual, inimigos);
        if (recursoPrioritario != null) {
            System.out.println("Combate: bola de energia por perto. A recolher para negar vantagem ao adversario.");
            memorizarInimigos(percepcao);
            return recursoPrioritario;
        }

        if (inimigos.isEmpty()) {
            memorizarInimigos(percepcao);
            return null;
        }

        int minhaEnergia = percepcao.o_meu_estado.energia;
        InimigoDetectado ameaca = inimigos.stream()
                .max(Comparator.comparingInt(inimigo -> pontuarAmeaca(atual, minhaEnergia, inimigo)))
                .orElse(null);
        InimigoDetectado alvo = inimigosVisiveis.stream()
                .max(Comparator.comparingInt(inimigo -> pontuarAlvo(atual, minhaEnergia, inimigo)))
                .orElse(null);

        String curaSegura = movimentoParaCuraPrioritaria(percepcao, memoria, atual, inimigos);
        if (curaSegura != null) {
            System.out.println("Combate: cura tatica pode mudar a luta. A priorizar recurso/cofre.");
            memorizarInimigos(percepcao);
            return curaSegura;
        }

        if (ameaca != null && modoSobrevivencia(percepcao, minhaEnergia, ameaca.estado.energia,
                atual.distanciaA(ameaca.posicaoAtual))) {
            System.out.println("Combate: modo sobrevivencia ativo. A evitar confronto.");
            String acao = movimentoDeFuga(percepcao, memoria, atual, ameaca, inimigos);
            memorizarInimigos(percepcao);
            return acao;
        }

        InimigoDetectado alvoEmAlcance = melhorAlvoEmAlcance(atual, minhaEnergia, inimigosVisiveis);
        if (alvoEmAlcance != null
                && podeVoltarAAtacar(alvoEmAlcance)
                && ataqueTemValor(minhaEnergia, alvoEmAlcance)
                && temRotaDeFuga(memoria, atual)) {
            System.out.println("Combate: alvo favoravel em alcance. Energia alvo="
                    + alvoEmAlcance.estado.energia
                    + ". A atacar.");
            ultimoAlvoAtaque = alvoEmAlcance.id;
            memorizarInimigos(percepcao);
            return ACAO_ATACAR;
        }

        if (ameaca != null && deveFugir(atual, minhaEnergia, ameaca, percepcao)) {
            int distancia = atual.distanciaA(ameaca.posicaoAtual);
            System.out.println("Combate: ameaca superior a distancia "
                    + distancia
                    + ". A fugir.");
            String acao = movimentoDeFuga(percepcao, memoria, atual, ameaca, inimigos);
            memorizarInimigos(percepcao);
            return acao;
        }

        if (alvo != null && devePerseguir(atual, minhaEnergia, alvo)) {
            int distancia = atual.distanciaA(alvo.posicaoAtual);
            System.out.println("Combate: alvo vulneravel a distancia "
                    + distancia
                    + ". A perseguir.");
            String acao = movimentoDeAproximacaoSegura(percepcao, memoria, atual, alvo, inimigos);
            memorizarInimigos(percepcao);
            return acao;
        }

        memorizarInimigos(percepcao);
        return null;
    }

    public void registarResultadoAcao(String acao, String resposta) {
        if (!ACAO_ATACAR.equals(acao)) {
            return;
        }

        if (respostaIndicaFalhaAtaque(resposta)) {
            ataquesFalhadosConsecutivos++;
            System.out.println("Combate: ataque falhou. Vou aproximar antes de atacar novamente.");
            return;
        }

        ataquesFalhadosConsecutivos = 0;
        ultimoAlvoAtaque = null;
    }

    public boolean devePriorizarSobrevivencia(PerceptionResponse percepcao, MapaMemoria memoria) {
        if (percepcao == null || percepcao.o_meu_estado == null) {
            return false;
        }

        Coordenada atual = Coordenada.de(percepcao.o_meu_estado.x, percepcao.o_meu_estado.y);
        int minhaEnergia = percepcao.o_meu_estado.energia;
        return inimigosVisiveis(percepcao, memoria, atual).stream()
                .anyMatch(inimigo -> deveFugir(atual, minhaEnergia, inimigo, percepcao)
                        || modoSobrevivencia(
                        percepcao,
                        minhaEnergia,
                        inimigo.estado.energia,
                        atual.distanciaA(inimigo.posicaoAtual))
                        || perigoDeSerFinalizado(minhaEnergia, inimigo.estado.energia)
                        && atual.distanciaA(inimigo.posicaoAtual) <= DISTANCIA_ATAQUE);
    }

    private List<InimigoDetectado> inimigosVisiveis(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        if (percepcao.outros_robots == null || percepcao.outros_robots.isEmpty()) {
            return List.of();
        }

        return percepcao.outros_robots.entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .map(entry -> criarInimigoDetectado(entry.getKey(), entry.getValue()))
                .filter(inimigo -> memoria.alvoVisivel(atual, inimigo.posicaoAtual))
                .toList();
    }

    private List<InimigoDetectado> inimigosRelevantes(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            List<InimigoDetectado> visiveis
    ) {
        List<InimigoDetectado> inimigos = new ArrayList<>(visiveis);
        Set<String> idsVisiveis = new HashSet<>();
        for (InimigoDetectado inimigo : visiveis) {
            idsVisiveis.add(inimigo.id);
        }

        for (Map.Entry<String, MemoriaInimigo> entry : memoriaInimigos.entrySet()) {
            if (idsVisiveis.contains(entry.getKey())) {
                continue;
            }

            MemoriaInimigo memoriaInimigo = entry.getValue();
            if (memoriaInimigo.turnosSemVer > TURNOS_MEMORIA_INIMIGO
                    || atual.distanciaA(memoriaInimigo.posicaoAtual) > DISTANCIA_AMEACA_MEMORIZADA) {
                continue;
            }

            if (memoria.alvoVisivel(atual, memoriaInimigo.posicaoAtual)) {
                continue;
            }

            inimigos.add(criarInimigoMemorizado(entry.getKey(), memoriaInimigo));
        }

        return inimigos;
    }

    private boolean podeVoltarAAtacar(InimigoDetectado alvo) {
        return ataquesFalhadosConsecutivos == 0 || !alvo.id.equals(ultimoAlvoAtaque);
    }

    private String movimentoParaRecursoPrioritarioBatalha(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            List<InimigoDetectado> inimigos
    ) {
        ArenaObject recurso = recursoPrioritarioBatalha(percepcao, memoria, atual);
        if (recurso == null) {
            return null;
        }

        Coordenada coordenadaRecurso = Coordenada.de(recurso.x, recurso.y);
        int distanciaAtual = atual.distanciaA(coordenadaRecurso);
        if (distanciaAtual == 0) {
            return null;
        }

        return movimentosValidos(percepcao, memoria, atual).stream()
                .filter(movimento -> {
                    Coordenada destino = calcularDestino(atual, movimento.acao);
                    return destino.distanciaA(coordenadaRecurso) < distanciaAtual;
                })
                .max(Comparator.comparingInt(movimento -> {
                    Coordenada destino = calcularDestino(atual, movimento.acao);
                    int distanciaDestino = destino.distanciaA(coordenadaRecurso);
                    int pontuacao = (distanciaAtual - distanciaDestino) * 140;
                    if (distanciaDestino == 0) {
                        pontuacao += 260;
                    }

                    pontuacao += pontuarSegurancaContraInimigos(percepcao, memoria, destino, inimigos);
                    pontuacao -= memoria.visitasEm(destino) * 4;
                    return pontuacao;
                }))
                .map(movimento -> movimento.acao)
                .orElse(null);
    }

    private ArenaObject recursoPrioritarioBatalha(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        return listaSegura(percepcao.recursos_no_mundo).stream()
                .filter(recurso -> {
                    Coordenada coordenada = Coordenada.de(recurso.x, recurso.y);
                    return atual.distanciaA(coordenada) <= DISTANCIA_RECURSO_FUGA
                            && memoria.alvoVisivel(atual, coordenada);
                })
                .min(Comparator.comparingInt(recurso -> atual.distanciaA(Coordenada.de(recurso.x, recurso.y))))
                .orElse(null);
    }

    private int pontuarAmeaca(Coordenada atual, int minhaEnergia, InimigoDetectado inimigo) {
        int distancia = atual.distanciaA(inimigo.posicaoAtual);
        int deltaEnergia = inimigo.estado.energia - minhaEnergia;
        int pontuacao = Math.max(0, 7 - distancia) * 30;
        pontuacao += Math.max(0, deltaEnergia) * 3;
        pontuacao += Math.max(0, DANO_ATAQUE - inimigo.estado.energia) * -8;
        if (distancia <= DISTANCIA_ATAQUE) {
            pontuacao += 70;
        }
        if (distancia <= 1) {
            pontuacao += 45;
        }
        return pontuacao;
    }

    private int pontuarAlvo(Coordenada atual, int minhaEnergia, InimigoDetectado inimigo) {
        int distancia = atual.distanciaA(inimigo.posicaoAtual);
        int vantagemEnergia = minhaEnergia - inimigo.estado.energia;
        int ataquesParaEliminar = (int) Math.ceil(inimigo.estado.energia / (double) DANO_ATAQUE);
        int custoEstimado = ataquesParaEliminar * CUSTO_ATAQUE + Math.max(0, distancia - DISTANCIA_ATAQUE);

        int pontuacao = Math.max(0, vantagemEnergia) * 3;
        pontuacao += Math.max(0, 7 - distancia) * 18;
        pontuacao += Math.max(0, 4 - ataquesParaEliminar) * 35;
        pontuacao -= custoEstimado * 4;
        if (inimigo.estado.energia <= DANO_ATAQUE) {
            pontuacao += 140;
        }
        if (minhaEnergia < ENERGIA_MINIMA_PARA_CACAR) {
            pontuacao -= 120;
        }
        return pontuacao;
    }

    private InimigoDetectado melhorAlvoEmAlcance(
            Coordenada atual,
            int minhaEnergia,
            List<InimigoDetectado> inimigos
    ) {
        return inimigos.stream()
                .filter(inimigo -> atual.distanciaA(inimigo.posicaoAtual) <= DISTANCIA_ATAQUE)
                .filter(inimigo -> ataqueTemValor(minhaEnergia, inimigo))
                .max(Comparator.comparingInt(inimigo -> pontuarAlvo(atual, minhaEnergia, inimigo)))
                .orElse(null);
    }

    private boolean ataqueTemValor(int minhaEnergia, InimigoDetectado inimigo) {
        if (minhaEnergia <= CUSTO_ATAQUE + 1) {
            return false;
        }

        return inimigo.estado.energia <= DANO_ATAQUE
                || (minhaEnergia >= ENERGIA_MINIMA_PARA_CACAR
                && inimigo.estado.energia <= minhaEnergia + MARGEM_ATAQUE_SEGURO
                && trocaDeAtaquesContinuaFavoravel(minhaEnergia, inimigo.estado.energia));
    }

    private boolean trocaDeAtaquesContinuaFavoravel(int minhaEnergia, int energiaInimigo) {
        int minhaEnergiaSimulada = minhaEnergia;
        int energiaInimigoSimulada = energiaInimigo;

        for (int turno = 1; turno <= PROFUNDIDADE_SIMULACAO_COMBATE; turno++) {
            minhaEnergiaSimulada -= CUSTO_ATAQUE;
            energiaInimigoSimulada -= DANO_ATAQUE;
            if (energiaInimigoSimulada <= 0) {
                return minhaEnergiaSimulada > 0;
            }

            minhaEnergiaSimulada -= DANO_ATAQUE;
            if (minhaEnergiaSimulada <= ENERGIA_MINIMA_APOS_TROCA) {
                return false;
            }
        }

        return minhaEnergiaSimulada >= energiaInimigoSimulada - MARGEM_ATAQUE_SEGURO;
    }

    private boolean deveFugir(
            Coordenada atual,
            int minhaEnergia,
            InimigoDetectado inimigo,
            PerceptionResponse percepcao
    ) {
        int distancia = atual.distanciaA(inimigo.posicaoAtual);
        return distancia <= DISTANCIA_INIMIGO_PERIGOSO
                && (deveFugir(minhaEnergia, inimigo.estado.energia)
                || perigoDeSerFinalizado(minhaEnergia, inimigo.estado.energia)
                || rodeadoPorMuitosRobots(percepcao, atual));
    }

    private boolean perigoDeSerFinalizado(int minhaEnergia, int energiaInimigo) {
        return minhaEnergia <= DANO_ATAQUE * 2 && energiaInimigo >= minhaEnergia - DANO_ATAQUE;
    }

    private boolean rodeadoPorMuitosRobots(PerceptionResponse percepcao, Coordenada atual) {
        if (percepcao.outros_robots == null) {
            return false;
        }

        long inimigosPerto = percepcao.outros_robots.values().stream()
                .filter(estado -> estado != null)
                .filter(estado -> atual.distanciaA(Coordenada.de(estado.x, estado.y)) <= DISTANCIA_INIMIGO_PERIGOSO)
                .count();

        return inimigosPerto >= 2;
    }

    private String movimentoParaCuraPrioritaria(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            List<InimigoDetectado> inimigos
    ) {
        int energia = percepcao.o_meu_estado.energia;

        List<Coordenada> curas = new ArrayList<>();
        Map<Coordenada, Integer> ganhosCura = new HashMap<>();
        for (ArenaObject recurso : listaSegura(percepcao.recursos_no_mundo)) {
            Coordenada coordenada = Coordenada.de(recurso.x, recurso.y);
            if (memoria.alvoVisivel(atual, coordenada)
                    && deveUsarRecursoComoCuraTatica(percepcao, atual, coordenada, inimigos)) {
                curas.add(coordenada);
                ganhosCura.merge(coordenada, ENERGIA_RECUPERADA_POR_RECURSO, Math::max);
            }
        }

        for (VaultInfo cofre : listaSegura(percepcao.cofres_no_mundo)) {
            Coordenada coordenada = Coordenada.de(cofre.x, cofre.y);
            if (deveUsarCofreComoCuraTatica(percepcao, memoria, atual, coordenada, inimigos)) {
                curas.add(coordenada);
                ganhosCura.merge(coordenada, ENERGIA_ESTIMADA_COFRE, Math::max);
            }
        }

        if (curas.isEmpty()) {
            return null;
        }

        return movimentosValidos(percepcao, memoria, atual).stream()
                .filter(movimento -> !destinoComRiscoCriticoDeCombate(
                        percepcao,
                        memoria,
                        calcularDestino(atual, movimento.acao),
                        inimigos,
                        ganhosCura.getOrDefault(calcularDestino(atual, movimento.acao), 0)
                ))
                .max(Comparator.comparingInt(movimento -> {
                    Coordenada destino = calcularDestino(atual, movimento.acao);
                    int melhorGanhoDistancia = curas.stream()
                            .mapToInt(cura -> atual.distanciaA(cura) - destino.distanciaA(cura))
                            .max()
                            .orElse(0);
                    return melhorGanhoDistancia * 65
                            + pontuarDestinoDeCura(atual, destino, curas) * 35
                            + pontuarSegurancaContraInimigos(percepcao, memoria, destino, inimigos)
                            - memoria.visitasEm(destino) * 6;
                }))
                .map(movimento -> movimento.acao)
                .orElse(null);
    }

    private boolean destinoComRiscoCriticoDeCombate(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada destino,
            List<InimigoDetectado> inimigos,
            int ganhoCuraNoDestino
    ) {
        int minhaEnergia = Math.min(ENERGIA_MAXIMA, percepcao.o_meu_estado.energia + ganhoCuraNoDestino);
        for (InimigoDetectado inimigo : inimigos) {
            int distanciaMinima = distanciaMinimaAposMovimentoInimigo(memoria, destino, inimigo);
            boolean inimigoForte = inimigo.estado.energia > minhaEnergia;
            boolean podeSerFinalizado = perigoDeSerFinalizado(minhaEnergia, inimigo.estado.energia);

            if (distanciaMinima <= 1 && (inimigoForte || podeSerFinalizado)) {
                return true;
            }

            if (distanciaMinima <= DISTANCIA_ATAQUE
                    && (minhaEnergia <= ENERGIA_CRITICA_BATALHA || podeSerFinalizado)) {
                return true;
            }
        }

        return false;
    }

    private boolean deveUsarRecursoComoCuraTatica(
            PerceptionResponse percepcao,
            Coordenada atual,
            Coordenada recurso,
            List<InimigoDetectado> inimigos
    ) {
        int energia = percepcao.o_meu_estado.energia;
        if (!podeRecolherRecursoSemDesperdicio(energia)) {
            return false;
        }

        return energia <= LIMITE_BATERIA_RECOLHER_RECURSO
                || curaPodeVirarCombate(energia, ENERGIA_RECUPERADA_POR_RECURSO, atual.distanciaA(recurso), inimigos);
    }

    private boolean deveUsarCofreComoCuraTatica(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada cofre,
            List<InimigoDetectado> inimigos
    ) {
        if (memoria.cofreResolvido(cofre) || !memoria.alvoVisivel(atual, cofre)) {
            return false;
        }

        int energia = percepcao.o_meu_estado.energia;
        int distancia = atual.distanciaA(cofre);
        return energia <= LIMITE_BATERIA_RECOLHER_RECURSO
                || distancia <= DISTANCIA_COFRE_TATICO
                && curaPodeVirarCombate(energia, ENERGIA_ESTIMADA_COFRE, distancia, inimigos);
    }

    private boolean curaPodeVirarCombate(
            int minhaEnergia,
            int ganhoEstimado,
            int distancia,
            List<InimigoDetectado> inimigos
    ) {
        if (inimigos == null || inimigos.isEmpty()) {
            return false;
        }

        int energiaDepois = Math.min(ENERGIA_MAXIMA, minhaEnergia + ganhoEstimado);
        return inimigos.stream()
                .anyMatch(inimigo -> distancia <= DISTANCIA_RECURSO_FUGA
                        && inimigo.estado.energia > minhaEnergia
                        && energiaDepois + MARGEM_ATAQUE_SEGURO >= inimigo.estado.energia);
    }

    private int pontuarDestinoDeCura(
            Coordenada atual,
            Coordenada destino,
            List<Coordenada> curas
    ) {
        int melhorPontuacao = 0;
        for (Coordenada cura : curas) {
            int distanciaAtual = atual.distanciaA(cura);
            int distanciaDestino = destino.distanciaA(cura);
            if (distanciaDestino == 0) {
                melhorPontuacao = Math.max(melhorPontuacao, 8);
            } else if (distanciaDestino < distanciaAtual) {
                melhorPontuacao = Math.max(melhorPontuacao, 3);
            }
        }

        return melhorPontuacao;
    }

    private boolean devePerseguir(Coordenada atual, int minhaEnergia, InimigoDetectado alvo) {
        int distancia = atual.distanciaA(alvo.posicaoAtual);
        return distancia <= DISTANCIA_PERSEGUICAO
                && minhaEnergia >= ENERGIA_MINIMA_PARA_CACAR
                && minhaEnergia + VANTAGEM_ENERGIA_PROPRIA >= alvo.estado.energia;
    }

    private boolean deveFugir(int minhaEnergia, int energiaInimigo) {
        return energiaInimigo > minhaEnergia + VANTAGEM_ENERGIA_INIMIGO
                || (minhaEnergia <= ENERGIA_CRITICA_BATALHA && energiaInimigo >= minhaEnergia);
    }

    private boolean modoSobrevivencia(
            PerceptionResponse percepcao,
            int minhaEnergia,
            int energiaInimigo,
            int distancia
    ) {
        boolean fimDeJogo = percepcao.outros_robots != null && percepcao.outros_robots.size() <= 1;
        return fimDeJogo
                && minhaEnergia <= ENERGIA_SOBREVIVENCIA_FINAL
                && energiaInimigo >= minhaEnergia - MARGEM_ATAQUE_SEGURO
                && distancia <= DISTANCIA_INIMIGO_ATACAVEL;
    }

    private InimigoDetectado inimigoMaisProximo(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        if (percepcao.outros_robots == null || percepcao.outros_robots.isEmpty()) {
            return null;
        }

        return percepcao.outros_robots.entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .map(entry -> criarInimigoDetectado(entry.getKey(), entry.getValue()))
                .filter(inimigo -> memoria.alvoVisivel(atual, inimigo.posicaoAtual))
                .min(Comparator.comparingInt(inimigo -> atual.distanciaA(inimigo.posicaoAtual)))
                .orElse(null);
    }

    private InimigoDetectado criarInimigoDetectado(String id, RobotState estado) {
        Coordenada posicaoAtual = Coordenada.de(estado.x, estado.y);
        Coordenada posicaoAnterior = posicoesAnterioresInimigos.get(id);
        Coordenada posicaoPrevista = posicaoAtual;
        if (posicaoAnterior != null) {
            int dx = posicaoAtual.getX() - posicaoAnterior.getX();
            int dy = posicaoAtual.getY() - posicaoAnterior.getY();
            posicaoPrevista = new Coordenada(posicaoAtual.getX() + dx, posicaoAtual.getY() + dy);
        }

        return new InimigoDetectado(id, estado, posicaoAtual, posicaoPrevista);
    }

    private InimigoDetectado criarInimigoMemorizado(String id, MemoriaInimigo memoria) {
        Coordenada posicaoPrevista = memoria.posicaoAtual;
        if (memoria.posicaoAnterior != null) {
            int dx = memoria.posicaoAtual.getX() - memoria.posicaoAnterior.getX();
            int dy = memoria.posicaoAtual.getY() - memoria.posicaoAnterior.getY();
            posicaoPrevista = new Coordenada(memoria.posicaoAtual.getX() + dx, memoria.posicaoAtual.getY() + dy);
        }

        RobotState estado = new RobotState();
        estado.x = memoria.posicaoAtual.getX();
        estado.y = memoria.posicaoAtual.getY();
        estado.energia = memoria.energia;
        estado.cor = memoria.cor;
        return new InimigoDetectado(id, estado, memoria.posicaoAtual, posicaoPrevista);
    }

    private void memorizarInimigos(PerceptionResponse percepcao) {
        for (MemoriaInimigo memoria : memoriaInimigos.values()) {
            memoria.turnosSemVer++;
        }

        if (percepcao.outros_robots == null) {
            limparInimigosEsquecidos();
            return;
        }

        for (Map.Entry<String, RobotState> entry : percepcao.outros_robots.entrySet()) {
            RobotState inimigo = entry.getValue();
            if (inimigo != null) {
                String id = entry.getKey();
                Coordenada posicaoAtual = Coordenada.de(inimigo.x, inimigo.y);
                Coordenada posicaoAnterior = posicoesAnterioresInimigos.get(id);
                posicoesAnterioresInimigos.put(id, posicaoAtual);
                memoriaInimigos.put(id, new MemoriaInimigo(
                        posicaoAtual,
                        posicaoAnterior,
                        inimigo.energia,
                        inimigo.cor,
                        0
                ));
            }
        }

        limparInimigosEsquecidos();
    }

    private void limparInimigosEsquecidos() {
        Set<String> esquecidos = new HashSet<>();
        for (Map.Entry<String, MemoriaInimigo> entry : memoriaInimigos.entrySet()) {
            if (entry.getValue().turnosSemVer > TURNOS_MEMORIA_INIMIGO) {
                esquecidos.add(entry.getKey());
            }
        }

        for (String id : esquecidos) {
            memoriaInimigos.remove(id);
            posicoesAnterioresInimigos.remove(id);
            if (id.equals(ultimoAlvoAtaque)) {
                ataquesFalhadosConsecutivos = 0;
                ultimoAlvoAtaque = null;
            }
        }
    }

    private String movimentoQueMaximizaDistancia(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada posicaoInimigo
    ) {
        return movimentosValidos(percepcao, memoria, atual).stream()
                .max(Comparator
                        .comparingInt((Movimento movimento) ->
                                calcularDestino(atual, movimento.acao).distanciaA(posicaoInimigo))
                        .thenComparingInt(movimento ->
                                -memoria.visitasEm(calcularDestino(atual, movimento.acao))))
                .map(movimento -> movimento.acao)
                .orElse(null);
    }

    private String movimentoDeFuga(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            InimigoDetectado inimigo
    ) {
        return movimentoDeFuga(percepcao, memoria, atual, inimigo, List.of(inimigo));
    }

    private String movimentoDeFuga(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            InimigoDetectado inimigo,
            List<InimigoDetectado> inimigos
    ) {
        return movimentosValidos(percepcao, memoria, atual).stream()
                .max(Comparator.comparingInt(movimento ->
                        pontuarFuga(percepcao, memoria, atual, calcularDestino(atual, movimento.acao), movimento.acao, inimigo)
                                + pontuarSegurancaContraInimigos(percepcao, memoria, calcularDestino(atual, movimento.acao), inimigos)))
                .map(movimento -> movimento.acao)
                .orElseGet(() -> movimentoQueMaximizaDistancia(percepcao, memoria, atual, inimigo.posicaoAtual));
    }

    private int pontuarSegurancaContraInimigos(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada destino,
            List<InimigoDetectado> inimigos
    ) {
        int saidas = percepcao == null ? saidasLivres(memoria, destino) : saidasLivres(percepcao, memoria, destino);
        int paredes = MOVIMENTOS.size() - saidas;
        int pontuacao = saidas * 28;
        pontuacao -= paredes * 20;

        for (InimigoDetectado inimigo : inimigos) {
            int distanciaAtual = destino.distanciaA(inimigo.posicaoAtual);
            int distanciaPrevista = destino.distanciaA(inimigo.posicaoPrevista);
            int energiaInimigo = inimigo.estado.energia;

            pontuacao += Math.min(5, distanciaAtual) * 18;
            pontuacao += Math.min(5, distanciaPrevista) * 12;
            if (distanciaAtual <= 1) {
                pontuacao -= 160;
            } else if (distanciaAtual <= DISTANCIA_ATAQUE) {
                pontuacao -= 80;
            }
            if (distanciaPrevista <= DISTANCIA_ATAQUE) {
                pontuacao -= 70;
            }
            if (energiaInimigo <= DANO_ATAQUE && distanciaAtual <= DISTANCIA_ATAQUE) {
                pontuacao += 45;
            }

            pontuacao += pontuarRiscoProximoTurno(memoria, destino, inimigo);
        }

        return pontuacao;
    }

    private int pontuarRiscoProximoTurno(
            MapaMemoria memoria,
            Coordenada destino,
            InimigoDetectado inimigo
    ) {
        int menorDistanciaPossivel = distanciaMinimaAposMovimentoInimigo(memoria, destino, inimigo);
        int pontuacao = 0;

        if (menorDistanciaPossivel <= 1) {
            pontuacao -= 120;
        } else if (menorDistanciaPossivel <= DISTANCIA_ATAQUE) {
            pontuacao -= 70;
        } else if (menorDistanciaPossivel <= DISTANCIA_INIMIGO_PERIGOSO) {
            pontuacao -= 25;
        }

        if (temSaidaQueAumentaDistancia(memoria, destino, inimigo.posicaoPrevista)) {
            pontuacao += 35;
        } else {
            pontuacao -= 45;
        }

        return pontuacao;
    }

    private int distanciaMinimaAposMovimentoInimigo(
            MapaMemoria memoria,
            Coordenada meuDestino,
            InimigoDetectado inimigo
    ) {
        int menorDistancia = meuDestino.distanciaA(inimigo.posicaoPrevista);
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destinoInimigo = calcularDestino(inimigo.posicaoAtual, movimento.acao);
            if (memoria.existeParedeEm(destinoInimigo.getX(), destinoInimigo.getY())) {
                continue;
            }

            menorDistancia = Math.min(menorDistancia, meuDestino.distanciaA(destinoInimigo));
        }

        return menorDistancia;
    }

    private boolean temSaidaQueAumentaDistancia(
            MapaMemoria memoria,
            Coordenada origem,
            Coordenada ameaca
    ) {
        int distanciaAtual = origem.distanciaA(ameaca);
        for (Movimento movimento : movimentosValidos(memoria, origem)) {
            Coordenada destino = calcularDestino(origem, movimento.acao);
            if (destino.distanciaA(ameaca) > distanciaAtual) {
                return true;
            }
        }

        return false;
    }

    private int pontuarFuga(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino,
            String acao,
            InimigoDetectado inimigo
    ) {
        int pontuacao = 0;
        int distanciaAtual = atual.distanciaA(inimigo.posicaoAtual);
        int distanciaDestino = destino.distanciaA(inimigo.posicaoAtual);
        int distanciaPrevista = destino.distanciaA(inimigo.posicaoPrevista);

        pontuacao += distanciaDestino * 45;
        pontuacao += distanciaPrevista * 25;
        pontuacao += Math.max(0, distanciaDestino - distanciaAtual) * 40;
        pontuacao += saidasLivres(memoria, destino) * 35;
        pontuacao -= paredesAdjacentes(memoria, destino) * 28;
        pontuacao -= memoria.visitasEm(destino) * 10;

        if (memoria.visitadaRecentemente(destino)) {
            pontuacao -= 30;
        }
        if (movimentoInverso(acao, memoria.ultimaAcao())) {
            pontuacao -= 12;
        }
        if (distanciaDestino <= DISTANCIA_ATAQUE) {
            pontuacao -= 85;
        }
        if (distanciaPrevista <= DISTANCIA_ATAQUE) {
            pontuacao -= 70;
        }

        ArenaObject recurso = encontrarRecursoMaisProximo(percepcao, memoria, atual);
        if (recurso != null && deveFugirParaRecurso(percepcao, atual, recurso)) {
            Coordenada coordenadaRecurso = Coordenada.de(recurso.x, recurso.y);
            int distanciaRecursoAtual = atual.distanciaA(coordenadaRecurso);
            int distanciaRecursoDestino = destino.distanciaA(coordenadaRecurso);
            pontuacao += Math.max(-2, distanciaRecursoAtual - distanciaRecursoDestino) * 45;
            if (distanciaRecursoDestino == 0) {
                pontuacao += 130;
            }
        }

        VaultInfo cofre = encontrarCofreTaticoMaisProximo(percepcao, memoria, atual, List.of(inimigo));
        if (cofre != null) {
            Coordenada coordenadaCofre = Coordenada.de(cofre.x, cofre.y);
            int distanciaCofreAtual = atual.distanciaA(coordenadaCofre);
            int distanciaCofreDestino = destino.distanciaA(coordenadaCofre);
            pontuacao += Math.max(-2, distanciaCofreAtual - distanciaCofreDestino) * 55;
            if (distanciaCofreDestino == 0) {
                pontuacao += 170;
            }
        }

        return pontuacao;
    }

    private String movimentoQueMinimizaDistancia(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada posicaoInimigo
    ) {
        return movimentosValidos(percepcao, memoria, atual).stream()
                .min(Comparator
                        .comparingInt((Movimento movimento) ->
                                calcularDestino(atual, movimento.acao).distanciaA(posicaoInimigo))
                        .thenComparingInt(movimento ->
                                memoria.visitasEm(calcularDestino(atual, movimento.acao))))
                .map(movimento -> movimento.acao)
                .orElse(null);
    }

    private String movimentoDeAproximacaoSegura(
            MapaMemoria memoria,
            Coordenada atual,
            InimigoDetectado inimigo
    ) {
        return movimentoDeAproximacaoSegura(null, memoria, atual, inimigo, List.of(inimigo));
    }

    private String movimentoDeAproximacaoSegura(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            InimigoDetectado inimigo,
            List<InimigoDetectado> inimigos
    ) {
        return movimentosValidos(percepcao, memoria, atual).stream()
                .filter(movimento -> {
                    Coordenada destino = calcularDestino(atual, movimento.acao);
                    return destino.distanciaA(inimigo.posicaoPrevista) > 0
                            && destino.distanciaA(inimigo.posicaoAtual) <= atual.distanciaA(inimigo.posicaoAtual);
                })
                .max(Comparator.comparingInt(movimento -> {
                    Coordenada destino = calcularDestino(atual, movimento.acao);
                    int distanciaAtual = atual.distanciaA(inimigo.posicaoAtual);
                    int distanciaDestino = destino.distanciaA(inimigo.posicaoAtual);
                    int ganhoAproximacao = distanciaAtual - distanciaDestino;
                    int pontuacao = ganhoAproximacao * 95;
                    pontuacao += pontuarSegurancaContraInimigos(percepcao, memoria, destino, inimigos);
                    int saidas = percepcao == null ? saidasLivres(memoria, destino) : saidasLivres(percepcao, memoria, destino);
                    pontuacao += saidas >= 2 ? 35 : -55;
                    pontuacao -= memoria.visitasEm(destino) * 8;

                    if (percepcao != null) {
                        ArenaObject recurso = encontrarRecursoMaisProximo(percepcao, memoria, atual);
                        if (recurso != null && percepcao.o_meu_estado.energia <= LIMITE_BATERIA_RECOLHER_RECURSO) {
                            Coordenada coordenadaRecurso = Coordenada.de(recurso.x, recurso.y);
                            pontuacao += (atual.distanciaA(coordenadaRecurso)
                                    - destino.distanciaA(coordenadaRecurso)) * 25;
                        }
                    }

                    return pontuacao;
                }))
                .map(movimento -> movimento.acao)
                .orElseGet(() -> movimentoQueMinimizaDistancia(percepcao, memoria, atual, inimigo.posicaoAtual));
    }

    private boolean temRotaDeFuga(MapaMemoria memoria, Coordenada atual) {
        return saidasLivres(memoria, atual) >= 2;
    }

    private int saidasLivres(MapaMemoria memoria, Coordenada coordenada) {
        int saidas = 0;
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destino = calcularDestino(coordenada, movimento.acao);
            if (!memoria.existeParedeEm(destino.getX(), destino.getY())) {
                saidas++;
            }
        }
        return saidas;
    }

    private int saidasLivres(PerceptionResponse percepcao, MapaMemoria memoria, Coordenada coordenada) {
        int saidas = 0;
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destino = calcularDestino(coordenada, movimento.acao);
            if (!destinoBloqueado(percepcao, memoria, destino)) {
                saidas++;
            }
        }
        return saidas;
    }

    private int paredesAdjacentes(MapaMemoria memoria, Coordenada coordenada) {
        return MOVIMENTOS.size() - saidasLivres(memoria, coordenada);
    }

    private int paredesAdjacentes(PerceptionResponse percepcao, MapaMemoria memoria, Coordenada coordenada) {
        return MOVIMENTOS.size() - saidasLivres(percepcao, memoria, coordenada);
    }

    private boolean temObjetivoEm(PerceptionResponse percepcao, MapaMemoria memoria, Coordenada destino) {
        for (VaultInfo cofre : listaSegura(percepcao.cofres_no_mundo)) {
            Coordenada coordenada = Coordenada.de(cofre.x, cofre.y);
            if (destino.equals(coordenada) && !memoria.cofreResolvido(coordenada)) {
                return true;
            }
        }

        for (ArenaObject recurso : listaSegura(percepcao.recursos_no_mundo)) {
            if (destino.equals(Coordenada.de(recurso.x, recurso.y))
                    && deveRecolherRecurso(percepcao, memoria, destino, recurso)) {
                return true;
            }
        }

        return false;
    }

    private boolean deveFugirParaRecurso(
            PerceptionResponse percepcao,
            Coordenada atual,
            ArenaObject recurso
    ) {
        int energia = percepcao.o_meu_estado.energia;
        return energia <= LIMITE_BATERIA_RECOLHER_RECURSO
                && atual.distanciaA(Coordenada.de(recurso.x, recurso.y)) <= DISTANCIA_RECURSO_FUGA
                && podeRecolherRecursoSemDesperdicio(energia);
    }

    private VaultInfo encontrarCofreTaticoMaisProximo(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            List<InimigoDetectado> inimigos
    ) {
        return listaSegura(percepcao.cofres_no_mundo).stream()
                .filter(cofre -> deveUsarCofreComoCuraTatica(
                        percepcao,
                        memoria,
                        atual,
                        Coordenada.de(cofre.x, cofre.y),
                        inimigos))
                .min(Comparator.comparingInt(cofre -> atual.distanciaA(Coordenada.de(cofre.x, cofre.y))))
                .orElse(null);
    }

    private boolean respostaIndicaFalhaAtaque(String resposta) {
        if (resposta == null || resposta.isBlank()) {
            return false;
        }

        String normalizada = resposta.toLowerCase();
        return normalizada.contains("\"success\":false")
                || normalizada.contains("\"ok\":false")
                || normalizada.contains("out of range")
                || normalizada.contains("fora de alcance")
                || normalizada.contains("falhou")
                || normalizada.contains("failed")
                || normalizada.contains("invalid")
                || normalizada.contains("invalido")
                || normalizada.contains("inválido");
    }

    private List<Movimento> movimentosValidos(MapaMemoria memoria, Coordenada atual) {
        List<Movimento> movimentosValidos = new ArrayList<>();
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destino = calcularDestino(atual, movimento.acao);
            if (!memoria.existeParedeEm(destino.getX(), destino.getY())) {
                movimentosValidos.add(movimento);
            }
        }

        return movimentosValidos;
    }

    private List<Movimento> movimentosValidos(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        if (percepcao == null) {
            return movimentosValidos(memoria, atual);
        }

        List<Movimento> movimentosValidos = new ArrayList<>();
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destino = calcularDestino(atual, movimento.acao);
            if (!destinoBloqueado(percepcao, memoria, destino)) {
                movimentosValidos.add(movimento);
            }
        }

        return movimentosValidos;
    }

    private String movimentoDiretoParaAlvo(PerceptionResponse percepcao, MapaMemoria memoria, Coordenada atual) {
        Coordenada alvo = escolherAlvoVisivel(percepcao, memoria, atual);
        if (alvo == null || alvo.equals(atual)) {
            return null;
        }

        String acao = primeiroPassoPara(percepcao, memoria, atual, alvo);
        if (deveEvitarMovimentoDireto(memoria, atual, acao)) {
            return null;
        }

        return acao;
    }

    private String movimentoParaDescobertaVisivel(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada origem
    ) {
        Set<Coordenada> bloqueadas = coordenadasBloqueadas(percepcao, memoria);
        Queue<Coordenada> fronteira = new ArrayDeque<>();
        Set<Coordenada> visitadas = new HashSet<>();
        Map<Coordenada, Coordenada> anterior = new HashMap<>();
        Map<Coordenada, String> acaoAnterior = new HashMap<>();
        Map<Coordenada, Integer> distancia = new HashMap<>();

        Coordenada melhorAlvo = null;
        int melhorPontuacao = Integer.MIN_VALUE;

        fronteira.add(origem);
        visitadas.add(origem);
        distancia.put(origem, 0);

        while (!fronteira.isEmpty()) {
            Coordenada atual = fronteira.poll();
            int distanciaAtual = distancia.getOrDefault(atual, 0);

            if (!atual.equals(origem)
                    && !memoria.posicaoJaPercorrida(atual)
                    && !bloqueadas.contains(atual)
                    && memoria.alvoVisivel(origem, atual)
                    && alvoDescobertaUtil(percepcao, memoria, origem, atual)) {
                int pontuacao = pontuarAlvoDescoberta(percepcao, memoria, origem, atual, distanciaAtual);
                if (pontuacao > melhorPontuacao) {
                    melhorPontuacao = pontuacao;
                    melhorAlvo = atual;
                }
            }

            if (distanciaAtual >= RAIO_BUSCA_FRONTEIRA) {
                continue;
            }

            for (Movimento movimento : MOVIMENTOS) {
                Coordenada proxima = calcularDestino(atual, movimento.acao);
                if (visitadas.contains(proxima) || bloqueadas.contains(proxima)) {
                    continue;
                }

                if (atual.equals(origem) && memoria.movimentoBloqueadoRecentemente(movimento.acao, proxima)) {
                    continue;
                }

                if (!memoria.dentroDoRaioRadar(origem, proxima) || !memoria.alvoVisivel(origem, proxima)) {
                    continue;
                }

                visitadas.add(proxima);
                anterior.put(proxima, atual);
                acaoAnterior.put(proxima, movimento.acao);
                distancia.put(proxima, distanciaAtual + 1);
                fronteira.add(proxima);
            }
        }

        if (melhorAlvo == null) {
            return null;
        }

        return reconstruirPrimeiraAcao(origem, melhorAlvo, anterior, acaoAnterior);
    }

    private boolean alvoDescobertaUtil(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada origem,
            Coordenada alvo
    ) {
        return !memoria.observada(alvo)
                || contarVizinhosNaoPercorridos(percepcao, memoria, alvo) > 0
                || contarVizinhosExploraveis(percepcao, memoria, origem, alvo) > 0;
    }

    private int pontuarAlvoDescoberta(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada origem,
            Coordenada alvo,
            int distancia
    ) {
        int pontuacao = 220 - distancia * 18;
        pontuacao += contarVizinhosNaoPercorridos(percepcao, memoria, alvo) * 45;
        pontuacao += contarVizinhosExploraveis(percepcao, memoria, origem, alvo) * 25;

        if (!memoria.observada(alvo)) {
            pontuacao += 80;
        }
        if (distancia == 1) {
            pontuacao += 25;
        }
        if (memoria.cicloRecenteIntenso()) {
            pontuacao += Math.max(0, distancia - 1) * 20;
        }

        pontuacao -= memoria.visitasEm(alvo) * 35;
        pontuacao -= memoria.ocorrenciasRecentes(alvo) * 90;
        return pontuacao;
    }

    private int contarVizinhosNaoPercorridos(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada centro
    ) {
        int total = 0;
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada vizinho = calcularDestino(centro, movimento.acao);
            if (!memoria.posicaoJaPercorrida(vizinho)
                    && !destinoBloqueado(percepcao, memoria, vizinho)) {
                total++;
            }
        }

        return total;
    }

    private Coordenada escolherAlvoVisivel(PerceptionResponse percepcao, MapaMemoria memoria, Coordenada atual) {
        Coordenada melhorAlvo = null;
        int menorDistancia = Integer.MAX_VALUE;

        for (VaultInfo cofre : listaSegura(percepcao.cofres_no_mundo)) {
            Coordenada coordenada = Coordenada.de(cofre.x, cofre.y);
            if (memoria.cofreResolvido(coordenada) || !memoria.alvoVisivel(atual, coordenada)) {
                continue;
            }

            int distancia = atual.distanciaA(coordenada);
            if (distancia < menorDistancia) {
                menorDistancia = distancia;
                melhorAlvo = coordenada;
            }
        }

        for (ArenaObject recurso : listaSegura(percepcao.recursos_no_mundo)) {
            Coordenada coordenada = Coordenada.de(recurso.x, recurso.y);
            if (!memoria.alvoVisivel(atual, coordenada)
                    || !deveRecolherRecurso(percepcao, memoria, atual, recurso)) {
                continue;
            }

            int distancia = atual.distanciaA(coordenada);
            if (distancia < menorDistancia) {
                menorDistancia = distancia;
                melhorAlvo = coordenada;
            }
        }

        return melhorAlvo;
    }

    private boolean devePriorizarRecursoSobreCofre(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            ArenaObject recurso,
            VaultInfo cofre
    ) {
        if (!deveRecolherRecurso(percepcao, memoria, atual, recurso)) {
            return false;
        }

        int energia = percepcao.o_meu_estado.energia;
        if (cofre == null) {
            return energia <= LIMITE_ENERGIA_BAIXA;
        }

        Coordenada coordenadaRecurso = Coordenada.de(recurso.x, recurso.y);
        Coordenada coordenadaCofre = Coordenada.de(cofre.x, cofre.y);
        int distanciaRecurso = atual.distanciaA(coordenadaRecurso);
        int distanciaCofre = atual.distanciaA(coordenadaCofre);
        if (energia <= LIMITE_ENERGIA_BAIXA) {
            return distanciaCofre > 1;
        }

        return energia <= LIMITE_BATERIA_RECOLHER_RECURSO
                && distanciaRecurso <= 2
                && distanciaCofre > distanciaRecurso + 2;
    }

    private boolean deveRecolherRecurso(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            ArenaObject recurso
    ) {
        if (recurso == null) {
            return false;
        }

        int energia = percepcao.o_meu_estado.energia;
        if (!podeRecolherRecursoSemDesperdicio(energia)) {
            return false;
        }

        int distancia = atual.distanciaA(Coordenada.de(recurso.x, recurso.y));
        return energia <= LIMITE_BATERIA_RECOLHER_RECURSO
                || (energia < 195 && distancia <= DISTANCIA_RECURSO_OPORTUNISTA);
    }

    private String primeiroPassoPara(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada origem,
            Coordenada alvo
    ) {
        Set<Coordenada> bloqueadas = coordenadasBloqueadas(percepcao, memoria);
        Queue<Coordenada> fronteira = new ArrayDeque<>();
        Set<Coordenada> visitadas = new HashSet<>();
        Map<Coordenada, Coordenada> anterior = new HashMap<>();
        Map<Coordenada, String> acaoAnterior = new HashMap<>();

        fronteira.add(origem);
        visitadas.add(origem);

        while (!fronteira.isEmpty()) {
            Coordenada atual = fronteira.poll();
            if (atual.equals(alvo)) {
                return reconstruirPrimeiraAcao(origem, alvo, anterior, acaoAnterior);
            }

            for (Movimento movimento : MOVIMENTOS) {
                Coordenada proxima = new Coordenada(
                        atual.getX() + movimento.dx,
                        atual.getY() + movimento.dy
                );

                if (visitadas.contains(proxima) || bloqueadas.contains(proxima)) {
                    continue;
                }

                if (foraDaAreaVisivel(percepcao, proxima, origem, alvo)) {
                    continue;
                }

                visitadas.add(proxima);
                anterior.put(proxima, atual);
                acaoAnterior.put(proxima, movimento.acao);
                fronteira.add(proxima);
            }
        }

        return null;
    }

    private String reconstruirPrimeiraAcao(
            Coordenada origem,
            Coordenada alvo,
            Map<Coordenada, Coordenada> anterior,
            Map<Coordenada, String> acaoAnterior
    ) {
        Coordenada passo = alvo;
        Coordenada anteriorPasso = anterior.get(passo);

        while (anteriorPasso != null && !anteriorPasso.equals(origem)) {
            passo = anteriorPasso;
            anteriorPasso = anterior.get(passo);
        }

        return acaoAnterior.get(passo);
    }

    private Set<Coordenada> coordenadasBloqueadas(PerceptionResponse percepcao, MapaMemoria memoria) {
        Set<Coordenada> bloqueadas = new HashSet<>();
        bloqueadas.addAll(memoria.paredesConhecidas());

        for (ArenaObject objeto : listaSegura(percepcao.objetos_fixos)) {
            bloqueadas.add(Coordenada.de(objeto.x, objeto.y));
        }

        for (VaultInfo cofre : listaSegura(percepcao.cofres_no_mundo)) {
            Coordenada coordenada = Coordenada.de(cofre.x, cofre.y);
            if (memoria.cofreResolvido(coordenada)) {
                bloqueadas.add(coordenada);
            }
        }

        return bloqueadas;
    }

    private boolean destinoBloqueado(PerceptionResponse percepcao, MapaMemoria memoria, Coordenada destino) {
        if (memoria.existeParedeEm(destino.getX(), destino.getY())) {
            return true;
        }

        return coordenadasBloqueadas(percepcao, memoria).contains(destino);
    }

    private boolean foraDaAreaVisivel(
            PerceptionResponse percepcao,
            Coordenada coordenada,
            Coordenada origem,
            Coordenada alvo
    ) {
        Limites limites = calcularLimites(percepcao, origem, alvo);
        return coordenada.getX() < limites.minX
                || coordenada.getX() > limites.maxX
                || coordenada.getY() < limites.minY
                || coordenada.getY() > limites.maxY;
    }

    private Limites calcularLimites(PerceptionResponse percepcao, Coordenada origem, Coordenada alvo) {
        int minX = Math.min(origem.getX(), alvo.getX()) - 2;
        int maxX = Math.max(origem.getX(), alvo.getX()) + 2;
        int minY = Math.min(origem.getY(), alvo.getY()) - 2;
        int maxY = Math.max(origem.getY(), alvo.getY()) + 2;

        for (ArenaObject objeto : listaSegura(percepcao.objetos_fixos)) {
            Coordenada coordenada = Coordenada.de(objeto.x, objeto.y);
            minX = Math.min(minX, coordenada.getX() - 1);
            maxX = Math.max(maxX, coordenada.getX() + 1);
            minY = Math.min(minY, coordenada.getY() - 1);
            maxY = Math.max(maxY, coordenada.getY() + 1);
        }

        return new Limites(minX, maxX, minY, maxY);
    }

    private int pontuarMovimento(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino,
            String acao
    ) {
        int pontuacao = 0;
        int visitasDestino = memoria.visitasEm(destino);

        if (memoria.movimentoBloqueadoRecentemente(acao, destino)) {
            pontuacao -= 80;
        }

        pontuacao += Math.max(0, 20 - visitasDestino * 8);

        if (visitasDestino == 0) {
            pontuacao += 40;
        } else if (visitasDestino <= 2) {
            pontuacao += 20;
        }

        if (memoria.visitadaRecentemente(destino)) {
            pontuacao -= 50;
        }

        pontuacao -= memoria.ocorrenciasRecentes(destino) * 55;
        if (memoria.cicloRecenteIntenso()) {
            pontuacao -= memoria.ocorrenciasRecentes(destino) * 85;
            pontuacao -= visitasDestino * 3;
        }

        pontuacao -= memoria.repeticoesRecentes(acao) * 12;
        if (acao.equals(memoria.ultimaAcao())) {
            pontuacao -= 18;
        }
        if (movimentoInverso(acao, memoria.ultimaAcao())) {
            pontuacao -= 60;
        }

        pontuacao += pontuarFronteiraExploracao(percepcao, memoria, atual, destino, acao);
        pontuacao += pontuarParedeFrontalFechada(percepcao, memoria, atual, acao);
        pontuacao += pontuarSaidaDeCiclo(percepcao, memoria, atual, destino);
        pontuacao += saidasLivres(percepcao, memoria, destino) * 10;
        pontuacao -= paredesAdjacentes(percepcao, memoria, destino) * 8;
        pontuacao += pontuarAfastamentoCofreAberto(percepcao, memoria, atual, destino);
        pontuacao += pontuarAfastamentoCofreFalhado(memoria, atual, destino);
        pontuacao += pontuarRecursos(percepcao, memoria, atual, destino);
        pontuacao += pontuarCofres(percepcao, memoria, atual, destino);

        return pontuacao;
    }

    private int pontuarParedeFrontalFechada(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            String acao
    ) {
        Movimento movimento = movimentoPorAcao(acao);
        if (movimento == null) {
            return 0;
        }

        int distanciaParede = distanciaAteParedeFrontal(percepcao, memoria, atual, movimento);
        if (distanciaParede <= 1 || distanciaParede > DISTANCIA_PAREDE_FECHADA) {
            return 0;
        }

        Coordenada parede = new Coordenada(
                atual.getX() + movimento.dx * distanciaParede,
                atual.getY() + movimento.dy * distanciaParede
        );
        if (!paredeContinua(percepcao, memoria, parede, movimento)) {
            return 0;
        }

        if (existeObjetivoAntesDaParede(percepcao, memoria, atual, movimento, distanciaParede)) {
            return 0;
        }

        return -140 - (DISTANCIA_PAREDE_FECHADA - distanciaParede) * 35;
    }

    private int pontuarSaidaDeCiclo(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino
    ) {
        int pontuacao = 0;
        int visitasDestino = memoria.visitasEm(destino);
        int saidasDestino = saidasLivres(percepcao, memoria, destino);

        if (memoria.cicloRecenteIntenso() && memoria.ocorrenciasRecentes(destino) == 0) {
            pontuacao += 180;
        }

        if (memoria.visitasEm(atual) >= VISITAS_POSICAO_SATURADA
                && visitasDestino < memoria.visitasEm(atual)) {
            pontuacao += Math.min(120, (memoria.visitasEm(atual) - visitasDestino) * 3);
        }

        if (!temObjetivoEm(percepcao, memoria, destino) && saidasDestino <= 1) {
            pontuacao -= 160;
        } else if (!temObjetivoEm(percepcao, memoria, destino) && saidasDestino == 2
                && visitasDestino >= VISITAS_POSICAO_SATURADA) {
            pontuacao -= 70;
        }

        return pontuacao;
    }

    private int pontuarFronteiraExploracao(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino,
            String acao
    ) {
        if (destinoBloqueado(percepcao, memoria, destino)) {
            return -1000;
        }

        int vizinhosNovos = contarVizinhosExploraveis(percepcao, memoria, atual, destino);
        int pontuacao = vizinhosNovos * 35;

        if (vizinhosNovos >= 2) {
            pontuacao += 30;
        }

        if (memoria.visitasEm(destino) == 0) {
            if (casaNovaUtil(percepcao, memoria, atual, destino)) {
                pontuacao += 45;
            } else {
                pontuacao -= 70;
            }
        }

        String passoParaFronteira = primeiroPassoParaFronteira(percepcao, memoria, atual);
        if (acao.equals(passoParaFronteira)) {
            pontuacao += 85;
        }

        return pontuacao;
    }

    private int contarVizinhosExploraveis(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada origem,
            Coordenada centro
    ) {
        int total = 0;
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada vizinho = calcularDestino(centro, movimento.acao);
            if (!memoria.observada(vizinho)
                    && !destinoBloqueado(percepcao, memoria, vizinho)) {
                total++;
            }
        }

        return total;
    }

    private boolean casaNovaUtil(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada origem,
            Coordenada destino
    ) {
        if (destinoBloqueado(percepcao, memoria, destino)) {
            return false;
        }

        if (!memoria.observada(destino)) {
            return true;
        }

        for (VaultInfo cofre : listaSegura(percepcao.cofres_no_mundo)) {
            Coordenada coordenada = Coordenada.de(cofre.x, cofre.y);
            if (!memoria.cofreResolvido(coordenada) && destino.equals(coordenada)) {
                return true;
            }
        }

        for (ArenaObject recurso : listaSegura(percepcao.recursos_no_mundo)) {
            if (destino.equals(Coordenada.de(recurso.x, recurso.y))
                    && deveRecolherRecurso(percepcao, memoria, origem, recurso)) {
                return true;
            }
        }

        for (Movimento movimento : MOVIMENTOS) {
            Coordenada vizinho = calcularDestino(destino, movimento.acao);
            if (vizinho.equals(origem)) {
                continue;
            }

            if (!memoria.observada(vizinho)
                    && !destinoBloqueado(percepcao, memoria, vizinho)) {
                return true;
            }
        }

        return false;
    }

    private String primeiroPassoParaFronteira(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada origem
    ) {
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada destino = calcularDestino(origem, movimento.acao);
            if (!memoria.observada(destino)
                    && memoria.dentroDoRaioRadar(origem, destino)
                    && casaNovaUtil(percepcao, memoria, origem, destino)) {
                return movimento.acao;
            }
        }

        Set<Coordenada> bloqueadas = coordenadasBloqueadas(percepcao, memoria);
        Queue<Coordenada> fronteira = new ArrayDeque<>();
        Set<Coordenada> visitadas = new HashSet<>();
        Map<Coordenada, Coordenada> anterior = new HashMap<>();
        Map<Coordenada, String> acaoAnterior = new HashMap<>();

        fronteira.add(origem);
        visitadas.add(origem);

        while (!fronteira.isEmpty()) {
            Coordenada atual = fronteira.poll();
            if (!atual.equals(origem)
                    && !memoria.observada(atual)
                    && casaNovaUtil(percepcao, memoria, origem, atual)) {
                return reconstruirPrimeiraAcao(origem, atual, anterior, acaoAnterior);
            }

            if (!atual.equals(origem)
                    && contarVizinhosExploraveis(percepcao, memoria, origem, atual) > 0) {
                return reconstruirPrimeiraAcao(origem, atual, anterior, acaoAnterior);
            }

            for (Movimento movimento : MOVIMENTOS) {
                Coordenada proxima = calcularDestino(atual, movimento.acao);
                if (visitadas.contains(proxima) || bloqueadas.contains(proxima)) {
                    continue;
                }

                if (!memoria.dentroDoRaioRadar(origem, proxima)
                        || origem.distanciaA(proxima) > RAIO_BUSCA_FRONTEIRA) {
                    continue;
                }

                visitadas.add(proxima);
                anterior.put(proxima, atual);
                acaoAnterior.put(proxima, movimento.acao);
                fronteira.add(proxima);
            }
        }

        return primeiroPassoParaFronteiraGlobal(percepcao, memoria, origem);
    }

    private String primeiroPassoParaFronteiraGlobal(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada origem
    ) {
        Set<Coordenada> bloqueadas = coordenadasBloqueadas(percepcao, memoria);
        Queue<Coordenada> fronteira = new ArrayDeque<>();
        Set<Coordenada> visitadas = new HashSet<>();
        Map<Coordenada, Coordenada> anterior = new HashMap<>();
        Map<Coordenada, String> acaoAnterior = new HashMap<>();
        Map<Coordenada, Integer> distancia = new HashMap<>();

        fronteira.add(origem);
        visitadas.add(origem);
        distancia.put(origem, 0);

        Coordenada melhorFronteira = null;
        int melhorPontuacao = Integer.MIN_VALUE;

        while (!fronteira.isEmpty()) {
            Coordenada atual = fronteira.poll();
            int distanciaAtual = distancia.getOrDefault(atual, 0);
            if (distanciaAtual > RAIO_BUSCA_FRONTEIRA_GLOBAL) {
                continue;
            }

            if (!atual.equals(origem) && ehFronteiraGlobal(memoria, bloqueadas, atual)) {
                int pontuacao = pontuarFronteiraGlobal(memoria, atual, distanciaAtual);
                if (pontuacao > melhorPontuacao) {
                    melhorPontuacao = pontuacao;
                    melhorFronteira = atual;
                }
            }

            for (Movimento movimento : MOVIMENTOS) {
                Coordenada proxima = calcularDestino(atual, movimento.acao);
                if (visitadas.contains(proxima) || bloqueadas.contains(proxima)) {
                    continue;
                }
                if (!podeEntrarNaBuscaGlobal(memoria, origem, atual, proxima)) {
                    continue;
                }

                visitadas.add(proxima);
                anterior.put(proxima, atual);
                acaoAnterior.put(proxima, movimento.acao);
                distancia.put(proxima, distanciaAtual + 1);
                fronteira.add(proxima);
            }
        }

        if (melhorFronteira == null) {
            return null;
        }

        return reconstruirPrimeiraAcao(origem, melhorFronteira, anterior, acaoAnterior);
    }

    private boolean podeEntrarNaBuscaGlobal(
            MapaMemoria memoria,
            Coordenada origem,
            Coordenada atual,
            Coordenada proxima
    ) {
        if (origem.distanciaA(proxima) > RAIO_BUSCA_FRONTEIRA_GLOBAL) {
            return false;
        }

        return memoria.observada(proxima)
                || ehFronteiraGlobal(memoria, memoria.paredesConhecidas(), proxima)
                || memoria.observada(atual) && temVizinhoObservado(memoria, proxima);
    }

    private boolean ehFronteiraGlobal(
            MapaMemoria memoria,
            Set<Coordenada> bloqueadas,
            Coordenada coordenada
    ) {
        return !memoria.observada(coordenada)
                && !bloqueadas.contains(coordenada)
                && temVizinhoObservado(memoria, coordenada);
    }

    private boolean temVizinhoObservado(MapaMemoria memoria, Coordenada coordenada) {
        for (Movimento movimento : MOVIMENTOS) {
            Coordenada vizinho = calcularDestino(coordenada, movimento.acao);
            if (memoria.observada(vizinho)) {
                return true;
            }
        }

        return false;
    }

    private int pontuarFronteiraGlobal(
            MapaMemoria memoria,
            Coordenada coordenada,
            int distancia
    ) {
        int vizinhosDesconhecidos = 0;
        int vizinhosVisitados = 0;

        for (Movimento movimento : MOVIMENTOS) {
            Coordenada vizinho = calcularDestino(coordenada, movimento.acao);
            if (memoria.existeParedeEm(vizinho.getX(), vizinho.getY())) {
                continue;
            }
            if (!memoria.observada(vizinho)) {
                vizinhosDesconhecidos++;
            } else {
                vizinhosVisitados++;
            }
        }

        int pontuacao = vizinhosDesconhecidos * 55 + vizinhosVisitados * 12 - distancia * 11;
        if (memoria.visitadaRecentemente(coordenada)) {
            pontuacao -= 45;
        }

        return pontuacao;
    }

    private boolean deveEvitarMovimentoDireto(
            MapaMemoria memoria,
            Coordenada atual,
            String acao
    ) {
        if (acao == null) {
            return true;
        }

        Coordenada destino = calcularDestino(atual, acao);
        return memoria.movimentoBloqueadoRecentemente(acao, destino);
    }

    private int pontuarAfastamentoCofreAberto(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino
    ) {
        VaultInfo cofreAbertoMaisProximo = listaSegura(percepcao.cofres_no_mundo).stream()
                .filter(cofre -> memoria.cofreAberto(Coordenada.de(cofre.x, cofre.y)))
                .filter(cofre -> memoria.alvoVisivel(atual, Coordenada.de(cofre.x, cofre.y)))
                .min(Comparator.comparingInt(cofre ->
                        atual.distanciaA(Coordenada.de(cofre.x, cofre.y))))
                .orElse(null);

        if (cofreAbertoMaisProximo == null) {
            return 0;
        }

        Coordenada cofre = Coordenada.de(cofreAbertoMaisProximo.x, cofreAbertoMaisProximo.y);
        if (atual.distanciaA(cofre) > 1) {
            return 0;
        }

        int distanciaAtual = atual.distanciaA(cofre);
        int distanciaDestino = destino.distanciaA(cofre);
        if (distanciaDestino > distanciaAtual) {
            return 100;
        }

        if (distanciaDestino < distanciaAtual) {
            return -120;
        }

        return -35;
    }

    private int pontuarAfastamentoCofreFalhado(MapaMemoria memoria, Coordenada atual, Coordenada destino) {
        Coordenada cofreFalhado = memoria.cofreFalhadoMaisProximo(atual);
        if (cofreFalhado == null || atual.distanciaA(cofreFalhado) > 2) {
            return 0;
        }

        int distanciaAtual = atual.distanciaA(cofreFalhado);
        int distanciaDestino = destino.distanciaA(cofreFalhado);

        if (distanciaDestino > distanciaAtual) {
            return distanciaAtual == 0 ? 180 : 60;
        }

        if (distanciaDestino < distanciaAtual) {
            return -90;
        }

        return -20;
    }

    private int pontuarRecursos(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino
    ) {
        ArenaObject recursoMaisProximo = encontrarRecursoMaisProximo(percepcao, memoria, atual);
        if (!deveRecolherRecurso(percepcao, memoria, atual, recursoMaisProximo)) {
            return 0;
        }

        if (recursoMaisProximo == null) {
            return 0;
        }

        Coordenada recurso = Coordenada.de(recursoMaisProximo.x, recursoMaisProximo.y);
        int distanciaAtual = atual.distanciaA(recurso);
        int distanciaDestino = destino.distanciaA(recurso);
        int energia = percepcao.o_meu_estado.energia;

        if (distanciaDestino == 0) {
            return energia <= LIMITE_ENERGIA_BAIXA ? 160 : 18;
        }

        if (distanciaDestino < distanciaAtual) {
            int base = energia <= LIMITE_ENERGIA_BAIXA ? 90 : 16;
            return Math.max(4, base - distanciaDestino * 8);
        }

        return energia <= LIMITE_ENERGIA_BAIXA ? -40 : 0;
    }

    private int pontuarCofres(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Coordenada destino
    ) {
        VaultInfo cofreMaisProximo = encontrarCofreMaisProximo(percepcao, memoria, atual);
        if (cofreMaisProximo == null) {
            return 0;
        }

        Coordenada cofre = Coordenada.de(cofreMaisProximo.x, cofreMaisProximo.y);
        int distanciaAtual = atual.distanciaA(cofre);
        int distanciaDestino = destino.distanciaA(cofre);

        if (distanciaDestino == 0) {
            return 130;
        }

        if (distanciaDestino < distanciaAtual) {
            return Math.max(20, 75 - distanciaDestino * 6);
        }

        return 0;
    }

    private boolean podeRecolherRecursoSemDesperdicio(int energia) {
        return energia + ENERGIA_RECUPERADA_POR_RECURSO <= ENERGIA_MAXIMA;
    }

    private boolean movimentoInverso(String acao, String ultimaAcao) {
        if (ultimaAcao == null) {
            return false;
        }

        return ("MOVER_NORTE".equals(acao) && "MOVER_SUL".equals(ultimaAcao))
                || ("MOVER_SUL".equals(acao) && "MOVER_NORTE".equals(ultimaAcao))
                || ("MOVER_ESTE".equals(acao) && "MOVER_OESTE".equals(ultimaAcao))
                || ("MOVER_OESTE".equals(acao) && "MOVER_ESTE".equals(ultimaAcao));
    }

    private Movimento movimentoPorAcao(String acao) {
        for (Movimento movimento : MOVIMENTOS) {
            if (movimento.acao.equals(acao)) {
                return movimento;
            }
        }

        return null;
    }

    private int distanciaAteParedeFrontal(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Movimento movimento
    ) {
        for (int passo = 1; passo <= DISTANCIA_PAREDE_FECHADA; passo++) {
            Coordenada coordenada = new Coordenada(
                    atual.getX() + movimento.dx * passo,
                    atual.getY() + movimento.dy * passo
            );
            if (destinoBloqueado(percepcao, memoria, coordenada)) {
                return passo;
            }
        }

        return Integer.MAX_VALUE;
    }

    private boolean paredeContinua(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada parede,
            Movimento movimento
    ) {
        Coordenada ladoA = new Coordenada(parede.getX() - movimento.dy, parede.getY() + movimento.dx);
        Coordenada ladoB = new Coordenada(parede.getX() + movimento.dy, parede.getY() - movimento.dx);

        return destinoBloqueado(percepcao, memoria, ladoA)
                && destinoBloqueado(percepcao, memoria, ladoB);
    }

    private boolean existeObjetivoAntesDaParede(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual,
            Movimento movimento,
            int distanciaParede
    ) {
        for (int passo = 1; passo < distanciaParede; passo++) {
            Coordenada coordenada = new Coordenada(
                    atual.getX() + movimento.dx * passo,
                    atual.getY() + movimento.dy * passo
            );
            if (temObjetivoEm(percepcao, memoria, coordenada)) {
                return true;
            }
        }

        return false;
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

    private ArenaObject encontrarRecursoMaisProximo(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        return listaSegura(percepcao.recursos_no_mundo).stream()
                .filter(recurso -> memoria.alvoVisivel(atual, Coordenada.de(recurso.x, recurso.y)))
                .min(Comparator.comparingInt(recurso -> atual.distanciaA(Coordenada.de(recurso.x, recurso.y))))
                .orElse(null);
    }

    private VaultInfo encontrarCofreMaisProximo(
            PerceptionResponse percepcao,
            MapaMemoria memoria,
            Coordenada atual
    ) {
        return listaSegura(percepcao.cofres_no_mundo).stream()
                .filter(cofre -> !memoria.cofreResolvido(Coordenada.de(cofre.x, cofre.y)))
                .filter(cofre -> memoria.alvoVisivel(atual, Coordenada.de(cofre.x, cofre.y)))
                .min(Comparator.comparingInt(cofre -> atual.distanciaA(Coordenada.de(cofre.x, cofre.y))))
                .orElse(null);
    }

    private <T> List<T> listaSegura(List<T> lista) {
        return lista == null ? List.of() : lista;
    }

    private static class Movimento {
        private final String acao;
        private final int dx;
        private final int dy;

        private Movimento(String acao, int dx, int dy) {
            this.acao = acao;
            this.dx = dx;
            this.dy = dy;
        }
    }

    private static class CandidatoMovimento {
        private final Movimento movimento;
        private final Coordenada destino;
        private final int pontuacao;

        private CandidatoMovimento(Movimento movimento, Coordenada destino, int pontuacao) {
            this.movimento = movimento;
            this.destino = destino;
            this.pontuacao = pontuacao;
        }

        private int pontuacao() {
            return pontuacao;
        }
    }

    private static class InimigoDetectado {
        private final String id;
        private final RobotState estado;
        private final Coordenada posicaoAtual;
        private final Coordenada posicaoPrevista;

        private InimigoDetectado(
                String id,
                RobotState estado,
                Coordenada posicaoAtual,
                Coordenada posicaoPrevista
        ) {
            this.id = id;
            this.estado = estado;
            this.posicaoAtual = posicaoAtual;
            this.posicaoPrevista = posicaoPrevista;
        }
    }

    private static class MemoriaInimigo {
        private final Coordenada posicaoAtual;
        private final Coordenada posicaoAnterior;
        private final int energia;
        private final String cor;
        private int turnosSemVer;

        private MemoriaInimigo(
                Coordenada posicaoAtual,
                Coordenada posicaoAnterior,
                int energia,
                String cor,
                int turnosSemVer
        ) {
            this.posicaoAtual = posicaoAtual;
            this.posicaoAnterior = posicaoAnterior;
            this.energia = energia;
            this.cor = cor;
            this.turnosSemVer = turnosSemVer;
        }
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
