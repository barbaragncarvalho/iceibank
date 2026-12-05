package br.iceibank.agenciaJava.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

import java.math.BigDecimal;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE,
        creatorVisibility = Visibility.NONE)
public class ContaModel {

    private int id;
    private String nomeAluno;
    private BigDecimal saldo;
    private BigDecimal reservado;

    protected ContaModel() {
    }

    public ContaModel(int id, String nomeAluno, BigDecimal saldoInicial) {
        this.id = id;
        this.nomeAluno = nomeAluno;
        this.saldo = Dinheiro.normalizar(saldoInicial);
        this.reservado = Dinheiro.ZERO;
    }

    public int getId() {
        return id;
    }

    public String getNomeAluno() {
        return nomeAluno;
    }

    public BigDecimal getSaldo() {
        return saldo;
    }

    public BigDecimal getReservado() {
        return reservado;
    }

    public BigDecimal saldoDisponivel() {
        return saldo.subtract(reservado);
    }

    public boolean temDisponivel(BigDecimal valor) {
        return saldoDisponivel().compareTo(valor) >= 0;
    }

    public void depositar(BigDecimal valor) {
        saldo = saldo.add(valor);
    }

    public void sacar(BigDecimal valor) {
        if (!temDisponivel(valor)) {
            throw new IllegalStateException("Saldo disponível insuficiente na conta " + id);
        }
        saldo = saldo.subtract(valor);
    }

    /** Fase 1 do 2PC: o dinheiro continua na conta, mas deixa de estar disponível. */
    public void reservar(BigDecimal valor) {
        if (!temDisponivel(valor)) {
            throw new IllegalStateException("Saldo disponível insuficiente para reservar na conta " + id);
        }
        reservado = reservado.add(valor);
    }

    /** ABORT: devolve a reserva ao saldo disponível. */
    public void liberarReserva(BigDecimal valor) {
        reservado = reservado.subtract(valor);
    }

    /** COMMIT do débito: o dinheiro sai de fato e a reserva deixa de existir. */
    public void confirmarDebito(BigDecimal valor) {
        saldo = saldo.subtract(valor);
        reservado = reservado.subtract(valor);
    }
}
