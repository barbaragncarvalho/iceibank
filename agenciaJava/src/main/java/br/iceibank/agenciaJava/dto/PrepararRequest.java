package br.iceibank.agenciaJava.dto;

import br.iceibank.agenciaJava.model.Operacao;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PrepararRequest(
        @NotBlank @Size(max = 100) String txId,
        @NotNull @Valid Operacao operacao,
        @NotNull @Min(0) @Max(2) Integer coordenador,
        int[] vetorEnvio) {
}
