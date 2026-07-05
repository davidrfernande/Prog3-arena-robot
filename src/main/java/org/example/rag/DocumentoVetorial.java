package org.example.rag;

public class DocumentoVetorial {
    private final String texto;
    private final double[] vetor;

    public DocumentoVetorial(String texto, double[] vetor) {
        this.texto = texto;
        this.vetor = vetor;
    }

    public String texto() {
        return texto;
    }

    public double[] vetor() {
        return vetor;
    }
}
