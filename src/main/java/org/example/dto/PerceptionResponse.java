package org.example.dto;

import java.util.List;
import java.util.Map;

public class PerceptionResponse {
    public RobotState o_meu_estado;
    public List<ArenaObject> recursos_no_mundo;
    public List<ArenaObject> objetos_fixos;
    public Map<String, RobotState> outros_robots;
    public List<VaultInfo> cofres_no_mundo;
    public String tipo_jogo;
    public boolean game_started;
    public boolean game_over;
    public String vencedor;
}
