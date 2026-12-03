// Saldo que realmente pode ser gasto agora: o saldo menos o que está
// reservado por transações distribuídas que ainda não terminaram.
function saldoDisponivel(conta) {
    return conta.saldo - (conta.reservado || 0);
}

export { saldoDisponivel };