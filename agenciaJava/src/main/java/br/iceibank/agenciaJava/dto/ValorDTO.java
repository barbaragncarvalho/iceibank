package br.iceibank.agenciaJava.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ValorDTO(
        @NotNull(message = "é obrigatório") @Positive(message = "deve ser maior que zero")
        @Digits(integer = 15, fraction = 2) BigDecimal valor) {
}
