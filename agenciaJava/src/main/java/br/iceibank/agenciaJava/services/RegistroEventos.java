package br.iceibank.agenciaJava.services;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

public class RegistroEventos {
    private final String nomeAgencia;
    private final Path caminhoArquivo;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public RegistroEventos(String nomeAgencia, Path pastaDados) throws IOException {
        this.nomeAgencia = nomeAgencia;
        Files.createDirectories(pastaDados);
        this.caminhoArquivo = pastaDados.resolve("eventos-" + nomeAgencia + ".jsonl");
    }

    public synchronized Map<String, Object> registrar(String tipo, int[] timestampVetorial,
                                                     Map<String, Object> detalhes) {
        Map<String, Object> evento = new LinkedHashMap<>();
        evento.put("agencia", nomeAgencia);
        evento.put("tipo", tipo);
        evento.put("timestampVetorial", timestampVetorial);
        evento.put("horaParede", Instant.now().toString());
        evento.put("detalhes", detalhes);

        try {
            String linha = mapper.writeValueAsString(evento) + System.lineSeparator();
            Files.writeString(caminhoArquivo, linha, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException | JacksonException e) {
            System.err.println("Erro ao gravar log de evento: " + e.getMessage());
        }
        System.out.println("[Vetorial " + Arrays.toString(timestampVetorial) + "] " + tipo + " " + detalhes);
        return evento;
    }
}
