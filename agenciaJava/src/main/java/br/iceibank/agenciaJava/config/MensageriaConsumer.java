package br.iceibank.agenciaJava.config;

import br.iceibank.agenciaJava.services.AlertasService;
import br.iceibank.agenciaJava.services.ContaService;
import br.iceibank.agenciaJava.services.RegistroEventos;
import br.iceibank.agenciaJava.services.RelogioVetorial;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class MensageriaConsumer {

    private final RelogioVetorial relogio;
    private final RegistroEventos registro;
    private final ContaService contas;
    private final AlertasService alertas;

    public MensageriaConsumer(RelogioVetorial relogio, RegistroEventos registro, ContaService contas,
                              AlertasService alertas) {
        this.relogio = relogio;
        this.registro = registro;
        this.contas = contas;
        this.alertas = alertas;
    }

    @RabbitListener(queues = "#{filaAgencia.name}")
    public void receberCreditoRemoto(Map<String, Object> mensagem) {
        int idConta = ((Number) mensagem.get("idConta")).intValue();
        BigDecimal valor = new BigDecimal(mensagem.get("valor").toString());
        int origemAgencia = ((Number) mensagem.get("origemAgencia")).intValue();

        int[] ts = relogio.aoReceber(extrairVetor(mensagem.get("vetorEnvio")));

        Map<String, Object> detalhes = new LinkedHashMap<>();
        detalhes.put("idConta", idConta);
        detalhes.put("valor", valor);
        detalhes.put("origemAgencia", origemAgencia);

        if (!contas.creditarDaFila(idConta, valor)) {
            detalhes.put("motivo", "conta não encontrada");
            registro.registrar("CREDITO_REMOTO_FALHOU", ts, detalhes);
            return;
        }
        registro.registrar("TRANSFERENCIA_CREDITO_REMOTO", ts, detalhes);
    }

    @RabbitListener(queues = "#{filaAlertas.name}")
    public void receberAlertaSaldoBaixo(Map<String, Object> alerta) {
        int idConta = ((Number) alerta.get("idConta")).intValue();
        double saldoAtual = ((Number) alerta.get("saldoAtual")).doubleValue();

        String textoAlerta = "⚠️ Atenção! Conta com saldo baixo: R$ " + saldoAtual + "!";
        System.out.println("\n" + textoAlerta + "\n");

        alertas.adicionar(idConta, textoAlerta);
    }

    private static int[] extrairVetor(Object bruto) {
        if (bruto instanceof List<?> lista) {
            return lista.stream().mapToInt(item -> ((Number) item).intValue()).toArray();
        }
        return null;
    }
}
