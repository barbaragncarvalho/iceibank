package br.iceibank.agenciaJava.controller;

import br.iceibank.agenciaJava.dto.DecidirRequest;
import br.iceibank.agenciaJava.dto.PrepararRequest;
import br.iceibank.agenciaJava.dto.RespostaDecisao;
import br.iceibank.agenciaJava.dto.RespostaStatus;
import br.iceibank.agenciaJava.dto.RespostaVoto;
import br.iceibank.agenciaJava.dto.ResultadoTransferencia;
import br.iceibank.agenciaJava.dto.TransferenciaDTO;
import br.iceibank.agenciaJava.services.CoordenadorService;
import br.iceibank.agenciaJava.services.EstadoDuravel;
import br.iceibank.agenciaJava.services.ParticipanteService;
import br.iceibank.agenciaJava.services.RelogioVetorial;
import br.iceibank.agenciaJava.services.TransferenciaService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/2pc")
public class ProtocoloController {

    private final ParticipanteService participante;
    private final CoordenadorService coordenador;
    private final TransferenciaService transferencias;
    private final EstadoDuravel estado;
    private final RelogioVetorial relogio;

    public ProtocoloController(ParticipanteService participante, CoordenadorService coordenador,
                               TransferenciaService transferencias, EstadoDuravel estado, RelogioVetorial relogio) {
        this.participante = participante;
        this.coordenador = coordenador;
        this.transferencias = transferencias;
        this.estado = estado;
        this.relogio = relogio;
    }

    /** Fase 1: o participante vota. */
    @PostMapping("/preparar")
    public RespostaVoto preparar(@Valid @RequestBody PrepararRequest pedido) {
        return participante.preparar(pedido);
    }

    /** Fase 2: o participante recebe a decisão (idempotente). */
    @PostMapping("/decidir")
    public RespostaDecisao decidir(@Valid @RequestBody DecidirRequest pedido) {
        return participante.decidir(pedido);
    }

    /** Participante em dúvida pergunta ao coordenador qual foi a decisão. */
    @GetMapping("/status/{txId}")
    public RespostaStatus status(@PathVariable String txId) {
        return coordenador.statusDe(txId);
    }

    /** Outra agência pede para esta líder coordenar uma transferência. */
    @PostMapping("/coordenar")
    public ResponseEntity<Object> coordenar(@Valid @RequestBody TransferenciaDTO pedido) {
        ResultadoTransferencia resultado = transferencias.coordenarARequisicao(pedido);
        return ResponseEntity.status(resultado.status()).body(resultado.corpo());
    }

    @GetMapping("/transacoes")
    public Map<String, Object> transacoes() {
        Map<String, Object> resposta = new LinkedHashMap<>(estado.instantaneoDeTransacoes());
        resposta.put("vetor", relogio.obterVetorAtual());
        return resposta;
    }
}
