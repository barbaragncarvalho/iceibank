package br.iceibank.agenciaJava.services;

import br.iceibank.agenciaJava.config.AgenciaConfig;
import br.iceibank.agenciaJava.dto.ContaView;
import br.iceibank.agenciaJava.dto.CriarContaDTO;
import br.iceibank.agenciaJava.dto.ResultadoTransferencia;
import br.iceibank.agenciaJava.dto.SincronizacaoDTO;
import br.iceibank.agenciaJava.dto.TransferenciaDTO;
import br.iceibank.agenciaJava.exception.ConflitoSincronizacaoException;
import br.iceibank.agenciaJava.exception.NegocioException;
import br.iceibank.agenciaJava.model.ContaModel;
import br.iceibank.agenciaJava.model.Dinheiro;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class ContaService {

    private final AgenciaConfig config;
    private final EstadoDuravel estado;
    private final RelogioVetorial relogio;
    private final RegistroEventos registro;
    private final AlertasService alertas;
    private final CompararVetoresService compararVetores;
    private final TransferenciaService transferencias;

    public ContaService(AgenciaConfig config, EstadoDuravel estado, RelogioVetorial relogio,
                        RegistroEventos registro, AlertasService alertas, CompararVetoresService compararVetores,
                        TransferenciaService transferencias) {
        this.config = config;
        this.estado = estado;
        this.relogio = relogio;
        this.registro = registro;
        this.alertas = alertas;
        this.compararVetores = compararVetores;
        this.transferencias = transferencias;
    }

    public ContaView criar(CriarContaDTO pedido) {
        int id = pedido.id();
        if (AgenciaConfig.agenciaResponsavel(id) != config.getIdAgencia() || id < 0) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "Conta " + id
                    + " não pertence a esta agência. Agência responsável: " + AgenciaConfig.agenciaResponsavel(id));
        }
        BigDecimal saldoInicial = normalizar(pedido.saldoInicialOuZero());

        ContaView criada = estado.comTrava(() -> {
            if (estado.contas().containsKey(id)) {
                throw new NegocioException(HttpStatus.CONFLICT, "Conta já existe.");
            }
            ContaModel conta = new ContaModel(id, pedido.nomeAluno(), saldoInicial);
            estado.contas().put(id, conta);
            estado.salvar();
            return visao(conta, false);
        });
        registro.registrar("CRIAR_CONTA", relogio.eventoLocal(),
                Map.of("id", id, "nomeAluno", pedido.nomeAluno(), "saldoInicial", saldoInicial));
        return criada;
    }

    public ContaView obter(int id) {
        return estado.comTrava(() -> visao(buscar(id), true));
    }

    public ContaView depositar(int id, BigDecimal valorInformado) {
        BigDecimal valor = normalizar(valorInformado);
        ContaView conta = estado.comTrava(() -> {
            ContaModel c = buscar(id);
            c.depositar(valor);
            estado.salvar();
            return visao(c, true);
        });
        registro.registrar("DEPOSITO", relogio.eventoLocal(),
                Map.of("id", id, "valor", valor, "novoSaldo", conta.saldo()));
        return conta;
    }

    public ContaView sacar(int id, BigDecimal valorInformado) {
        BigDecimal valor = normalizar(valorInformado);
        ContaView conta = estado.comTrava(() -> {
            ContaModel c = buscar(id);
            if (!c.temDisponivel(valor)) {
                throw NegocioException.saldoInsuficiente(); // para que o dinheiro reservado pelo 2PC não seja sacado
            }
            c.sacar(valor);
            estado.salvar();
            return visao(c, true);
        });
        registro.registrar("SAQUE", relogio.eventoLocal(),
                Map.of("id", id, "valor", valor, "novoSaldo", conta.saldo()));
        return conta;
    }

    public boolean creditarDaFila(int idConta, BigDecimal valor) {
        return estado.comTrava(() -> {
            ContaModel conta = estado.contas().get(idConta);
            if (conta == null) {
                return false;
            }
            conta.depositar(normalizar(valor));
            estado.salvar();
            return true;
        });
    }

    public ContaView sincronizar(int id, SincronizacaoDTO pedido) {
        estado.comTrava(() -> buscar(id)); 

        int[] vetorConhecido = pedido.vetorConhecido() != null ? pedido.vetorConhecido() : new int[0];
        int[] vetorAtual = relogio.obterVetorAtual();
        if (!"IGUAIS".equals(compararVetores.comparar(vetorConhecido, vetorAtual))) {
            Map<String, Object> corpo = new LinkedHashMap<>();
            corpo.put("erro", "Conflito detectado: o estado da conta mudou desde a última sincronização do app.");
            corpo.put("vetorConhecido", vetorConhecido);
            corpo.put("vetorAtual", vetorAtual);
            corpo.put("contaAtual", obter(id));
            throw new ConflitoSincronizacaoException(corpo);
        }

        ContaView resultado = switch (pedido.tipo()) {
            case "DEPOSITO" -> depositar(id, pedido.valor());
            case "SAQUE" -> sacar(id, pedido.valor());
            case "TRANSFERENCIA" -> transferirDaSincronizacao(id, pedido);
            default -> throw new NegocioException(HttpStatus.BAD_REQUEST,
                    "Tipo de operação pendente não suportado.");
        };
        registro.registrar("SINCRONIZACAO_OFFLINE", relogio.eventoLocal(),
                Map.of("id", id, "tipo", pedido.tipo(), "valor", pedido.valor()));
        return resultado;
    }

    private ContaView transferirDaSincronizacao(int id, SincronizacaoDTO pedido) {
        if (pedido.contaDestino() == null || pedido.contaDestino() < 0) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "Informe contaDestino para uma TRANSFERENCIA.");
        }
        ResultadoTransferencia r = transferencias.transferir(new TransferenciaDTO(id, pedido.contaDestino(),
                pedido.valor()));
        if (r.status() != HttpStatus.OK.value()) {
            String erro = r.corpo() instanceof Map<?, ?> corpo && corpo.get("erro") != null
                    ? String.valueOf(corpo.get("erro")) : "Transferência não realizada.";
            if (r.corpo() instanceof br.iceibank.agenciaJava.dto.ResumoTransferencia resumo && resumo.erro() != null) {
                erro = resumo.erro();
            }
            throw new NegocioException(HttpStatus.valueOf(r.status()), erro);
        }
        return obter(id);
    }

    private ContaModel buscar(int id) {
        ContaModel conta = estado.contas().get(id);
        if (conta == null) {
            throw NegocioException.contaNaoEncontrada();
        }
        return conta;
    }

    private ContaView visao(ContaModel conta, boolean consumirAlerta) {
        String alerta = consumirAlerta ? alertas.consumir(conta.getId()) : null;
        return ContaView.de(conta, config.getIdAgencia(), relogio.obterVetorAtual(), alerta);
    }

    private static BigDecimal normalizar(BigDecimal valor) {
        try {
            return Dinheiro.normalizar(valor);
        } catch (IllegalArgumentException e) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }
}
