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
}
