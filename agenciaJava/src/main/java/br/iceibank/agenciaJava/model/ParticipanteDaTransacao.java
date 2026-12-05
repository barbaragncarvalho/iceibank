package br.iceibank.agenciaJava.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE,
        creatorVisibility = Visibility.NONE)
public class ParticipanteDaTransacao {

    private int agencia;
    private Operacao operacao;
    private Voto voto;
    private String motivo;
    private boolean confirmou;

    protected ParticipanteDaTransacao() {
    }

    public ParticipanteDaTransacao(int agencia, Operacao operacao) {
        this.agencia = agencia;
        this.operacao = operacao;
    }

    public int getAgencia() {
        return agencia;
    }

    public Operacao getOperacao() {
        return operacao;
    }

    public Voto getVoto() {
        return voto;
    }

    public String getMotivo() {
        return motivo;
    }

    public boolean confirmou() {
        return confirmou;
    }

    public void registrarVoto(Voto voto, String motivo) {
        this.voto = voto;
        this.motivo = motivo;
    }

    public void confirmar() {
        this.confirmou = true;
    }
}
