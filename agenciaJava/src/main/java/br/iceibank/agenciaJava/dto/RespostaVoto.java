package br.iceibank.agenciaJava.dto;

import br.iceibank.agenciaJava.model.Voto;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RespostaVoto(Voto voto, String motivo, int[] vetorEnvio) {
}
