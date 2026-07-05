package org.example.rag;

public class RespostaRAG {
    private final String codigo;
    private final String chunkUsado;
    private final String respostaBruta;

    public RespostaRAG(String codigo, String chunkUsado, String respostaBruta) {
        this.codigo = codigo;
        this.chunkUsado = chunkUsado;
        this.respostaBruta = respostaBruta;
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
}
