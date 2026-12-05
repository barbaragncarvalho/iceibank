package br.iceibank.agenciaJava.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record SincronizacaoDTO(
        @NotBlank String tipo,
        @NotNull @Positive(message = "deve ser maior que zero") @Digits(integer = 15, fraction = 2) BigDecimal valor,
        int[] vetorConhecido,
        Integer contaDestino) {
}
