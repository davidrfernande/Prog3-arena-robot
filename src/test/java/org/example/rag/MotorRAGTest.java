package org.example.rag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MotorRAGTest {
    @Test
    void calculaSimilaridadeCossenoParaVetoresConhecidos() {
        assertEquals(1.0, MotorRAG.calcularSimilaridadeCosseno(
                new double[]{1.0, 0.0},
                new double[]{1.0, 0.0}
        ));

        assertEquals(0.0, MotorRAG.calcularSimilaridadeCosseno(
                new double[]{1.0, 0.0},
                new double[]{0.0, 1.0}
        ));
    }

    @Test
    void extraiCodigoDeRespostaComTextoExtra() {
        assertEquals("AB-42_X", MotorRAG.extrairCodigo("codigo: AB-42_X\nExplicacao ignorada"));
    }

    @Test
    void extraiCodigoDeRespostaJson() {
        assertEquals("VAULT-99", MotorRAG.extrairCodigo("{\"codigo\":\"VAULT-99\"}"));
    }

    @Test
    void extraiPrimeiroTokenQuandoModeloNaoSegueFormato() {
        assertEquals("VAULT77", MotorRAG.extrairCodigo("VAULT77 e a chave correta"));
    }

    @Test
    void criaChunksComOverlap() {
        String manual = "A".repeat(500) + "\n" + "B".repeat(500) + "\n" + "C".repeat(500);

        var chunks = MotorRAG.dividirEmChunks(manual);

        assertEquals(3, chunks.size());
        assertTrue(chunks.get(1).contains("B"));
        assertTrue(chunks.get(2).contains("B"));
        assertTrue(chunks.get(2).contains("C"));
    }

    @Test
    void primeiraTentativaUsaContextoAlargado() {
        assertEquals(7, MotorRAG.chunksPorTentativa(1));
    }

    @Test
    void detetaCodigoQueERepeticaoDoDesafio() {
        assertTrue(MotorRAG.codigoPareceSerEcoDoDesafio(
                "OPTIC-ZOOM",
                "Qual e a chave do protocolo OPTIC-ZOOM?"
        ));
    }

    @Test
    void extraiCodigoDoContextoRelacionadoAoDesafio() {
        String contexto = """
                Protocolo ALPHA: codigo: IGNORAR-1
                Protocolo OPTIC-ZOOM: codigo: LENS-42
                """;

        assertEquals("LENS-42", MotorRAG.extrairCodigoDoContextoRelacionado(
                "Qual e a chave do protocolo OPTIC-ZOOM?",
                contexto
        ));
    }

    @Test
    void usaIdDoTerminalParaEscolherLinhaDoManual() {
        String contexto = """
                SECÇÃO 07 - SOBRECARGA DO CANHÃO DE PLASMA AUXILIAR: Se a temperatura da arma ofensiva acoplada ultrapassar os níveis térmicos operacionais admissíveis, execute imediatamente a purga total de gases através da chave de exaustão VENT-OUT.
                SECÇÃO 09 - RECARGA RÁPIDA DE NANOBOTS MÉDICOS: Para acelerar a reparação celular de microfissuras na blindagem metálica exterior do robô após sofrer ataques rivais, injete o catalisador químico REGEN-MAX diretamente nas células de combustível.
                """;

        assertEquals("VENT-OUT", MotorRAG.extrairCodigoDoContextoRelacionado(
                "Terminal_Plasma_3",
                contexto
        ));
    }

    @Test
    void extraiCodigosComSegmentoNumericoCurto() {
        String contexto = """
                SECÇÃO 01 - PROTOCOLO DE ESCUDOS MAGNÉTICOS: Para reter a integridade estrutural contra bombardeamentos cinéticos exteriores e blindar a carcaça de alumínio, o operador deve comutar o disjuntor para a posição de segurança SIGMA-3.
                SECÇÃO 08 - DISSIPAÇÃO ATMOSFÉRICA DE ESTÁTICA: Na ocorrência de tempestades eletromagnéticas severas na arena que saturem a grelha tridimensional visual, execute o aterramento dielétrico forçado utilizando a função matricial GROUND-0.
                """;

        assertEquals("SIGMA-3", MotorRAG.extrairCodigoDoContextoRelacionado(
                "Terminal_Escudos_1",
                contexto
        ));
        assertEquals("GROUND-0", MotorRAG.extrairCodigoDoContextoRelacionado(
                "Terminal_Estatica_8",
                contexto
        ));
    }

    @Test
    void comparaPistasSemDependerDeAcentos() {
        String contexto = """
                SECÇÃO 03 - CALIBRAÇÃO DOS SENSORES ÓPTICOS DE PROXIMIDADE: Se os radares de telemetria apresentarem distorções ou interferências na deteção de oponentes a curta distância, o ajuste fino do azimute deve ser trancado através do código operacional OPTIC-ZOOM.
                """;

        assertEquals("OPTIC-ZOOM", MotorRAG.extrairCodigoDoContextoRelacionado(
                "Terminal_Opticos_3",
                contexto
        ));
    }
}
