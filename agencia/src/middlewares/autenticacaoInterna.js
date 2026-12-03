import * as config from '../config.js';

// Protege as rotas que só outras agências deveriam chamar.
function autenticacaoInterna(req, res, next) {
    if (req.get('x-token-interno') !== config.TOKEN_INTERNO) {
        return res.status(401).json({ erro: 'Token interno ausente ou inválido.' });
    }
    next();
}

export default autenticacaoInterna;