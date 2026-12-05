package br.iceibank.agenciaJava.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record TransferenciaDTO(
        @NotNull @PositiveOrZero Integer idOrigem,
        @NotNull @PositiveOrZero Integer idDestino,
        @NotNull @Positive(message = "deve ser maior que zero") @Digits(integer = 15, fraction = 2) BigDecimal valor) {
}
