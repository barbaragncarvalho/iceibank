package br.iceibank.agenciaJava.services;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AlertasService {

    private final Map<Integer, String> alertas = new ConcurrentHashMap<>();

    public void adicionar(int idConta, String texto) {
        alertas.put(idConta, texto);
    }

    public String consumir(int idConta) {
        return alertas.remove(idConta);
    }
}
