// Mostra, para cada agência, as transações 2PC que ela conhece e em que estado
// estão. Uso (PowerShell):  $env:TOKEN_INTERNO="seu-segredo"; node transacoes.js
import * as config from './src/config.js';

for (const agencia of config.AGENCIAS) {
    console.log(`\n=== Agência ${agencia.id} (${agencia.url}) ===`);
    try {
        const resp = await fetch(`${agencia.url}/2pc/transacoes`, {
            headers: { 'x-token-interno': config.TOKEN_INTERNO },
            signal: AbortSignal.timeout(2000),
        });
        if (!resp.ok) {
            console.log(`  resposta ${resp.status} (token interno correto?)`);
            continue;
        }
        const { coordenacoes, participacoes } = await resp.json();
        for (const c of coordenacoes) {
            console.log(`  [coordenador] ${c.txId.slice(0, 8)}  estado=${c.estado}  decisao=${c.decisao}`);
        }
        for (const p of participacoes) {
            console.log(`  [participante] ${p.txId.slice(0, 8)}  ${p.operacao.tipo} conta ${p.operacao.idConta} valor ${p.operacao.valor}  estado=${p.estado}`);
        }
        if (coordenacoes.length + participacoes.length === 0) console.log('  (nenhuma transação)');
    } catch (erro) {
        console.log('  fora do ar');
    }
}