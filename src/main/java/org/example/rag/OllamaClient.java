package org.example.rag;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class OllamaClient {
    private static final String BASE_URL = "http://localhost:11434";
    private static final String EMBEDDING_MODEL = "nomic-embed-text";
    private static final String GENERATION_MODEL = "qwen2.5-coder:0.5b-instruct-q4_K_M";

    private final HttpClient httpClient;
    private final Gson gson;

    public OllamaClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        this.gson = new Gson();
    }

    public double[] gerarEmbedding(String texto) throws IOException, InterruptedException {
        JsonObject payload = new JsonObject();
        payload.addProperty("model", EMBEDDING_MODEL);
        payload.addProperty("prompt", texto);

        JsonObject response = enviarJson("/api/embeddings", payload, Duration.ofSeconds(20));
        JsonArray embedding = response.getAsJsonArray("embedding");
        double[] vetor = new double[embedding.size()];
        for (int i = 0; i < embedding.size(); i++) {
            vetor[i] = embedding.get(i).getAsDouble();
        }
        return vetor;
    }

    public String gerarResposta(String prompt) throws IOException, InterruptedException {
        JsonObject options = new JsonObject();
        options.addProperty("temperature", 0.0);

        JsonObject payload = new JsonObject();
        payload.addProperty("model", GENERATION_MODEL);
        payload.addProperty("prompt", prompt);
        payload.addProperty("stream", false);
        payload.add("options", options);

        JsonObject response = enviarJson("/api/generate", payload, Duration.ofSeconds(30));
        return response.get("response").getAsString();
    }

    private JsonObject enviarJson(String path, JsonObject payload, Duration timeout)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(payload)))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Erro no Ollama. Status: " + response.statusCode() + " Body: " + response.body());
        }
        return gson.fromJson(response.body(), JsonObject.class);
    }
}
