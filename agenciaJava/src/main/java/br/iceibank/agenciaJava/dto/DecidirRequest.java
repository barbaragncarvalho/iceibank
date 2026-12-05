package br.iceibank.agenciaJava.dto;

import br.iceibank.agenciaJava.model.Decisao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecidirRequest(
        @NotBlank @Size(max = 100) String txId,
        @NotNull Decisao decisao,
        int[] vetorEnvio) {
}
