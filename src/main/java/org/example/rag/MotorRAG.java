package org.example.rag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.text.Normalizer;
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
    private static final Pattern LINHA_CODIGO = Pattern.compile(
            "(?i)(?:codigo|chave|key|code|senha|password|resposta)\\s*[:=\\-]\\s*([A-Za-z0-9_\\-]+)"
    );
    private static final Pattern CODIGO_MANUAL = Pattern.compile("\\b[A-Z0-9]{2,}(?:-[A-Z0-9]{1,})+\\b");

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
        return responder(desafio, "", tentativa);
    }

    public RespostaRAG responder(String desafio, String pistaTerminal, int tentativa) throws Exception {
        if (documentos.isEmpty()) {
            return null;
        }

        String consulta = montarConsulta(desafio, pistaTerminal);
        double[] vetorDesafio = ollamaClient.gerarEmbedding(consulta);
        List<DocumentoPontuado> documentosRelevantes = selecionarDocumentosRelevantes(
                vetorDesafio,
                chunksPorTentativa(tentativa)
        );

        if (documentosRelevantes.isEmpty()) {
            return null;
        }

        String contexto = montarContexto(documentosRelevantes);
        String codigoDireto = extrairCodigoDoContextoRelacionado(consulta, contexto);
        if (!codigoDireto.isBlank()) {
            DocumentoPontuado melhorDocumento = documentosRelevantes.get(0);
            return new RespostaRAG(
                    codigoDireto,
                    contexto,
                    "Codigo extraido diretamente do manual com a consulta: " + consulta,
                    melhorDocumento.similaridade,
                    documentosRelevantes.size()
            );
        }

        String prompt = criarPrompt(contexto, desafio, pistaTerminal, tentativa);
        String respostaBruta = ollamaClient.gerarResposta(prompt);
        String codigo = extrairCodigo(respostaBruta);
        if (codigoPareceSerEcoDoDesafio(codigo, desafio)) {
            String codigoDoContexto = extrairCodigoDoContextoRelacionado(consulta, contexto);
            if (!codigoDoContexto.isBlank()) {
                codigo = codigoDoContexto;
                respostaBruta = respostaBruta + "\n[Codigo corrigido pelo contexto: " + codigoDoContexto + "]";
            }
        }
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

    private String montarConsulta(String desafio, String pistaTerminal) {
        StringBuilder consulta = new StringBuilder();
        if (pistaTerminal != null && !pistaTerminal.isBlank()) {
            consulta.append(pistaTerminal.trim());
        }
        if (desafio != null && !desafio.isBlank()) {
            if (consulta.length() > 0) {
                consulta.append('\n');
            }
            consulta.append(desafio.trim());
        }
        return consulta.toString();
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

    static int chunksPorTentativa(int tentativa) {
        if (tentativa <= 1) {
            return 7;
        }

        if (tentativa <= 3) {
            return 9;
        }

        return 12;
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

    private String criarPrompt(String contexto, String desafio, String pistaTerminal, int tentativa) {
        return """
                Contexto:
                %s

                Pista do terminal:
                %s

                Pergunta do terminal:
                %s

                Tarefa:
                1. Identifica no contexto a regra, entrada ou chave relacionada com a pergunta.
                2. Se a pergunta mencionar um nome de protocolo, enigma ou desafio, nao devolvas esse nome como codigo.
                3. Se a chave estiver explicita, copia-a exatamente.
                4. Se a chave tiver de ser calculada, calcula-a agora usando apenas o contexto.
                5. Devolve apenas JSON valido neste formato: {"codigo":"CHAVE_AQUI"}

                Tentativa atual: %d
                """.formatted(contexto, pistaTerminal, desafio, tentativa);
    }

    static boolean codigoPareceSerEcoDoDesafio(String codigo, String desafio) {
        if (codigo == null || codigo.isBlank() || desafio == null || desafio.isBlank()) {
            return false;
        }

        String codigoNormalizado = normalizar(codigo);
        Matcher matcher = TOKEN_CODIGO.matcher(desafio);
        while (matcher.find()) {
            if (codigoNormalizado.equals(normalizar(matcher.group()))) {
                return true;
            }
        }
        return false;
    }

    static String extrairCodigoDoContextoRelacionado(String desafio, String contexto) {
        if (desafio == null || desafio.isBlank() || contexto == null || contexto.isBlank()) {
            return "";
        }

        Set<String> termosDesafio = termosRelevantes(desafio);
        String melhorCodigo = "";
        int melhorPontuacao = 0;

        for (String linha : contexto.split("\\R")) {
            String linhaLimpa = linha.trim();
            if (linhaLimpa.isBlank()) {
                continue;
            }

            int pontuacao = pontuarLinha(linhaLimpa, termosDesafio);
            if (pontuacao <= 0) {
                continue;
            }

            String codigo = extrairCodigoExplicito(linhaLimpa);
            if (codigo.isBlank()) {
                continue;
            }

            if (pontuacao > melhorPontuacao) {
                melhorPontuacao = pontuacao;
                melhorCodigo = codigo;
            }
        }

        return melhorCodigo;
    }

    private static String extrairCodigoExplicito(String linha) {
        Matcher codigo = LINHA_CODIGO.matcher(linha);
        if (codigo.find()) {
            return codigo.group(1).trim();
        }

        Matcher codigoManual = CODIGO_MANUAL.matcher(linha);
        if (codigoManual.find()) {
            return codigoManual.group().trim();
        }

        int separador = Math.max(linha.indexOf("->"), linha.indexOf("=>"));
        if (separador >= 0) {
            String depoisDoSeparador = linha.substring(separador + 2);
            Matcher token = TOKEN_CODIGO.matcher(depoisDoSeparador);
            if (token.find()) {
                return token.group().trim();
            }
        }

        return "";
    }

    private static int pontuarLinha(String linha, Set<String> termosDesafio) {
        String linhaNormalizada = normalizar(linha);
        int pontuacao = 0;
        for (String termo : termosDesafio) {
            if (linhaNormalizada.contains(termo)) {
                pontuacao += termo.contains("-") ? 4 : 1;
            }
        }
        if (LINHA_CODIGO.matcher(linha).find()) {
            pontuacao += 3;
        }
        if (linha.contains("->") || linha.contains("=>")) {
            pontuacao += 2;
        }
        return pontuacao;
    }

    private static Set<String> termosRelevantes(String texto) {
        Set<String> termos = new LinkedHashSet<>();
        Matcher matcher = TOKEN_CODIGO.matcher(texto);
        while (matcher.find()) {
            String termo = normalizar(matcher.group());
            if (termo.length() >= 4 && !palavraComum(termo)) {
                termos.add(termo);
            }
            for (String parte : termo.split("[^a-z0-9]+")) {
                if (parte.length() >= 4 && !palavraComum(parte)) {
                    termos.add(parte);
                }
            }
        }
        return termos;
    }

    private static boolean palavraComum(String termo) {
        return Set.of(
                "qual", "codigo", "chave", "para", "cofre", "terminal", "desafio",
                "resposta", "protocolo", "regra", "vault", "code", "key", "password"
        ).contains(termo);
    }

    private static String normalizar(String valor) {
        if (valor == null) {
            return "";
        }

        String semAcentos = Normalizer.normalize(valor.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return semAcentos.toLowerCase();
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
