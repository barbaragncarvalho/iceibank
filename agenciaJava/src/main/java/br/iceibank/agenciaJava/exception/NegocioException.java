package br.iceibank.agenciaJava.exception;

import org.springframework.http.HttpStatus;

public class NegocioException extends RuntimeException {

    private final HttpStatus status;

    public NegocioException(HttpStatus status, String mensagem) {
        super(mensagem);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public static NegocioException contaNaoEncontrada() {
        return new NegocioException(HttpStatus.NOT_FOUND, "Conta não encontrada nesta agência.");
    }

    public static NegocioException saldoInsuficiente() {
        return new NegocioException(HttpStatus.UNPROCESSABLE_ENTITY, "Saldo insuficiente.");
    }
}
