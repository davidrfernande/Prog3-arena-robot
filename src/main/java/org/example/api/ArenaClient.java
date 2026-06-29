package org.example.api;

import com.google.gson.Gson;
import org.example.dto.PerceptionResponse;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class ArenaClient {
    private static final String BASE_URL = "https://arena.pmonteiro.ovh";

    private final HttpClient httpClient;
    private final Gson gson;

    public ArenaClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        this.gson = new Gson();
    }

    // Regista o robo numa sala da Arena.
    public String register(String roomId, String robotId) throws IOException, InterruptedException {
        String url = BASE_URL + "/arena/" + encode(roomId) + "/register"
                + "?robot_id=" + encode(robotId);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        return send(request);
    }

    // Pede ao servidor a percecao atual e transforma o JSON em objeto Java.
    public PerceptionResponse perceive(String roomId, String robotId) throws IOException, InterruptedException {
        String json = perceiveRaw(roomId, robotId);
        return gson.fromJson(json, PerceptionResponse.class);
    }

    // Pede a percecao em texto bruto, util para debug.
    public String perceiveRaw(String roomId, String robotId) throws IOException, InterruptedException {
        String url = BASE_URL + "/arena/" + encode(roomId)
                + "/perceive/" + encode(robotId);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        return send(request);
    }

    // Envia uma acao para o robo executar.
    public String sendAction(String roomId, String robotId, String action) throws IOException, InterruptedException {
        String url = BASE_URL + "/arena/action";

        ActionRequest actionRequest = new ActionRequest(roomId, robotId, action);
        String json = gson.toJson(actionRequest);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        return send(request);
    }

    // Tenta desbloquear um cofre com o codigo calculado.
    public String unlock(String roomId, String robotId, String code, String ragChunk, String llmRaw)
            throws IOException, InterruptedException {
        String url = BASE_URL + "/arena/" + encode(roomId) + "/unlock"
                + "?robot_id=" + encode(robotId)
                + "&code=" + encode(code)
                + "&rag_chunk=" + encode(ragChunk)
                + "&llm_raw=" + encode(llmRaw);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        return send(request);
    }

    // Descarrega o manual tecnico ativo da sala.
    public String downloadManual(String roomId) throws IOException, InterruptedException {
        String url = BASE_URL + "/arena/" + encode(roomId) + "/download_manual";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        return send(request);
    }

    // Envia o pedido HTTP e valida se a resposta foi bem sucedida.
    private String send(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Erro na API da Arena. Status: "
                    + response.statusCode()
                    + " Body: "
                    + response.body());
        }

        return response.body();
    }

    // Prepara valores para serem usados em URLs.
    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static class ActionRequest {
        private final String room_id;
        private final String robot_id;
        private final String action;

        private ActionRequest(String roomId, String robotId, String action) {
            this.room_id = roomId;
            this.robot_id = robotId;
            this.action = action;
        }
    }
}
