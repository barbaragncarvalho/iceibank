package br.iceibank.agenciaJava.services;

import br.iceibank.agenciaJava.config.AgenciaConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

@Component
public class FalhasInjetadas {

    private final AgenciaConfig config;
    private final Runnable derrubador;

    @Autowired
    public FalhasInjetadas(AgenciaConfig config) {
        this(config, () -> Runtime.getRuntime().halt(1));
    }

    FalhasInjetadas(AgenciaConfig config, Runnable derrubador) {
        this.config = config;
        this.derrubador = derrubador;
    }

    public void falhar(PontoDeFalha ponto) {
        if (!ponto.nome().equals(config.getFalha2pc())) {
            return;
        }
        Path marcador = config.getDiretorioDados()
                .resolve("falha-" + config.getIdAgencia() + "-" + ponto.nome() + ".consumida");
        try {
            Files.createFile(marcador);
            Files.writeString(marcador, Instant.now().toString());
        } catch (FileAlreadyExistsException jaConsumida) {
            return;
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gravar o marcador de falha " + marcador, e);
        }
        System.err.println("[FALHA INJETADA] " + ponto.nome() + ": derrubando a agência "
                + config.getIdAgencia() + " agora");
        derrubador.run();
    }
}
