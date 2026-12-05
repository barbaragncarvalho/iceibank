package br.iceibank.agenciaJava.services;

import br.iceibank.agenciaJava.dto.EventoDecisao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutorService;

@Component
public class EventosNuvem {

    private static final Logger log = LoggerFactory.getLogger(EventosNuvem.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    private final String topico;
    private final SnsClient sns;
    private final ExecutorService executor;
    private final RegistroEventos registro;
    private final RelogioVetorial relogio;
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Autowired
    public EventosNuvem(Environment ambiente, @Qualifier("executorProtocolo") ExecutorService executor,
                        RegistroEventos registro, RelogioVetorial relogio) {
        this(ambiente.getProperty("SNS_TOPIC_ARN", ""), criarCliente(ambiente), executor, registro, relogio);
    }

    EventosNuvem(String topico, SnsClient sns, ExecutorService executor, RegistroEventos registro,
                 RelogioVetorial relogio) {
        this.topico = topico;
        this.sns = topico == null || topico.isBlank() ? null : sns;
        this.executor = executor;
        this.registro = registro;
        this.relogio = relogio;
    }

    private static SnsClient criarCliente(Environment ambiente) {
        String topico = ambiente.getProperty("SNS_TOPIC_ARN", "");
        if (topico.isBlank()) {
            return null;
        }
        try {
            var construtor = SnsClient.builder()
                    .httpClient(UrlConnectionHttpClient.create())
                    .overrideConfiguration(c -> c.apiCallTimeout(TIMEOUT).apiCallAttemptTimeout(TIMEOUT));
            String endpoint = ambiente.getProperty("AWS_ENDPOINT_URL", "");
            if (!endpoint.isBlank()) {
                construtor.endpointOverride(URI.create(endpoint));
            }
            return construtor.build();
        } catch (RuntimeException e) {
            log.warn("Publicação no SNS desativada: não foi possível criar o cliente ({})", e.getMessage());
            return null;
        }
    }

    public boolean ativo() {
        return sns != null;
    }

    public void publicarDecisao(EventoDecisao evento) {
        if (sns == null) {
            return;
        }
        try {
            executor.execute(() -> publicar(evento));
        } catch (RuntimeException e) {
            registrarFalha(evento, e);
        }
    }

    private void publicar(EventoDecisao evento) {
        try {
            sns.publish(PublishRequest.builder()
                    .topicArn(topico)
                    .message(mapper.writeValueAsString(evento))
                    .build());
            registro.registrar("NUVEM_EVENTO_PUBLICADO", relogio.eventoLocal(), Map.of("txId", evento.txId()));
        } catch (RuntimeException e) {
            registrarFalha(evento, e);
        }
    }

    private void registrarFalha(EventoDecisao evento, Exception e) {
        registro.registrar("NUVEM_PUBLICACAO_FALHOU", relogio.eventoLocal(),
                Map.of("txId", evento.txId(), "erro", e.getClass().getSimpleName()));
    }
}
