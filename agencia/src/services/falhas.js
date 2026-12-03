import fs from 'fs';
import path from 'path';
import * as config from '../config.js';

// Injeção de falhas para os testes da Parte C: derruba o processo em um ponto
// exato do protocolo, UMA única vez (um arquivo marcador impede que a agência
// caia de novo toda vez que for reiniciada, o que causaria um loop de quedas).
//
// Uso (PowerShell): $env:FALHA_2PC="participante-apos-votar"
// Para repetir um cenário, apague o arquivo data/falha-*.consumida.
function falhar(ponto) {
  if (process.env.FALHA_2PC !== ponto) return;
  const idAgencia = process.env.AGENCIA_ID || '0';
  const marcador = path.join(config.DATA_DIR, `falha-${idAgencia}-${ponto}.consumida`);
  if (fs.existsSync(marcador)) return;
  fs.writeFileSync(marcador, new Date().toISOString());
  console.error(`[FALHA INJETADA] ${ponto}: derrubando a agência ${idAgencia} agora`);
  process.exit(1);
}

export { falhar };