package br.iceibank.agenciaJava.services;

import br.iceibank.agenciaJava.config.AgenciaConfig;
import br.iceibank.agenciaJava.dto.ResultadoTransferencia;
import br.iceibank.agenciaJava.dto.ResumoTransferencia;
import br.iceibank.agenciaJava.dto.TransferenciaDTO;
import br.iceibank.agenciaJava.exception.NegocioException;
import br.iceibank.agenciaJava.model.Decisao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class TransferenciaService {

    private static final Logger log = LoggerFactory.getLogger(TransferenciaService.class);

    private final AgenciaConfig config;
    private final BullyService bully;
    private final CoordenadorService coordenador;
    private final ClienteInterno cliente;

    public TransferenciaService(AgenciaConfig config, BullyService bully, CoordenadorService coordenador,
                                ClienteInterno cliente) {
        this.config = config;
        this.bully = bully;
        this.coordenador = coordenador;
        this.cliente = cliente;
    }

    public ResultadoTransferencia transferir(TransferenciaDTO pedido) {
        if (pedido.idOrigem().equals(pedido.idDestino())) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "Origem e destino devem ser diferentes.");
        }
        Integer lider = bully.getLiderAtual();
        if (lider == null) {
            throw new NegocioException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Sem líder eleito no momento. Tente novamente.");
        }
        try {
            if (lider == config.getIdAgencia()) {
                return coordenarAqui(pedido);
            }
            return cliente.coordenar(lider, pedido);
        } catch (NegocioException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("Coordenador {} indisponível: {}", lider, e.toString());
            return new ResultadoTransferencia(HttpStatus.SERVICE_UNAVAILABLE.value(), Map.of("erro",
                    "Coordenador indisponível. Nada foi aplicado ou o 2PC resolverá sozinho; "
                            + "confira o saldo antes de tentar de novo."));
        }
    }

    public ResultadoTransferencia coordenarARequisicao(TransferenciaDTO pedido) {
        Integer lider = bully.getLiderAtual();
        if (lider == null || lider != config.getIdAgencia()) {
            return new ResultadoTransferencia(HttpStatus.CONFLICT.value(), Map.of("erro", "Esta agência não é a líder."));
        }
        return coordenarAqui(pedido);
    }

    private ResultadoTransferencia coordenarAqui(TransferenciaDTO pedido) {
        ResumoTransferencia resumo = coordenador.coordenar(pedido.idOrigem(), pedido.idDestino(), pedido.valor());
        HttpStatus status = resumo.resultado() == Decisao.COMMIT ? HttpStatus.OK : HttpStatus.UNPROCESSABLE_ENTITY;
        return new ResultadoTransferencia(status.value(), resumo);
    }
}
