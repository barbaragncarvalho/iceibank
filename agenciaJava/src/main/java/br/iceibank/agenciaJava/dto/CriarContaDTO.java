package br.iceibank.agenciaJava.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CriarContaDTO(
        @NotNull Integer id,
        @NotBlank String nomeAluno,
        @PositiveOrZero @Digits(integer = 15, fraction = 2) BigDecimal saldoInicial) {

    public BigDecimal saldoInicialOuZero() {
        return saldoInicial != null ? saldoInicial : BigDecimal.ZERO;
    }
}
