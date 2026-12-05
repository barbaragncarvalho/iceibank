package br.iceibank.agenciaJava.services;

import br.iceibank.agenciaJava.config.AgenciaConfig;
import br.iceibank.agenciaJava.dto.DecidirRequest;
import br.iceibank.agenciaJava.dto.EventoDecisao;
import br.iceibank.agenciaJava.dto.PrepararRequest;
import br.iceibank.agenciaJava.dto.RespostaDecisao;
import br.iceibank.agenciaJava.dto.RespostaStatus;
import br.iceibank.agenciaJava.dto.RespostaVoto;
import br.iceibank.agenciaJava.dto.ResumoTransferencia;
import br.iceibank.agenciaJava.exception.NegocioException;
import br.iceibank.agenciaJava.model.CoordenacaoModel;
import br.iceibank.agenciaJava.model.Decisao;
import br.iceibank.agenciaJava.model.Dinheiro;
import br.iceibank.agenciaJava.model.EstadoCoordenacao;
import br.iceibank.agenciaJava.model.Operacao;
import br.iceibank.agenciaJava.model.ParticipanteDaTransacao;
import br.iceibank.agenciaJava.model.TipoOperacao;
import br.iceibank.agenciaJava.model.Voto;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

@Service
public class CoordenadorService {

    private final AgenciaConfig config;
    private final EstadoDuravel estado;
    private final RelogioVetorial relogio;
    private final RegistroEventos registro;
    private final FalhasInjetadas falhas;
    private final ClienteInterno cliente;
    private final EventosNuvem eventosNuvem;
    private final ExecutorService executor;

    public CoordenadorService(AgenciaConfig config, EstadoDuravel estado, RelogioVetorial relogio,
                              RegistroEventos registro, FalhasInjetadas falhas, ClienteInterno cliente,
                              EventosNuvem eventosNuvem, @Qualifier("executorProtocolo") ExecutorService executor) {
        this.config = config;
        this.estado = estado;
        this.relogio = relogio;
        this.registro = registro;
        this.falhas = falhas;
        this.cliente = cliente;
        this.eventosNuvem = eventosNuvem;
        this.executor = executor;
    }

    public ResumoTransferencia coordenar(int idOrigem, int idDestino, BigDecimal valorInformado) {
        BigDecimal valor;
        try {
            valor = Dinheiro.normalizar(valorInformado);
        } catch (IllegalArgumentException e) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, e.getMessage());
        }

        String txId = UUID.randomUUID().toString();
        CoordenacaoModel coord = new CoordenacaoModel(txId, List.of(
                new ParticipanteDaTransacao(AgenciaConfig.agenciaResponsavel(idOrigem),
                        new Operacao(TipoOperacao.DEBITO, idOrigem, valor)),
                new ParticipanteDaTransacao(AgenciaConfig.agenciaResponsavel(idDestino),
                        new Operacao(TipoOperacao.CREDITO, idDestino, valor))));

        estado.comTrava(() -> {
            estado.coordenacoes().put(txId, coord);
            estado.salvar();
        });
        Map<String, Object> inicio = new LinkedHashMap<>();
        inicio.put("txId", txId);
        inicio.put("idOrigem", idOrigem);
        inicio.put("idDestino", idDestino);
        inicio.put("valor", valor);
        registro.registrar("2PC_INICIO", relogio.eventoLocal(), inicio);

        // FASE 1: pergunta a todos os participantes se podem se comprometer
        emParalelo(coord.getParticipantes(), p -> pedirVoto(txId, p));
        falhas.falhar(PontoDeFalha.COORDENADOR_ANTES_DE_DECIDIR);

        // DECISÃO: commit só se TODOS votaram SIM; qualquer outra coisa é abort.
        EventoDecisao evento = estado.comTrava(() -> {
            coord.decidir(coord.todosVotaramSim() ? Decisao.COMMIT : Decisao.ABORT);
            estado.salvar();
            return EventoDecisao.de(coord, config.getIdAgencia());
        });
        registro.registrar("2PC_DECISAO_" + evento.resultado(), relogio.eventoLocal(), Map.of("txId", txId));
        falhas.falhar(PontoDeFalha.COORDENADOR_APOS_DECIDIR);
        publicarNaNuvem(evento);

        // FASE 2: comunica a decisão a todos
        emParalelo(coord.getParticipantes(), p -> entregarDecisao(txId, coord, p));
        concluirSeTudoConfirmado(coord);
        return resumo(coord);
    }

    private void publicarNaNuvem(EventoDecisao evento) {
        try {
            eventosNuvem.publicarDecisao(evento);
        } catch (RuntimeException e) {
            registro.registrar("NUVEM_PUBLICACAO_FALHOU", relogio.eventoLocal(),
                    Map.of("txId", evento.txId(), "erro", e.getClass().getSimpleName()));
        }
    }

    private void pedirVoto(String txId, ParticipanteDaTransacao p) {
        try {
            int[] vetorEnvio = relogio.aoEnviar();
            registro.registrar("2PC_PREPARAR_ENVIADO", vetorEnvio,
                    Map.of("txId", txId, "para", p.getAgencia(), "operacao", p.getOperacao()));
            RespostaVoto resposta = cliente.preparar(p.getAgencia(),
                    new PrepararRequest(txId, p.getOperacao(), config.getIdAgencia(), vetorEnvio));
            if (resposta == null || resposta.voto() == null) {
                throw new IllegalStateException("Resposta de voto inválida");
            }
            relogio.aoReceber(resposta.vetorEnvio());
            estado.comTrava(() -> p.registrarVoto(resposta.voto(), resposta.motivo()));
        } catch (RuntimeException e) {
            estado.comTrava(() -> p.registrarVoto(Voto.NAO, "Agência não respondeu a tempo."));
            registro.registrar("2PC_VOTO_TIMEOUT", relogio.eventoLocal(),
                    Map.of("txId", txId, "agencia", p.getAgencia()));
        }
    }

    private void entregarDecisao(String txId, CoordenacaoModel coord, ParticipanteDaTransacao p) {
        if (estado.comTrava(p::confirmou)) {
            return;
        }
        Decisao decisao = estado.comTrava(coord::getDecisao);
        try {
            int[] vetorEnvio = relogio.aoEnviar();
            registro.registrar("2PC_DECISAO_ENVIADA", vetorEnvio,
                    Map.of("txId", txId, "para", p.getAgencia(), "decisao", decisao));
            RespostaDecisao resposta = cliente.decidir(p.getAgencia(), new DecidirRequest(txId, decisao, vetorEnvio));
            if (resposta != null) {
                relogio.aoReceber(resposta.vetorEnvio());
            }
            estado.comTrava(p::confirmar);
        } catch (RuntimeException e) {

        }
    }

    private void concluirSeTudoConfirmado(CoordenacaoModel coord) {
        boolean concluiu = estado.comTrava(() -> {
            if (coord.getEstado() == EstadoCoordenacao.DECIDIDA && coord.todosConfirmaram()) {
                coord.concluir();
                estado.salvar();
                return true;
            }
            return false;
        });
        if (concluiu) {
            registro.registrar("2PC_CONCLUIDA", relogio.eventoLocal(),
                    Map.of("txId", coord.getTxId(), "decisao", estado.comTrava(coord::getDecisao)));
        }
    }

    private ResumoTransferencia resumo(CoordenacaoModel coord) {
        return estado.comTrava(() -> {
            Decisao decisao = coord.getDecisao();
            List<String> motivos = coord.getParticipantes().stream()
                    .filter(p -> p.getVoto() != Voto.SIM).map(ParticipanteDaTransacao::getMotivo).toList();
            List<Integer> pendentes = coord.getParticipantes().stream()
                    .filter(p -> !p.confirmou()).map(ParticipanteDaTransacao::getAgencia).toList();
            boolean concluida = decisao == Decisao.COMMIT;
            return new ResumoTransferencia(coord.getTxId(), decisao, motivos, pendentes,
                    concluida ? "Transferência concluída." : "Transferência não realizada.",
                    concluida ? null : String.join(" ", motivos));
        });
    }

    private void emParalelo(List<ParticipanteDaTransacao> participantes, Consumer<ParticipanteDaTransacao> tarefa) {
        CompletableFuture.allOf(participantes.stream()
                .map(p -> CompletableFuture.runAsync(() -> tarefa.accept(p), executor))
                .toArray(CompletableFuture[]::new)).join();
    }

    @Scheduled(fixedDelayString = "${INTERVALO_REENTREGA_MS:3000}")
    public void reentregarPendentes() {
        List<CoordenacaoModel> decididas = estado.comTrava(() -> estado.coordenacoes().values().stream()
                .filter(c -> c.getEstado() == EstadoCoordenacao.DECIDIDA).toList());
        for (CoordenacaoModel coord : decididas) {
            List<ParticipanteDaTransacao> faltam = estado.comTrava(() -> coord.getParticipantes().stream()
                    .filter(p -> !p.confirmou()).toList());
            emParalelo(faltam, p -> entregarDecisao(coord.getTxId(), coord, p));
            concluirSeTudoConfirmado(coord);
        }
    }

    @PostConstruct
    void recuperar() {
        List<String> abortadas = estado.comTrava(() -> {
            List<String> ids = new ArrayList<>();
            for (CoordenacaoModel coord : estado.coordenacoes().values()) {
                if (coord.getEstado() == EstadoCoordenacao.PREPARANDO) {
                    coord.decidir(Decisao.ABORT);
                    ids.add(coord.getTxId());
                }
            }
            if (!ids.isEmpty()) {
                estado.salvar();
            }
            return ids;
        });
        abortadas.forEach(txId ->
                registro.registrar("2PC_ABORTO_PRESUMIDO", relogio.eventoLocal(), Map.of("txId", txId)));
    }

    public RespostaStatus statusDe(String txId) {
        return estado.comTrava(() -> {
            CoordenacaoModel coord = estado.coordenacoes().get(txId);
            if (coord == null) {
                return new RespostaStatus(Decisao.ABORT.name(), "transação desconhecida (aborto presumido)");
            }
            if (coord.getDecisao() != null) {
                return new RespostaStatus(coord.getDecisao().name(), null);
            }
            return new RespostaStatus(RespostaStatus.EM_ANDAMENTO, null);
        });
    }
}
