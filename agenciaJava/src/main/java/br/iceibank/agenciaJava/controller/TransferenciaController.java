package br.iceibank.agenciaJava.controller;

import br.iceibank.agenciaJava.dto.ResultadoTransferencia;
import br.iceibank.agenciaJava.dto.TransferenciaDTO;
import br.iceibank.agenciaJava.services.TransferenciaService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransferenciaController {

    private final TransferenciaService transferencias;

    public TransferenciaController(TransferenciaService transferencias) {
        this.transferencias = transferencias;
    }

    @PostMapping("/transferencias")
    public ResponseEntity<Object> transferir(@Valid @RequestBody TransferenciaDTO pedido) {
        ResultadoTransferencia resultado = transferencias.transferir(pedido);
        return ResponseEntity.status(resultado.status()).body(resultado.corpo());
    }
}
