package br.iceibank.agenciaJava.exception;

import java.util.Map;

public class ConflitoSincronizacaoException extends RuntimeException {

    private final transient Map<String, Object> corpo;

    public ConflitoSincronizacaoException(Map<String, Object> corpo) {
        super("Conflito de sincronização");
        this.corpo = corpo;
    }

    public Map<String, Object> getCorpo() {
        return corpo;
    }
}
