import axios from 'axios';
import * as config from '../config.js';

// Cliente HTTP para falar com as OUTRAS agências nas rotas internas (Bully e 2PC).
// Já anexa o token compartilhado em todas as requisições.
const clienteInterno = axios.create({
    headers: { 'x-token-interno': config.TOKEN_INTERNO },
});

export default clienteInterno;