package br.iceibank.agenciaJava.services;

import br.iceibank.agenciaJava.dto.DecidirRequest;
import br.iceibank.agenciaJava.dto.PrepararRequest;
import br.iceibank.agenciaJava.dto.RespostaDecisao;
import br.iceibank.agenciaJava.dto.RespostaStatus;
import br.iceibank.agenciaJava.dto.RespostaVoto;
import br.iceibank.agenciaJava.exception.NegocioException;
import br.iceibank.agenciaJava.model.ContaModel;
import br.iceibank.agenciaJava.model.Decisao;
import br.iceibank.agenciaJava.model.Dinheiro;
import br.iceibank.agenciaJava.model.EstadoParticipacao;
import br.iceibank.agenciaJava.model.Operacao;
import br.iceibank.agenciaJava.model.ParticipacaoModel;
import br.iceibank.agenciaJava.model.TipoOperacao;
import br.iceibank.agenciaJava.model.Voto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ParticipanteService {

    private static final Logger log = LoggerFactory.getLogger(ParticipanteService.class);

    private final EstadoDuravel estado;
    private final RelogioVetorial relogio;
    private final RegistroEventos registro;
    private final FalhasInjetadas falhas;
    private final ClienteInterno cliente;
    private final AlertaSaldoBaixoPublisher alertas;
    private final Set<String> avisouBloqueio = ConcurrentHashMap.newKeySet();

    public ParticipanteService(EstadoDuravel estado, RelogioVetorial relogio, RegistroEventos registro,
                               FalhasInjetadas falhas, ClienteInterno cliente, AlertaSaldoBaixoPublisher alertas) {
        this.estado = estado;
        this.relogio = relogio;
        this.registro = registro;
        this.falhas = falhas;
        this.cliente = cliente;
        this.alertas = alertas;
    }

    public RespostaVoto preparar(PrepararRequest pedido) {
        relogio.aoReceber(pedido.vetorEnvio());
        Operacao operacao = normalizar(pedido.operacao());

        RespostaVoto voto = estado.comTrava(() -> votar(pedido.txId(), operacao, pedido.coordenador()));
        return new RespostaVoto(voto.voto(), voto.motivo(), relogio.aoEnviar());
    }

    private RespostaVoto votar(String txId, Operacao operacao, int coordenador) {
        String chave = ParticipacaoModel.chave(txId, operacao.tipo());
        ParticipacaoModel existente = estado.participacoes().get(chave);
        if (existente != null) {
            boolean abortada = existente.getEstado() == EstadoParticipacao.ABORTADO;
            return new RespostaVoto(abortada ? Voto.NAO : Voto.SIM, existente.getMotivo(), null);
        }

        ContaModel conta = estado.contas().get(operacao.idConta());
        String motivo = null;
        if (conta == null) {
            motivo = "Conta não encontrada nesta agência.";
        } else if (operacao.tipo() == TipoOperacao.DEBITO && !conta.temDisponivel(operacao.valor())) {
            motivo = "Saldo insuficiente.";
        }

        if (motivo != null) {
            estado.participacoes().put(chave, ParticipacaoModel.recusada(txId, coordenador, operacao, motivo));
            estado.salvar();
            registro.registrar("2PC_VOTO_NAO", relogio.eventoLocal(), Map.of("txId", txId, "motivo", motivo));
            return new RespostaVoto(Voto.NAO, motivo, null);
        }

        if (operacao.tipo() == TipoOperacao.DEBITO) {
            conta.reservar(operacao.valor());
        }
        estado.participacoes().put(chave, ParticipacaoModel.preparada(txId, coordenador, operacao));
        estado.salvar();
        registro.registrar("2PC_VOTO_SIM", relogio.eventoLocal(), Map.of("txId", txId, "operacao", operacao));
        falhas.falhar(PontoDeFalha.PARTICIPANTE_APOS_VOTAR);
        return new RespostaVoto(Voto.SIM, null, null);
    }

    public RespostaDecisao decidir(DecidirRequest pedido) {
        relogio.aoReceber(pedido.vetorEnvio());
        aplicarDecisao(pedido.txId(), pedido.decisao());
        return new RespostaDecisao(true, relogio.aoEnviar());
    }

    private void aplicarDecisao(String txId, Decisao decisao) {
        record SaldoApos(int idConta, BigDecimal saldo) {
        }

        List<SaldoApos> debitosConfirmados = estado.comTrava(() -> {
            List<ParticipacaoModel> minhas = estado.participacoes().values().stream()
                    .filter(p -> p.getTxId().equals(txId)).toList();
            if (minhas.isEmpty()) {
                if (decisao == Decisao.ABORT) {
                    return List.<SaldoApos>of();
                }
                throw new NegocioException(HttpStatus.CONFLICT, "Transação desconhecida por este participante.");
            }

            falhas.falhar(PontoDeFalha.PARTICIPANTE_ANTES_DE_APLICAR);

            List<SaldoApos> confirmados = new ArrayList<>();
            boolean mudou = false;
            for (ParticipacaoModel p : minhas) {
                if (!p.estaPreparada()) {
                    continue;
                }
                ContaModel conta = estado.contas().get(p.getOperacao().idConta());
                BigDecimal valor = p.getOperacao().valor();
                TipoOperacao tipo = p.getOperacao().tipo();
                if (decisao == Decisao.COMMIT) {
                    if (tipo == TipoOperacao.DEBITO) {
                        conta.confirmarDebito(valor);
                        confirmados.add(new SaldoApos(conta.getId(), conta.getSaldo()));
                    } else {
                        conta.depositar(valor);
                    }
                    p.marcarCommitada();
                } else {
                    if (tipo == TipoOperacao.DEBITO) {
                        conta.liberarReserva(valor);
                    }
                    p.marcarAbortada();
                }
                mudou = true;
                Map<String, Object> detalhes = new LinkedHashMap<>();
                detalhes.put("txId", txId);
                detalhes.put("tipo", tipo);
                detalhes.put("valor", valor);
                registro.registrar("2PC_" + decisao + "_APLICADO", relogio.eventoLocal(), detalhes);
            }
            if (mudou) {
                estado.salvar();
            }
            return confirmados;
        });

        debitosConfirmados.forEach(d -> alertas.publicarSeSaldoBaixo(d.idConta(), d.saldo()));
    }

    private record EmDuvida(String txId, int coordenador) {
    }

    @Scheduled(fixedDelayString = "${INTERVALO_RESOLUCAO_MS:3000}")
    public void resolverEmDuvida() {
        List<EmDuvida> pendentes = estado.comTrava(() -> estado.participacoes().values().stream()
                .filter(ParticipacaoModel::estaPreparada)
                .map(p -> new EmDuvida(p.getTxId(), p.getCoordenador()))
                .distinct()
                .toList());

        for (EmDuvida duvida : pendentes) {
            RespostaStatus resposta;
            try {
                resposta = cliente.status(duvida.coordenador(), duvida.txId());
            } catch (RuntimeException e) {
                if (avisouBloqueio.add(duvida.txId())) {
                    registro.registrar("2PC_BLOQUEADA_AGUARDANDO_COORDENADOR", relogio.eventoLocal(),
                            Map.of("txId", duvida.txId(), "coordenador", duvida.coordenador()));
                }
                continue;
            }
            Decisao decisao = decisaoDe(resposta);
            if (decisao == null) {
                continue;
            }
            try {
                registro.registrar("2PC_RESOLVIDA_POR_CONSULTA", relogio.eventoLocal(),
                        Map.of("txId", duvida.txId(), "decisao", decisao));
                aplicarDecisao(duvida.txId(), decisao);
                avisouBloqueio.remove(duvida.txId());
            } catch (RuntimeException e) {
                log.error("Falha ao aplicar a decisão {} da transação {}; tentará de novo", decisao, duvida.txId(), e);
            }
        }
    }

    private static Decisao decisaoDe(RespostaStatus resposta) {
        if (resposta == null || resposta.decisao() == null) {
            return null;
        }
        return switch (resposta.decisao()) {
            case "COMMIT" -> Decisao.COMMIT;
            case "ABORT" -> Decisao.ABORT;
            default -> null;
        };
    }

    private static Operacao normalizar(Operacao operacao) {
        try {
            return new Operacao(operacao.tipo(), operacao.idConta(), Dinheiro.normalizar(operacao.valor()));
        } catch (IllegalArgumentException e) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }
}
