import * as config from '../config.js';
import clienteInterno from './clienteInterno.js';
import { saldoDisponivel } from './saldo.js';
import { falhar } from './falhas.js';

const TIMEOUT_MS = 2000;
const INTERVALO_RESOLUCAO_MS = 3000;

// Papel de PARTICIPANTE no 2PC: cada agência envolvida na transferência
// (a do débito e a do crédito) responde a "preparar" e "decidir".
function criarParticipante({ idAgencia, relogio, registro, estado }) {
  const avisouBloqueio = new Set();
  let resolvendo = false;

  // FASE 1: o participante vota. Só vota SIM se tem certeza de que conseguirá
  // aplicar a operação quando o coordenador mandar. E, ao votar SIM, ele se
  // COMPROMETE: grava a promessa em disco ANTES de responder.
  function preparar({ txId, operacao, coordenador, vetorEnvio }) {
    if (vetorEnvio) relogio.aoReceber(vetorEnvio);

    // A chave inclui o tipo porque, numa transferência entre contas da MESMA
    // agência, ela participa duas vezes da mesma transação (débito e crédito).
    const chave = `${txId}:${operacao.tipo}`;
    const existente = estado.participacoes.get(chave);
    if (existente) {
      // idempotência: o coordenador pode repetir a pergunta
      return { voto: existente.estado === 'ABORTADO' ? 'NAO' : 'SIM', vetorEnvio: relogio.aoEnviar() };
    }

    const conta = estado.contas.get(operacao.idConta);
    let motivo = null;
    if (!conta) {
      motivo = 'Conta não encontrada nesta agência.';
    } else if (operacao.tipo === 'DEBITO' && saldoDisponivel(conta) < operacao.valor) {
      motivo = 'Saldo insuficiente.';
    }

    if (motivo) {
      estado.participacoes.set(chave, { txId, coordenador, operacao, estado: 'ABORTADO', motivo });
      estado.salvar();
      registro.registrar('2PC_VOTO_NAO', relogio.eventoLocal(), { txId, motivo });
      return { voto: 'NAO', motivo, vetorEnvio: relogio.aoEnviar() };
    }

    if (operacao.tipo === 'DEBITO') {
      conta.reservado = (conta.reservado || 0) + operacao.valor; // o dinheiro fica "travado"
    }
    estado.participacoes.set(chave, { txId, coordenador, operacao, estado: 'PREPARADO' });
    estado.salvar(); // promessa durável ANTES de responder SIM
    registro.registrar('2PC_VOTO_SIM', relogio.eventoLocal(), { txId, operacao });
    falhar('participante-apos-votar'); // caiu depois de se comprometer, antes de responder
    return { voto: 'SIM', vetorEnvio: relogio.aoEnviar() };
  }

  // FASE 2: o coordenador comunica a decisão final. Aplica (ou descarta) a
  // operação preparada. Idempotente: receber a mesma decisão duas vezes é seguro.
  function decidir({ txId, decisao, vetorEnvio }) {
    if (vetorEnvio) relogio.aoReceber(vetorEnvio);

    const minhas = [...estado.participacoes.values()].filter((x) => x.txId === txId);
    if (minhas.length === 0) {
      if (decisao === 'ABORT') return { ok: true, vetorEnvio: relogio.aoEnviar() };
      return { erro: 'Transação desconhecida por este participante.' };
    }

    falhar('participante-antes-de-aplicar'); // caiu com a decisão em mãos, sem aplicá-la
    for (const p of minhas) {
      if (p.estado !== 'PREPARADO') continue;
      const conta = estado.contas.get(p.operacao.idConta);
      const { tipo, valor } = p.operacao;
      if (decisao === 'COMMIT') {
        if (tipo === 'DEBITO') {
          conta.saldo -= valor;
          conta.reservado -= valor;
        } else {
          conta.saldo += valor;
        }
        p.estado = 'COMMITADO';
      } else {
        if (tipo === 'DEBITO') conta.reservado -= valor;
        p.estado = 'ABORTADO';
      }
      registro.registrar(`2PC_${decisao}_APLICADO`, relogio.eventoLocal(), { txId, tipo, valor });
    }
    estado.salvar(); // saldo, reserva e estado da transação mudam juntos, de forma atômica
    return { ok: true, vetorEnvio: relogio.aoEnviar() };
  }

  // Se este participante votou SIM e nunca recebeu a decisão (o coordenador caiu,
  // a rede falhou...), ele está "em dúvida": não pode decidir sozinho. Só resta
  // perguntar ao coordenador, repetidamente, até conseguir resposta.
  async function resolverEmDuvida() {
    if (resolvendo) return;
    resolvendo = true;
    try {
      for (const p of estado.participacoes.values()) {
        if (p.estado !== 'PREPARADO') continue;
        const coord = config.AGENCIAS.find((a) => a.id === p.coordenador);
        try {
          const resp = await clienteInterno.get(`${coord.url}/2pc/status/${p.txId}`, { timeout: TIMEOUT_MS });
          const { decisao } = resp.data;
          if (decisao === 'COMMIT' || decisao === 'ABORT') {
            registro.registrar('2PC_RESOLVIDA_POR_CONSULTA', relogio.eventoLocal(), { txId: p.txId, decisao });
            decidir({ txId: p.txId, decisao });
            avisouBloqueio.delete(p.txId);
          }
        } catch (erro) {
          if (!avisouBloqueio.has(p.txId)) {
            avisouBloqueio.add(p.txId);
            registro.registrar('2PC_BLOQUEADA_AGUARDANDO_COORDENADOR', relogio.eventoLocal(), {
              txId: p.txId,
              coordenador: p.coordenador,
            });
          }
        }
      }
    } finally {
      resolvendo = false;
    }
  }

  function iniciarResolucao() {
    resolverEmDuvida();
    setInterval(resolverEmDuvida, INTERVALO_RESOLUCAO_MS);
  }

  return { preparar, decidir, iniciarResolucao };
}

export default criarParticipante;