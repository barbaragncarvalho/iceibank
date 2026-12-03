import * as config from '../config.js';
import clienteInterno from '../services/clienteInterno.js';

// Qualquer agência recebe o pedido do cliente, mas quem COORDENA o 2PC é sempre
// o líder eleito pelo Bully. Se não for o líder, encaminha o pedido a ele.
function criarTransferenciasController({ idAgencia, bully, coordenador }) {
  async function transferir(req, res) {
    const { idOrigem, idDestino, valor } = req.body;
    if (!Number.isInteger(idOrigem) || !Number.isInteger(idDestino) || typeof valor !== 'number' || valor <= 0) {
      return res.status(400).json({ erro: 'Informe idOrigem, idDestino (inteiros) e valor (> 0).' });
    }
    if (idOrigem === idDestino) return res.status(400).json({ erro: 'Origem e destino devem ser diferentes.' });

    const lider = bully.obterLiderAtual();
    if (lider === null) return res.status(503).json({ erro: 'Sem líder eleito no momento. Tente novamente.' });

    try {
      if (lider === idAgencia) {
        const r = await coordenador.coordenar({ idOrigem, idDestino, valor });
        return res.status(r.resultado === 'COMMIT' ? 200 : 422).json(r);
      }
      const url = config.AGENCIAS.find((a) => a.id === lider).url;
      const resp = await clienteInterno.post(`${url}/2pc/coordenar`, { idOrigem, idDestino, valor }, { timeout: 15000, validateStatus: () => true });
      return res.status(resp.status).json(resp.data);
    } catch (erro) {
      return res.status(503).json({ erro: 'Coordenador indisponível. Nada foi aplicado; tente novamente.' });
    }
  }

  // Rota interna: outra agência pede para este líder coordenar.
  async function coordenarARequisicao(req, res) {
    if (bully.obterLiderAtual() !== idAgencia) return res.status(409).json({ erro: 'Esta agência não é a líder.' });
    const { idOrigem, idDestino, valor } = req.body;
    const r = await coordenador.coordenar({ idOrigem, idDestino, valor });
    res.status(r.resultado === 'COMMIT' ? 200 : 422).json(r);
  }

  return { transferir, coordenarARequisicao };
}

export default criarTransferenciasController;