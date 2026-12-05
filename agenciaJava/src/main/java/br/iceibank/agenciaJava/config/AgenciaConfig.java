package br.iceibank.agenciaJava.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

@Component
public class AgenciaConfig {

    private static final Logger LOG = LoggerFactory.getLogger(AgenciaConfig.class);

    public static final int NUMERO_AGENCIAS = 3;
    private static final int OFFSET_PADRAO = 47;

    private final int idAgencia;
    private final int portaBase;
    private final List<String> hosts;
    private final Path diretorioDados;
    private final String tokenInterno;
    private final String falha2pc;
    private final Duration timeoutVoto;
    private final Duration timeoutEncaminhamento;
    private final Environment ambiente;

    public AgenciaConfig(Environment ambiente) {
        this.ambiente = ambiente;
        this.idAgencia = lerInteiro("AGENCIA_ID", ambiente.getProperty("agencia.id", Integer.class, 0));
        if (idAgencia < 0 || idAgencia >= NUMERO_AGENCIAS) {
            throw new IllegalStateException("Defina AGENCIA_ID com um valor de 0 a " + (NUMERO_AGENCIAS - 1) + ".");
        }

        int offset = ambiente.getProperty("app.offset", Integer.class, OFFSET_PADRAO);
        this.portaBase = lerInteiro("PORTA_BASE", 4000 + offset);

        this.hosts = List.of(ambiente.getProperty("AGENCIAS_HOSTS", "localhost,localhost,localhost").split(","))
                .stream().map(String::trim).toList();
        if (hosts.size() != NUMERO_AGENCIAS) {
            throw new IllegalStateException("AGENCIAS_HOSTS deve listar exatamente " + NUMERO_AGENCIAS + " hosts.");
        }

        this.diretorioDados = Path.of(ambiente.getProperty("DATA_DIR", "data"));

        this.tokenInterno = ambiente.getProperty("TOKEN_INTERNO", "");
        if (tokenInterno.isBlank()) {
            throw new IllegalStateException("Defina TOKEN_INTERNO (segredo compartilhado entre as agências).");
        }

        this.falha2pc = ambiente.getProperty("FALHA_2PC", "");

        // Prazos do protocolo (funcionalidade adicional da Sprint 4, que sãoconfiguráveis por ambiente).
        this.timeoutVoto = Duration.ofMillis(lerPrazo("TIMEOUT_VOTO_MS", 2000));
        this.timeoutEncaminhamento = Duration.ofMillis(lerPrazo("TIMEOUT_ENCAMINHAMENTO_MS", 15000));
        long reentregaMs = lerPrazo("INTERVALO_REENTREGA_MS", 3000);
        long resolucaoMs = lerPrazo("INTERVALO_RESOLUCAO_MS", 3000);
        LOG.info("Prazos do 2PC: voto={}ms, encaminhamento={}ms, reentrega={}ms, resolucao-de-duvida={}ms",
                timeoutVoto.toMillis(), timeoutEncaminhamento.toMillis(), reentregaMs, resolucaoMs);
    }

    private long lerPrazo(String nome, int padrao) {
        int valor = lerInteiro(nome, padrao);
        if (valor <= 0) {
            throw new IllegalStateException(nome + " deve ser um número de milissegundos maior que zero (recebido: " + valor + ").");
        }
        return valor;
    }

    private int lerInteiro(String nome, int padrao) {
        Integer valor = ambiente.getProperty(nome, Integer.class);
        return valor != null ? valor : padrao;
    }

    public int getIdAgencia() {
        return idAgencia;
    }

    public int getPorta() {
        return portaBase + idAgencia;
    }

    public String getUrlAgencia(int idAgenciaDestino) {
        if (idAgenciaDestino < 0 || idAgenciaDestino >= NUMERO_AGENCIAS) {
            throw new IllegalArgumentException("Agência inexistente: " + idAgenciaDestino);
        }
        String sobrescrita = ambiente.getProperty("AGENCIA_URL_" + idAgenciaDestino);
        if (sobrescrita != null && !sobrescrita.isBlank()) {
            return sobrescrita;
        }
        return "http://" + hosts.get(idAgenciaDestino) + ":" + (portaBase + idAgenciaDestino);
    }

    public Path getDiretorioDados() {
        return diretorioDados;
    }

    public String getTokenInterno() {
        return tokenInterno;
    }

    public String getFalha2pc() {
        return falha2pc;
    }

    public Duration getTimeoutVoto() {
        return timeoutVoto;
    }

    public Duration getTimeoutEncaminhamento() {
        return timeoutEncaminhamento;
    }

    public static int agenciaResponsavel(int idConta) {
        return Math.floorMod(idConta, NUMERO_AGENCIAS);
    }
}