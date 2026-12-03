import crypto from 'crypto';
import * as config from '../config.js';
import clienteInterno from './clienteInterno.js';
import { falhar } from './falhas.js';

const TIMEOUT_MS = 2000;
const INTERVALO_REENTREGA_MS = 3000;

// Papel de COORDENADOR no 2PC: quem conduz a transação. No ICEIBank, é a
// agência que o Bully elegeu como líder.
function criarCoordenador({ idAgencia, relogio, registro, estado, eventosNuvem }) {
  let reentregando = false;

  function urlDe(idAg) {
    return config.AGENCIAS.find((a) => a.id === idAg).url;
  }

  async function pedirVoto(txId, p) {
    try {
      const vetorEnvio = relogio.aoEnviar();
      registro.registrar('2PC_PREPARAR_ENVIADO', vetorEnvio, { txId, para: p.agencia, operacao: p.operacao });
      const resp = await clienteInterno.post(
        `${urlDe(p.agencia)}/2pc/preparar`,
        { txId, operacao: p.operacao, coordenador: idAgencia, vetorEnvio },
        { timeout: TIMEOUT_MS }
      );
      relogio.aoReceber(resp.data.vetorEnvio);
      p.voto = resp.data.voto;
      p.motivo = resp.data.motivo || null;
    } catch (erro) {
      // sem resposta dentro do prazo conta como voto NAO
      p.voto = 'NAO';
      p.motivo = 'Agência não respondeu a tempo.';
      registro.registrar('2PC_VOTO_TIMEOUT', relogio.eventoLocal(), { txId, agencia: p.agencia });
    }
  }

  async function entregarDecisao(txId, coord, p) {
    if (p.confirmou) return;
    try {
      const vetorEnvio = relogio.aoEnviar();
      registro.registrar('2PC_DECISAO_ENVIADA', vetorEnvio, { txId, para: p.agencia, decisao: coord.decisao });
      const resp = await clienteInterno.post(
        `${urlDe(p.agencia)}/2pc/decidir`,
        { txId, decisao: coord.decisao, vetorEnvio },
        { timeout: TIMEOUT_MS }
      );
      if (resp.data.vetorEnvio) relogio.aoReceber(resp.data.vetorEnvio);
      p.confirmou = true;
    } catch (erro) {
      // participante fora do ar: a reentrega periódica tenta de novo
    }
  }

  function concluirSeTudoConfirmado(coord) {
    if (coord.estado === 'DECIDIDA' && coord.participantes.every((p) => p.confirmou)) {
      coord.estado = 'CONCLUIDA';
      estado.salvar();
      registro.registrar('2PC_CONCLUIDA', relogio.eventoLocal(), { txId: coord.txId, decisao: coord.decisao });
    }
  }

  function resumo(coord) {
    return {
      txId: coord.txId,
      resultado: coord.decisao,
      motivos: coord.participantes.filter((p) => p.voto !== 'SIM').map((p) => p.motivo),
      pendentesDeConfirmacao: coord.participantes.filter((p) => !p.confirmou).map((p) => p.agencia),
    };
  }

  async function coordenar({ idOrigem, idDestino, valor }) {
    const txId = crypto.randomUUID();
    const coord = {
      txId,
      estado: 'PREPARANDO',
      decisao: null,
      participantes: [
        {
          agencia: config.agenciaResponsavel(idOrigem),
          operacao: { tipo: 'DEBITO', idConta: idOrigem, valor },
          voto: null,
          motivo: null,
          confirmou: false,
        },
        {
          agencia: config.agenciaResponsavel(idDestino),
          operacao: { tipo: 'CREDITO', idConta: idDestino, valor },
          voto: null,
          motivo: null,
          confirmou: false,
        },
      ],
    };
    estado.coordenacoes.set(txId, coord);
    estado.salvar();
    registro.registrar('2PC_INICIO', relogio.eventoLocal(), { txId, idOrigem, idDestino, valor });

    // FASE 1: pergunta a todos os participantes se podem se comprometer
    await Promise.all(coord.participantes.map((p) => pedirVoto(txId, p)));
    falhar('coordenador-antes-de-decidir');

    // DECISÃO: commit só se TODOS votaram SIM; qualquer outra coisa é abort.
    // Gravar a decisão em disco é o ponto sem volta da transação.
    coord.decisao = coord.participantes.every((p) => p.voto === 'SIM') ? 'COMMIT' : 'ABORT';
    coord.estado = 'DECIDIDA';
    estado.salvar();
    registro.registrar(`2PC_DECISAO_${coord.decisao}`, relogio.eventoLocal(), { txId });
    falhar('coordenador-apos-decidir');
    eventosNuvem?.publicarDecisao(coord); // notificação opcional, fora do caminho crítico

    // FASE 2: comunica a decisão a todos
    await Promise.all(coord.participantes.map((p) => entregarDecisao(txId, coord, p)));
    concluirSeTudoConfirmado(coord);
    return resumo(coord);
  }

  // Reenvia decisões que algum participante ainda não confirmou.
  async function reentregarPendentes() {
    if (reentregando) return;
    reentregando = true;
    try {
      for (const coord of estado.coordenacoes.values()) {
        if (coord.estado !== 'DECIDIDA') continue;
        await Promise.all(
          coord.participantes.filter((p) => !p.confirmou).map((p) => entregarDecisao(coord.txId, coord, p))
        );
        concluirSeTudoConfirmado(coord);
      }
    } finally {
      reentregando = false;
    }
  }

  // Chamado UMA vez, ao subir, antes de aceitar requisições. Transações que
  // estavam na fase 1 quando a agência caiu nunca chegaram a uma decisão:
  // por segurança, são abortadas ("aborto presumido").
  function recuperar() {
    let mudou = false;
    for (const coord of estado.coordenacoes.values()) {
      if (coord.estado === 'PREPARANDO') {
        coord.decisao = 'ABORT';
        coord.estado = 'DECIDIDA';
        mudou = true;
        registro.registrar('2PC_ABORTO_PRESUMIDO', relogio.eventoLocal(), { txId: coord.txId });
      }
    }
    if (mudou) estado.salvar();
  }

  // Resposta à pergunta de um participante em dúvida: "qual foi a decisão?"
  function statusDe(txId) {
    const coord = estado.coordenacoes.get(txId);
    if (!coord) return { decisao: 'ABORT', observacao: 'transação desconhecida (aborto presumido)' };
    if (coord.decisao) return { decisao: coord.decisao };
    return { decisao: 'EM_ANDAMENTO' };
  }

  function iniciarReentrega() {
    setInterval(reentregarPendentes, INTERVALO_REENTREGA_MS);
  }

  return { coordenar, recuperar, statusDe, iniciarReentrega };
}

export default criarCoordenador;