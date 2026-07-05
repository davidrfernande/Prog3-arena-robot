package org.example.rag;

public class RespostaRAG {
    private final String codigo;
    private final String chunkUsado;
    private final String respostaBruta;
    private final double similaridade;
    private final int chunksUsados;

    public RespostaRAG(String codigo, String chunkUsado, String respostaBruta) {
        this(codigo, chunkUsado, respostaBruta, 0.0, 1);
    }

    public RespostaRAG(String codigo, String chunkUsado, String respostaBruta, double similaridade, int chunksUsados) {
        this.codigo = codigo;
        this.chunkUsado = chunkUsado;
        this.respostaBruta = respostaBruta;
        this.similaridade = similaridade;
        this.chunksUsados = chunksUsados;
    }

    public String codigo() {
        return codigo;
    }

    public String chunkUsado() {
        return chunkUsado;
    }

    public String respostaBruta() {
        return respostaBruta;
    }

    public double similaridade() {
        return similaridade;
    }

    public int chunksUsados() {
        return chunksUsados;
    }
}
