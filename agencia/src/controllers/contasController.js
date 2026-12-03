import * as config from '../config.js';
import { saldoDisponivel } from '../services/saldo.js';

function criarContasController({ idAgencia, estado, relogio, registro }) {
  function proximoId() {
    // ids das contas desta agência: idAgencia, idAgencia+3, idAgencia+6...
    const existentes = [...estado.contas.keys()];
    if (existentes.length === 0) return idAgencia;
    return Math.max(...existentes) + config.NUMERO_AGENCIAS;
  }

  function visao(conta) {
    return { id: conta.id, titular: conta.titular, saldo: conta.saldo, reservado: conta.reservado || 0, disponivel: saldoDisponivel(conta) };
  }

  function criar(req, res) {
    const { titular, saldoInicial = 0 } = req.body;
    if (!titular || typeof saldoInicial !== 'number' || saldoInicial < 0) {
      return res.status(400).json({ erro: 'Informe titular e saldoInicial (número >= 0).' });
    }
    const conta = { id: proximoId(), titular, saldo: saldoInicial, reservado: 0 };
    estado.contas.set(conta.id, conta);
    estado.salvar();
    registro.registrar('CONTA_CRIADA', relogio.eventoLocal(), { id: conta.id });
    res.status(201).json(visao(conta));
  }

  function obter(req, res) {
    const conta = estado.contas.get(Number(req.params.id));
    if (!conta) return res.status(404).json({ erro: 'Conta não encontrada nesta agência.' });
    res.json(visao(conta));
  }

  function depositar(req, res) {
    const conta = estado.contas.get(Number(req.params.id));
    const { valor } = req.body;
    if (!conta) return res.status(404).json({ erro: 'Conta não encontrada nesta agência.' });
    if (typeof valor !== 'number' || valor <= 0) return res.status(400).json({ erro: 'Valor inválido.' });
    conta.saldo += valor;
    estado.salvar();
    registro.registrar('DEPOSITO', relogio.eventoLocal(), { id: conta.id, valor });
    res.json(visao(conta));
  }

  function sacar(req, res) {
    const conta = estado.contas.get(Number(req.params.id));
    const { valor } = req.body;
    if (!conta) return res.status(404).json({ erro: 'Conta não encontrada nesta agência.' });
    if (typeof valor !== 'number' || valor <= 0) return res.status(400).json({ erro: 'Valor inválido.' });
    if (saldoDisponivel(conta) < valor) return res.status(422).json({ erro: 'Saldo insuficiente.' });
    conta.saldo -= valor;
    estado.salvar();
    registro.registrar('SAQUE', relogio.eventoLocal(), { id: conta.id, valor });
    res.json(visao(conta));
  }

  return { criar, obter, depositar, sacar };
}

export default criarContasController;