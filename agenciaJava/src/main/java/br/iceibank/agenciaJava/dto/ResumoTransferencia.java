package br.iceibank.agenciaJava.dto;

import br.iceibank.agenciaJava.model.Decisao;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResumoTransferencia(
        String txId,
        Decisao resultado,
        List<String> motivos,
        List<Integer> pendentesDeConfirmacao,
        String mensagem,
        String erro) {
}
