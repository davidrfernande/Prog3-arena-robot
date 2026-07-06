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
    private static final String BASE_URL = configuracao("OLLAMA_BASE_URL", "ollama.baseUrl", "http://localhost:11434");
    private static final String EMBEDDING_MODEL = configuracao("OLLAMA_EMBEDDING_MODEL", "ollama.embeddingModel", "nomic-embed-text");
    private static final String GENERATION_MODEL = configuracao(
            "OLLAMA_GENERATION_MODEL",
            "ollama.generationModel",
            "qwen2.5-coder:0.5b-instruct-q4_K_M"
    );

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
        JsonObject systemMessage = new JsonObject();
        systemMessage.addProperty("role", "system");
        systemMessage.addProperty("content", """
                Es um especialista a resolver cofres da Arena 3D.
                Usa apenas o contexto fornecido pelo utilizador.
                Se precisares de aplicar uma regra do contexto, aplica-a.
                Responde apenas com JSON valido, sem markdown e sem explicacoes: {"codigo":"CHAVE_AQUI"}
                """);

        JsonObject userMessage = new JsonObject();
        userMessage.addProperty("role", "user");
        userMessage.addProperty("content", prompt);

        JsonArray messages = new JsonArray();
        messages.add(systemMessage);
        messages.add(userMessage);

        JsonObject options = new JsonObject();
        options.addProperty("temperature", 0.0);
        options.addProperty("top_p", 0.1);
        options.addProperty("num_ctx", 4096);
        options.addProperty("num_predict", 80);

        JsonObject payload = new JsonObject();
        payload.addProperty("model", GENERATION_MODEL);
        payload.add("messages", messages);
        payload.addProperty("stream", false);
        payload.add("options", options);

        JsonObject response = enviarJson("/api/chat", payload, Duration.ofSeconds(45));
        return response.getAsJsonObject("message").get("content").getAsString();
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

    private static String configuracao(String envName, String propertyName, String defaultValue) {
        String propertyValue = System.getProperty(propertyName);
        if (propertyValue != null && !propertyValue.isBlank()) {
            return propertyValue.trim();
        }

        String envValue = System.getenv(envName);
        if (envValue != null && !envValue.isBlank()) {
            return envValue.trim();
        }

        return defaultValue;
    }
}
