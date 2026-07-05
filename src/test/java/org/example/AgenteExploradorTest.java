package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgenteExploradorTest {
    @Test
    void reconheceRespostaDeCofreAberto() {
        assertTrue(AgenteExplorador.desbloqueioBemSucedido("{\"success\":true,\"message\":\"vault unlocked\"}"));
        assertTrue(AgenteExplorador.desbloqueioBemSucedido("Cofre desbloqueado com sucesso"));
    }

    @Test
    void reconheceRespostaDeCodigoRecusado() {
        assertFalse(AgenteExplorador.desbloqueioBemSucedido("{\"success\":false,\"message\":\"wrong code\"}"));
        assertFalse(AgenteExplorador.desbloqueioBemSucedido("codigo errado"));
        assertFalse(AgenteExplorador.desbloqueioBemSucedido(""));
    }
}
