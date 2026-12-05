package br.iceibank.agenciaJava.dto;

import br.iceibank.agenciaJava.model.CoordenacaoModel;
import br.iceibank.agenciaJava.model.Decisao;
import br.iceibank.agenciaJava.model.TipoOperacao;

import java.math.BigDecimal;
import java.time.Instant;

public record EventoDecisao(
        String txId,
        Decisao resultado,
        int idOrigem,
        int idDestino,
        BigDecimal valor,
        int coordenador,
        String decididaEm) {

    public static EventoDecisao de(CoordenacaoModel coord, int idCoordenador) {
        var debito = coord.getParticipantes().stream()
                .filter(p -> p.getOperacao().tipo() == TipoOperacao.DEBITO).findFirst().orElseThrow().getOperacao();
        var credito = coord.getParticipantes().stream()
                .filter(p -> p.getOperacao().tipo() == TipoOperacao.CREDITO).findFirst().orElseThrow().getOperacao();
        return new EventoDecisao(coord.getTxId(), coord.getDecisao(), debito.idConta(), credito.idConta(),
                debito.valor(), idCoordenador, Instant.now().toString());
    }
}
