package org.example.rag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class MotorRAG {
    private static final int MAX_CHUNK_CHARS = 900;

    private final OllamaClient ollamaClient;
    private final List<DocumentoVetorial> documentos;

    public MotorRAG() {
        this.ollamaClient = new OllamaClient();
        this.documentos = new ArrayList<>();
    }

    public void prepararManual(String manual) throws Exception {
        documentos.clear();
        for (String chunk : dividirEmChunks(manual)) {
            double[] vetor = ollamaClient.gerarEmbedding(chunk);
            documentos.add(new DocumentoVetorial(chunk, vetor));
        }
    }

    public RespostaRAG responder(String desafio) throws Exception {
        if (documentos.isEmpty()) {
            return null;
        }

        double[] vetorDesafio = ollamaClient.gerarEmbedding(desafio);
        DocumentoVetorial melhorDocumento = documentos.stream()
                .max(Comparator.comparingDouble(documento ->
                        similaridadeCosseno(vetorDesafio, documento.vetor())))
                .orElse(null);

        if (melhorDocumento == null) {
            return null;
        }

        String prompt = criarPrompt(melhorDocumento.texto(), desafio);
        String respostaBruta = ollamaClient.gerarResposta(prompt);
        String codigo = limparCodigo(respostaBruta);
        return new RespostaRAG(codigo, melhorDocumento.texto(), respostaBruta);
    }

    public int totalDocumentos() {
        return documentos.size();
    }

    private List<String> dividirEmChunks(String manual) {
        List<String> chunks = new ArrayList<>();
        if (manual == null || manual.isBlank()) {
            return chunks;
        }

        StringBuilder atual = new StringBuilder();
        String[] blocos = manual.split("\\R\\s*\\R|\\R");
        for (String bloco : blocos) {
            String texto = bloco.trim();
            if (texto.isBlank()) {
                continue;
            }

            if (atual.length() + texto.length() + 1 > MAX_CHUNK_CHARS && atual.length() > 0) {
                chunks.add(atual.toString());
                atual.setLength(0);
            }

            if (atual.length() > 0) {
                atual.append('\n');
            }
            atual.append(texto);
        }

        if (atual.length() > 0) {
            chunks.add(atual.toString());
        }

        return chunks;
    }

    private String criarPrompt(String contexto, String desafio) {
        return """
                <|im_start|>system
                Es um extrator de chaves. Usa apenas o contexto fornecido.
                Responde apenas com a chave/codigo final, sem explicacoes, sem pontuacao extra.
                <|im_end|>
                <|im_start|>user
                Contexto:
                %s

                Pergunta do terminal:
                %s
                <|im_end|>
                <|im_start|>assistant
                """.formatted(contexto, desafio);
    }

    private double similaridadeCosseno(double[] a, double[] b) {
        if (a.length != b.length || a.length == 0) {
            return -1.0;
        }

        double produto = 0.0;
        double normaA = 0.0;
        double normaB = 0.0;
        for (int i = 0; i < a.length; i++) {
            produto += a[i] * b[i];
            normaA += a[i] * a[i];
            normaB += b[i] * b[i];
        }

        if (normaA == 0.0 || normaB == 0.0) {
            return -1.0;
        }
        return produto / (Math.sqrt(normaA) * Math.sqrt(normaB));
    }

    private String limparCodigo(String resposta) {
        if (resposta == null) {
            return "";
        }

        return resposta
                .replace("`", "")
                .replace("\"", "")
                .trim()
                .split("\\s+")[0]
                .trim();
    }
}
