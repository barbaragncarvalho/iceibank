package br.iceibank.agenciaJava.controller;

import br.iceibank.agenciaJava.dto.ContaView;
import br.iceibank.agenciaJava.dto.CriarContaDTO;
import br.iceibank.agenciaJava.dto.SincronizacaoDTO;
import br.iceibank.agenciaJava.dto.ValorDTO;
import br.iceibank.agenciaJava.services.ContaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/contas")
public class ContaController {

    private final ContaService contas;

    public ContaController(ContaService contas) {
        this.contas = contas;
    }

    @PostMapping
    public ResponseEntity<ContaView> criarConta(@Valid @RequestBody CriarContaDTO pedido) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contas.criar(pedido));
    }

    @GetMapping("/{id}")
    public ContaView consultarSaldo(@PathVariable int id) {
        return contas.obter(id);
    }

    @PostMapping("/{id}/depositar")
    public ContaView depositar(@PathVariable int id, @Valid @RequestBody ValorDTO pedido) {
        return contas.depositar(id, pedido.valor());
    }

    @PostMapping("/{id}/sacar")
    public ContaView sacar(@PathVariable int id, @Valid @RequestBody ValorDTO pedido) {
        return contas.sacar(id, pedido.valor());
    }

    @PostMapping("/{id}/sincronizar")
    public ContaView sincronizarOperacaoPendente(@PathVariable int id, @Valid @RequestBody SincronizacaoDTO pedido) {
        return contas.sincronizar(id, pedido);
    }
}
