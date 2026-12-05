package br.iceibank.agenciaJava.services;

public enum PontoDeFalha {
    PARTICIPANTE_APOS_VOTAR("participante-apos-votar"),
    PARTICIPANTE_ANTES_DE_APLICAR("participante-antes-de-aplicar"),
    COORDENADOR_ANTES_DE_DECIDIR("coordenador-antes-de-decidir"),
    COORDENADOR_APOS_DECIDIR("coordenador-apos-decidir");

    private final String nome;

    PontoDeFalha(String nome) {
        this.nome = nome;
    }

    public String nome() {
        return nome;
    }
}
