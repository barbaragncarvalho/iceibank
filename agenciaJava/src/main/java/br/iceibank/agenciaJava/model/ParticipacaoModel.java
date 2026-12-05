package br.iceibank.agenciaJava.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE,
        creatorVisibility = Visibility.NONE)
public class ParticipacaoModel {

    private String txId;
    private int coordenador;
    private Operacao operacao;
    private EstadoParticipacao estado;
    private String motivo;

    protected ParticipacaoModel() {
    }

    private ParticipacaoModel(String txId, int coordenador, Operacao operacao, EstadoParticipacao estado,
                              String motivo) {
        this.txId = txId;
        this.coordenador = coordenador;
        this.operacao = operacao;
        this.estado = estado;
        this.motivo = motivo;
    }

    public static ParticipacaoModel preparada(String txId, int coordenador, Operacao operacao) {
        return new ParticipacaoModel(txId, coordenador, operacao, EstadoParticipacao.PREPARADO, null);
    }

    public static ParticipacaoModel recusada(String txId, int coordenador, Operacao operacao, String motivo) {
        return new ParticipacaoModel(txId, coordenador, operacao, EstadoParticipacao.ABORTADO, motivo);
    }

    public static String chave(String txId, TipoOperacao tipo) {
        return txId + ":" + tipo;
    }

    public String chave() {
        return chave(txId, operacao.tipo());
    }

    public String getTxId() {
        return txId;
    }

    public int getCoordenador() {
        return coordenador;
    }

    public Operacao getOperacao() {
        return operacao;
    }

    public EstadoParticipacao getEstado() {
        return estado;
    }

    public String getMotivo() {
        return motivo;
    }

    public boolean estaPreparada() {
        return estado == EstadoParticipacao.PREPARADO;
    }

    public void marcarCommitada() {
        estado = EstadoParticipacao.COMMITADO;
    }

    public void marcarAbortada() {
        estado = EstadoParticipacao.ABORTADO;
    }
}
