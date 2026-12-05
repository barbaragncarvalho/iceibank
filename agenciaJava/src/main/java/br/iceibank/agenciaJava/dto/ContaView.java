package br.iceibank.agenciaJava.dto;

import br.iceibank.agenciaJava.model.ContaModel;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContaView(
        String alerta,
        int id,
        int agencia,
        String nomeAluno,
        BigDecimal saldo,
        BigDecimal saldoInicial,
        BigDecimal reservado,
        BigDecimal disponivel,
        int[] vetorAtual) {

    public static ContaView de(ContaModel conta, int agencia, int[] vetorAtual, String alerta) {
        return new ContaView(alerta, conta.getId(), agencia, conta.getNomeAluno(), conta.getSaldo(),
                conta.getSaldo(), conta.getReservado(), conta.saldoDisponivel(), vetorAtual);
    }
}
