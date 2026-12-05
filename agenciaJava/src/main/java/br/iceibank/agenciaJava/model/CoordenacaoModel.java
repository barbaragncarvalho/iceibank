package br.iceibank.agenciaJava.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

import java.util.List;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE,
        creatorVisibility = Visibility.NONE)
public class CoordenacaoModel {

    private String txId;
    private EstadoCoordenacao estado;
    private Decisao decisao;
    private List<ParticipanteDaTransacao> participantes;

    protected CoordenacaoModel() {
    }

    public CoordenacaoModel(String txId, List<ParticipanteDaTransacao> participantes) {
        this.txId = txId;
        this.estado = EstadoCoordenacao.PREPARANDO;
        this.decisao = null;
        this.participantes = List.copyOf(participantes);
    }

    public String getTxId() {
        return txId;
    }

    public EstadoCoordenacao getEstado() {
        return estado;
    }

    public Decisao getDecisao() {
        return decisao;
    }

    public List<ParticipanteDaTransacao> getParticipantes() {
        return participantes;
    }

    public boolean todosVotaramSim() {
        return participantes.stream().allMatch(p -> p.getVoto() == Voto.SIM);
    }

    public boolean todosConfirmaram() {
        return participantes.stream().allMatch(ParticipanteDaTransacao::confirmou);
    }

    public void decidir(Decisao decisao) {
        if (this.decisao != null) {
            throw new IllegalStateException("Transação " + txId + " já foi decidida: " + this.decisao);
        }
        this.decisao = decisao;
        this.estado = EstadoCoordenacao.DECIDIDA;
    }

    public void concluir() {
        this.estado = EstadoCoordenacao.CONCLUIDA;
    }
}
