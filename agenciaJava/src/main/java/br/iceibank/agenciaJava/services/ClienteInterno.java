package br.iceibank.agenciaJava.services;

import br.iceibank.agenciaJava.config.AgenciaConfig;
import br.iceibank.agenciaJava.dto.DecidirRequest;
import br.iceibank.agenciaJava.dto.PrepararRequest;
import br.iceibank.agenciaJava.dto.RespostaDecisao;
import br.iceibank.agenciaJava.dto.RespostaStatus;
import br.iceibank.agenciaJava.dto.RespostaVoto;
import br.iceibank.agenciaJava.dto.ResultadoTransferencia;
import br.iceibank.agenciaJava.dto.TransferenciaDTO;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

@Component
public class ClienteInterno {

    private static final Duration TIMEOUT_CONEXAO = Duration.ofSeconds(1);

    private final AgenciaConfig config;
    private final RestClient comTimeoutCurto;
    private final RestClient comTimeoutDeEncaminhamento;

    public ClienteInterno(AgenciaConfig config) {
        this.config = config;
        this.comTimeoutCurto = criar(config.getTimeoutVoto());
        this.comTimeoutDeEncaminhamento = criar(config.getTimeoutEncaminhamento());
    }

    private RestClient criar(Duration timeoutDeResposta) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT_CONEXAO).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(timeoutDeResposta);
        return RestClient.builder()
                .requestFactory(fabrica)
                .defaultHeader("x-token-interno", config.getTokenInterno())
                .build();
    }

    /** Fase 1: pede o voto de um participante. */
    public RespostaVoto preparar(int agencia, PrepararRequest pedido) {
        return comTimeoutCurto.post()
                .uri(config.getUrlAgencia(agencia) + "/2pc/preparar")
                .contentType(MediaType.APPLICATION_JSON)
                .body(pedido)
                .retrieve()
                .body(RespostaVoto.class);
    }

    /** Fase 2: entrega a decisão a um participante. */
    public RespostaDecisao decidir(int agencia, DecidirRequest pedido) {
        return comTimeoutCurto.post()
                .uri(config.getUrlAgencia(agencia) + "/2pc/decidir")
                .contentType(MediaType.APPLICATION_JSON)
                .body(pedido)
                .retrieve()
                .body(RespostaDecisao.class);
    }

    /** Participante em dúvida pergunta ao coordenador qual foi a decisão. */
    public RespostaStatus status(int agenciaCoordenadora, String txId) {
        return comTimeoutCurto.get()
                .uri(config.getUrlAgencia(agenciaCoordenadora) + "/2pc/status/{txId}", txId)
                .retrieve()
                .body(RespostaStatus.class);
    }

    public ResultadoTransferencia coordenar(int agenciaLider, TransferenciaDTO pedido) {
        return comTimeoutDeEncaminhamento.post()
                .uri(config.getUrlAgencia(agenciaLider) + "/2pc/coordenar")
                .contentType(MediaType.APPLICATION_JSON)
                .body(pedido)
                .exchange((requisicao, resposta) -> new ResultadoTransferencia(
                        resposta.getStatusCode().value(),
                        resposta.bodyTo(new ParameterizedTypeReference<Map<String, Object>>() {
                        })));
    }
}
