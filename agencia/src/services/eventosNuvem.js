import { SNSClient, PublishCommand } from '@aws-sdk/client-sns';

// Publica, em um tópico SNS (na nuvem local, o LocalStack), o resultado de cada
// transferência decidida. É uma notificação "melhor esforço": acontece FORA do
// caminho crítico do 2PC. Se a nuvem estiver fora do ar, a transferência não é
// afetada (só o comprovante deixa de ser gerado).
//
// Só fica ativo se SNS_TOPIC_ARN estiver definido. O endpoint vem de
// AWS_ENDPOINT_URL (ex.: http://localstack:4566), lido pelo próprio SDK.
const TOPICO = process.env.SNS_TOPIC_ARN || '';
const cliente = TOPICO ? new SNSClient({}) : null;

function criarEventosNuvem({ idAgencia, relogio, registro }) {
  function publicarDecisao(coord) {
    if (!cliente) return;
    const debito = coord.participantes.find((p) => p.operacao.tipo === 'DEBITO').operacao;
    const credito = coord.participantes.find((p) => p.operacao.tipo === 'CREDITO').operacao;
    const evento = {
      txId: coord.txId,
      resultado: coord.decisao, // COMMIT ou ABORT
      idOrigem: debito.idConta,
      idDestino: credito.idConta,
      valor: debito.valor,
      coordenador: idAgencia,
      decididaEm: new Date().toISOString(),
    };
    cliente
      .send(new PublishCommand({ TopicArn: TOPICO, Message: JSON.stringify(evento) }), {
        abortSignal: AbortSignal.timeout(2000),
      })
      .then(() => registro.registrar('NUVEM_EVENTO_PUBLICADO', relogio.eventoLocal(), { txId: coord.txId }))
      .catch((erro) =>
        registro.registrar('NUVEM_PUBLICACAO_FALHOU', relogio.eventoLocal(), { txId: coord.txId, erro: erro.name })
      );
  }

  return { publicarDecisao };
}

export default criarEventosNuvem;