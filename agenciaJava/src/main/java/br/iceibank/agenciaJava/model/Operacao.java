package br.iceibank.agenciaJava.model;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record Operacao(
        @NotNull TipoOperacao tipo,
        @NotNull @PositiveOrZero Integer idConta,
        @NotNull @Positive @Digits(integer = 15, fraction = 2) BigDecimal valor) {
}
