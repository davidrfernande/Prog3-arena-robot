package org.example.rag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MotorRAG {
    private static final int MAX_CHUNK_CHARS = 900;
    private static final int OVERLAP_CHARS = 220;
    private static final Pattern CODIGO_EXPLICITO = Pattern.compile(
            "(?i)(?:codigo|chave|key|code)\\s*[:=\\-]\\s*([A-Za-z0-9_\\-]+)"
    );
    private static final Pattern CODIGO_JSON = Pattern.compile(
            "(?i)\"codigo\"\\s*:\\s*\"?([A-Za-z0-9_\\-]+)\"?"
    );
    private static final Pattern TOKEN_CODIGO = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_\\-]{1,}");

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
        return responder(desafio, 1);
    }

    public RespostaRAG responder(String desafio, int tentativa) throws Exception {
        if (documentos.isEmpty()) {
            return null;
        }

        double[] vetorDesafio = ollamaClient.gerarEmbedding(desafio);
        List<DocumentoPontuado> documentosRelevantes = selecionarDocumentosRelevantes(
                vetorDesafio,
                chunksPorTentativa(tentativa)
        );

        if (documentosRelevantes.isEmpty()) {
            return null;
        }

        String contexto = montarContexto(documentosRelevantes);
        String prompt = criarPrompt(contexto, desafio, tentativa);
        String respostaBruta = ollamaClient.gerarResposta(prompt);
        String codigo = extrairCodigo(respostaBruta);
        DocumentoPontuado melhorDocumento = documentosRelevantes.get(0);
        return new RespostaRAG(
                codigo,
                contexto,
                respostaBruta,
                melhorDocumento.similaridade,
                documentosRelevantes.size()
        );
    }

    public int totalDocumentos() {
        return documentos.size();
    }

    static List<String> dividirEmChunks(String manual) {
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
                String overlap = extrairOverlap(atual.toString());
                atual.setLength(0);
                if (!overlap.isBlank()) {
                    atual.append(overlap);
                }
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

    private static String extrairOverlap(String texto) {
        if (texto.length() <= OVERLAP_CHARS) {
            return texto;
        }

        int inicio = Math.max(0, texto.length() - OVERLAP_CHARS);
        int quebra = texto.indexOf('\n', inicio);
        if (quebra >= 0 && quebra + 1 < texto.length()) {
            inicio = quebra + 1;
        }

        return texto.substring(inicio).trim();
    }

    private List<DocumentoPontuado> selecionarDocumentosRelevantes(double[] vetorDesafio, int quantidade) {
        return documentos.stream()
                .map(documento -> new DocumentoPontuado(
                        documento,
                        calcularSimilaridadeCosseno(vetorDesafio, documento.vetor())
                ))
                .sorted(Comparator.comparingDouble(DocumentoPontuado::similaridade).reversed())
                .limit(quantidade)
                .toList();
    }

    private int chunksPorTentativa(int tentativa) {
        if (tentativa <= 1) {
            return 3;
        }

        if (tentativa <= 3) {
            return 5;
        }

        return 7;
    }

    private String montarContexto(List<DocumentoPontuado> documentosRelevantes) {
        StringBuilder contexto = new StringBuilder();
        for (int i = 0; i < documentosRelevantes.size(); i++) {
            DocumentoPontuado documento = documentosRelevantes.get(i);
            if (contexto.length() > 0) {
                contexto.append("\n\n");
            }
            contexto.append("[Chunk ")
                    .append(i + 1)
                    .append(" | similaridade ")
                    .append(String.format("%.4f", documento.similaridade))
                    .append("]\n")
                    .append(documento.documento.texto());
        }
        return contexto.toString();
    }

    private String criarPrompt(String contexto, String desafio, int tentativa) {
        String instrucaoTentativa = tentativa >= 4
                ? "Se a chave nao estiver explicita, infere a resposta aplicando as regras do contexto."
                : "Se a chave estiver explicita no contexto, extrai exatamente essa chave.";

        return """
                <|im_start|>system
                Es um extrator de chaves para cofres.
                Usa apenas o contexto fornecido.
                %s
                Responde apenas em JSON valido, sem markdown e sem explicacoes:
                {"codigo":"CHAVE_AQUI"}
                <|im_end|>
                <|im_start|>user
                Contexto:
                %s

                Pergunta do terminal:
                %s
                <|im_end|>
                <|im_start|>assistant
                """.formatted(instrucaoTentativa, contexto, desafio);
    }

    static double calcularSimilaridadeCosseno(double[] a, double[] b) {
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

    static String extrairCodigo(String resposta) {
        if (resposta == null) {
            return "";
        }

        String limpa = resposta
                .replace("`", "")
                .replace("'", "")
                .trim()
                .replaceAll("(?i)^resposta\\s*:\\s*", "")
                .replaceAll("(?i)^codigo\\s+final\\s*:\\s*", "")
                .trim();

        Matcher codigoJson = CODIGO_JSON.matcher(limpa);
        if (codigoJson.find()) {
            return codigoJson.group(1).trim();
        }

        limpa = limpa.replace("\"", "").trim();

        Matcher codigoExplicito = CODIGO_EXPLICITO.matcher(limpa);
        if (codigoExplicito.find()) {
            return codigoExplicito.group(1).trim();
        }

        Matcher tokenCodigo = TOKEN_CODIGO.matcher(limpa);
        if (tokenCodigo.find()) {
            return tokenCodigo.group().trim();
        }

        return limpa;
    }

    private static class DocumentoPontuado {
        private final DocumentoVetorial documento;
        private final double similaridade;

        private DocumentoPontuado(DocumentoVetorial documento, double similaridade) {
            this.documento = documento;
            this.similaridade = similaridade;
        }

        private double similaridade() {
            return similaridade;
        }
    }
}
