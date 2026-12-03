import fs from 'fs';
import path from 'path';
import * as config from '../config.js';

// Tudo que precisa sobreviver a uma queda (contas, reservas e o estado das
// transações distribuídas) vive em UM único arquivo, gravado de forma atômica:
// escreve num arquivo temporário, força a gravação em disco (fsync) e só então
// troca o nome para o arquivo definitivo (rename é atômico).
class EstadoDuravel {
    constructor(idAgencia) {
        fs.mkdirSync(config.DATA_DIR, { recursive: true });
        this.caminho = path.join(config.DATA_DIR, `estado-agencia-${idAgencia}.json`);
        this.contas = new Map();
        this.coordenacoes = new Map();
        this.participacoes = new Map();
        this.carregar();
    }

    carregar() {
        if (!fs.existsSync(this.caminho)) return;
        const dados = JSON.parse(fs.readFileSync(this.caminho, 'utf-8'));
        this.contas = new Map(dados.contas);
        this.coordenacoes = new Map(dados.coordenacoes);
        this.participacoes = new Map(dados.participacoes);
    }

    salvar() {
        const dados = {
            contas: [...this.contas],
            coordenacoes: [...this.coordenacoes],
            participacoes: [...this.participacoes],
        };
        const temporario = this.caminho + '.tmp';
        const fd = fs.openSync(temporario, 'w');
        fs.writeSync(fd, JSON.stringify(dados));
        fs.fsyncSync(fd);
        fs.closeSync(fd);
        fs.renameSync(temporario, this.caminho);
    }
}

export default EstadoDuravel;