// Rotas internas do Bully e do 2PC (chamadas apenas por outras agências).
function criarProtocoloController({ bully, participante, coordenador, estado, relogio }) {
  return {
    eleicao(req, res) {
      bully.receberEleicao(req.body.origemId, req.body.vetorEnvio);
      res.json({ ok: true, vetorEnvio: relogio.aoEnviar() });
    },
    coordenadorAnunciado(req, res) {
      bully.receberCoordenador(req.body.liderId, req.body.vetorEnvio);
      res.json({ ok: true });
    },
    lider(req, res) {
      res.json({ lider: bully.obterLiderAtual() });
    },
    preparar(req, res) {
      res.json(participante.preparar(req.body));
    },
    decidir(req, res) {
      const r = participante.decidir(req.body);
      res.status(r.erro ? 409 : 200).json(r);
    },
    status(req, res) {
      res.json(coordenador.statusDe(req.params.txId));
    },
    transacoes(req, res) {
      res.json({
        coordenacoes: [...estado.coordenacoes.values()],
        participacoes: [...estado.participacoes.values()],
        vetor: relogio.obterVetorAtual(),
      });
    },
  };
}

export default criarProtocoloController;