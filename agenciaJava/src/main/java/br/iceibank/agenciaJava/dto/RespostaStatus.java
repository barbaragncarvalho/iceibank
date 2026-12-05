package br.iceibank.agenciaJava.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RespostaStatus(String decisao, String observacao) {

    public static final String EM_ANDAMENTO = "EM_ANDAMENTO";
}
