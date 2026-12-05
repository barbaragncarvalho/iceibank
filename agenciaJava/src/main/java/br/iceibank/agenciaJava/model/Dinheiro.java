package br.iceibank.agenciaJava.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Dinheiro {

    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    public static final BigDecimal LIMITE_SALDO_BAIXO = new BigDecimal("50.00");

    private Dinheiro() {
    }

    public static BigDecimal normalizar(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("Valor ausente.");
        }
        try {
            return valor.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("O valor deve ter no máximo 2 casas decimais.", e);
        }
    }
}
