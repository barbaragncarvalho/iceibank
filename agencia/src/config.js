import path from 'path';
import { fileURLToPath } from 'url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

// TODO: substitua pelo seu OFFSET pessoal (dois últimos dígitos da matrícula/RA),
// necessário apenas se for rodar em uma máquina compartilhada do laboratório.
const OFFSET = 47;

const NUMERO_AGENCIAS = 3;
const PORTA_BASE = parseInt(process.env.PORTA_BASE || String(4000 + OFFSET), 10);

// Em containers, as agências se enxergam pelo nome do serviço (ex.: agencia-1).
// Fora de containers, tudo é localhost.
const HOSTS = (process.env.AGENCIAS_HOSTS || 'localhost,localhost,localhost').split(',');

// Onde ficam os arquivos que precisam sobreviver a um reinício (estado e logs).
// Em containers, aponte para um volume (ex.: /dados).
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, '..', 'data');

// Segredo compartilhado entre as agências para as rotas internas (Bully e 2PC).
const TOKEN_INTERNO = process.env.TOKEN_INTERNO || '';

// AGENCIA_URL_<id> permite sobrescrever a URL completa de uma agência
// (útil na nuvem, onde cada agência tem uma URL pública própria).
const AGENCIAS = [0, 1, 2].map((id) => ({
  id,
  url: process.env[`AGENCIA_URL_${id}`] || `http://${HOSTS[id]}:${PORTA_BASE + id}`,
}));

function agenciaResponsavel(idConta) {
  return idConta % NUMERO_AGENCIAS;
}

export { NUMERO_AGENCIAS, AGENCIAS, agenciaResponsavel, OFFSET, DATA_DIR, TOKEN_INTERNO };