package br.iceibank.agenciaJava.services;

import br.iceibank.agenciaJava.model.Dinheiro;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;

import br.iceibank.agenciaJava.config.AgenciaConfig;

@Component
public class AlertaSaldoBaixoPublisher {

    private final ObjectProvider<RabbitTemplate> rabbit;
    private final ExecutorService executor;
    private final AgenciaConfig config;
    private final RegistroEventos registro;
    private final RelogioVetorial relogio;

    public AlertaSaldoBaixoPublisher(ObjectProvider<RabbitTemplate> rabbit,
                                     @Qualifier("executorProtocolo") ExecutorService executor,
                                     AgenciaConfig config, RegistroEventos registro, RelogioVetorial relogio) {
        this.rabbit = rabbit;
        this.executor = executor;
        this.config = config;
        this.registro = registro;
        this.relogio = relogio;
    }

    public void publicarSeSaldoBaixo(int idConta, BigDecimal saldoAtual) {
        if (saldoAtual.compareTo(Dinheiro.LIMITE_SALDO_BAIXO) >= 0) {
            return;
        }
        executor.execute(() -> {
            try {
                RabbitTemplate template = rabbit.getIfAvailable();
                if (template == null) {
                    return;
                }
                Map<String, Object> alerta = new LinkedHashMap<>();
                alerta.put("idConta", idConta);
                alerta.put("saldoAtual", saldoAtual);
                alerta.put("agencia", config.getIdAgencia());
                template.convertAndSend("iceibank.eventos", "alerta.saldo.baixo", alerta);
            } catch (RuntimeException e) {
                registro.registrar("ALERTA_SALDO_BAIXO_FALHOU", relogio.eventoLocal(),
                        Map.of("idConta", idConta, "erro", e.getClass().getSimpleName()));
            }
        });
    }
}
