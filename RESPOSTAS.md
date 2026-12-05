# ICEIBank

## 2.1 Funcionalidade adicional: Limite de Saque

Foi escolhida esta regra de negócio que define o limite do saque como R$1.000,00, porque, em sistemas bancários reais, normalmente se há limites de movimentações, por questões de segurança.

## Parte B

1. O relógio de Lamport usa `max(contador_local, timestampRecebido) + 1` ao receber uma mensagem em vez de simplesmente adotar o timestamp recebido, porque assim se garante que haja a relação de causa e efeito, em que o evento de receber mensagem sempre terá um horário maior que o horário do evento que enviou a mensagem. Além disso, isso evita que o relógio não volte no tempo, já que a agência que recebeu a mensagem pode ter realizado operações localmente e estar com o horário maior do que quem enviou. Então, implementado dessa forma, garante que sempre pegará o horário maior.

2. O novo valor do contador da Agência 0 será 10 + 1 = 11, pois 10 é o horário de maior valor, então será usado pela função `max` para somar o seu tempo. Isso mostra que uma agência que processa muitos eventos rapidamente nunca tem seu horário voltando no tempo ao receber mensagens de agências mais lentas. E que agências mais lentas realizam pulos no tempo sempre que recebem mensagens de agências mais rápidas, se sincronizando para o tempo mais atual.

## Parte D

1. A transferência entre mesma agência não precisa da lógica de aoEnviar()/aoReceber() do relógio de Lamport, enquanto a transferência entre agências precisa, porque estes métodos servem para sincronizar o relógio entre processos diferentes quando há troca de mensagem na rede. Como cada agência é um processo, no primeiro cenário o débito e crédito das contas são regulados pela mesma variável contadora na memória (relógio local), então não há perigo de haver inconsistência de horário entre qual processo ocorreu primeiro. Já no segundo cenário, como são processos diferentes, pode ocorrer de uma agência estar com o horário bem maior que o da outra (pois ela realizou mais operações) e, para manter o registro consistente de qual operação foi realizada primeiro, é necessário sincronizar os relógios delas por meio dos métodos aoEnviar()/aoReceber().

2. Depois do erro, o saldo da conta de origem não foi revertido, ficando faltando o valor da transferência que deu erro. Em termos de consistência, isso significa que o sistema violou a propriedade de atomicidade, pois a transferência foi executada pela metade, deixando o banco em um estado inconsistente. Assim, o valor da transferência foi subtraído da conta de origem, mas nunca creditado no destino, impactando a integridade.

3. Duas formas possíveis de corrigir esse problema são: 
- usar o 2PC (Two-Phase Commit), na qual há um coordenador controlando a transação, que ocorre em 2 etapas: fase de preparação, em que ele pergunta à agência de origem se ela tem saldo e, caso sim, ela bloqueia o saldo, enquanto a de destino verifica se a conta existe e está apta a receber; e a fase de confirmação, em que, se ambas responderem positivamente, o coordenador envia uma mensagem para efetivar a operação e, se qualquer uma falhar ou não responder no tempo limite, o coordenador envia uma mensagem de cancelamento (rollback), garantindo que nada seja alterado;

- usar o padrão SAGA, em que a transferência é dividida em etapas locais independentes. Assim, a agência de origem debita o valor da conta e tenta chamar o crédito na agência de destino. Caso a chamada para o destino falhe ou demore demais, a própria agência de origem cancela a operação realizando o rollback, devolvendo o dinheiro e restaurando a consistência.

## Parte E

### 10.2

1. Foi encontrado eventos com mesmo valor de timestampLamport, como o criar conta na agência 0 e 1, que possuem o timestampLamport igual a 1. Esses dois eventos de mesmo tempo são concorrentes, pois não existe nenhuma dependência entre a criação da conta na Agência 0 e a criação da conta na Agência 1, já que uma ação não causou nem foi influenciada pela outra. Além disso, analisando a hora parede de cada evento, dá para perceber que os eventos de mesmo dia estão ordenados pelo de menor hora ao de maior, o que bate com a ordem de Lamport. E também, eventos que ocorreram em horários do mundo real diferente (criou-se uma conta na agência 0 às 19:59 e na agência 1 às 20:00) ficaram com o mesmo horário no relógio de lamport. Isso evidencia que o relógio de Lamport não mede passagem de tempo real, mas apenas o ordenamento causal de operações em cada processo. Assim, como estes 2 processos não são dependentes, assume-se que são concorrentes.

### 10.3 

1. Isso significa que se um evento A tem o timestamp menor que o de B, ou o de A causou o evento B, ou eles são eventos que não dependem um do outro e que o relógio de B somente avançou o seu tempo local mais rápido, por ter ocorrido mais operações. Com isso, nem sempre é possível afirmar que houve relação causal entre 2 eventos com timestamp diferentes, como é o caso do evento de criar conta na agência 1 no timestamp 2 e realizar transferência (débito) entre contas no timestamp 3, que são eventos totalmente independentes.

2. O relógio de Lamport, sozinho, não seria suficiente para um sistema que precisa distinguir eventos causais e independentes. Isso motiva o uso do relógio vetorial, porque ele armazena um vetor de contadores, em que cada posição representa uma agência, permitindo comparar posição a posição e determinar com certeza se dois eventos possuem relação causal ou se são eventos concorrentes.


## Parte F

### 11.1

• Para a Sprint 1 eu escolhi o formato das credenciais sendo usuário e senha, pois este é um formato mais simples e usado na maioria dos aplicativos. Além de que, com este modelo, o usuário não fica limitado ao acesso de somente uma conta bancária por vez (como no modelo conta e senha), podendo teoricamente acessar todas as contas que ele possui.

• A chamada entre agências (creditar-remoto), por ser interna, não precisa de estar protegida, considerando que ela só é feita pelos servidores de cada agência entre si e não diretamente pelo usuário. Além de que, para que o usuário consiga fazer uma transferência, ele deve ter criado sua conta que, por sua vez, exige que ele esteja logado. Assim, a autenticação já é garantida.

### 11.3

1. Autenticação é a comprovação de identidade, feita no login ao validar o usuário e senha. Já autorização é a checagem se aquele usuário específico tem direito de acessar ou modificar um recurso específico dentro do sistema. A minha implementação atual verifica apenas a autenticação, conferindo se a requisição possui um token JWT válido (validarToken()). Isso significa que, no momento, um usuário autenticado consegue sim sacar de uma conta que não é dele, pois não é checado se o usuário identificado no token é de fato o proprietário da conta informada no ID da URL.

2. O servidor não precisa consultar o banco de dados, porque o JWT carrega em seu próprio texto as informações necessárias (como identidade e data de validade) protegidas por uma assinatura criptografada, que pode ser validada com a chave secreta. Assim, quando a requisição chega, o servidor apenas aplica a fórmula matemática da chave secreta (HMAC-SHA256) para verificar se a assinatura confere e se a data não passou (validarToken()). Em questão de escalabilidade, com JWT, o servidor não precisa guardar nada na memória e nem consultar o banco de dados, pois basta ele saber a chave secreta para validar o token, o que torna tudo mais leve e rápido. Já no modo de guardar sessões em memória, é mais lento, porque o servidor tem que consultar o banco de dados ou memória para ver se a sessão é válida, o que, com muitos registros, é muito demorado (pouca escalabilidade).

3. Se a chave secreta usada para assinar o JWT vazasse, a segurança do sistema estaria em risco, pois qualquer um poderia pegar a chave e criar tokens para fingir ser outros usuários, podendo fazer as operações que quiser dentro do sistema.

## Parte G

1. O frontend “lembra” de reenviar o token em cada requisição depois do login, pois foi utilizado o localStorage do navegador junto com um arquivo que centraliza as chamadas HTTP (api.js). Com isso, quando o usuário se autentica com sucesso no index.html, o backend devolve o token JWT. O arquivo login.js recebe esse valor e o grava no navegador chamando API.setToken(token), que executa localStorage.setItem('jwt_token', token). Então, sempre que qualquer tela precisa fazer uma requisição, ela chama a função request, que verifica se há um token guardado (getToken()). Se sim, ela adiciona o cabeçalho HTTP "Authorization: Bearer token" na requisição. Dessa forma, nenhuma tela precisa se preocupar em formatar o token manualmente.

2. Se o token expirar enquanto alguém está usando o frontend no meio de uma operação, ele avisa ao usuário com um erro em vermelho escrito "Acesso não autorizado. Token ausente ou inválido.", ao ele tentar realizar a operação.

3. No meu frontend, a View é representada pelos arquivos HTML e CSS, responsáveis pela apresentação visual, pelos formulários e pela organização dos elementos na tela. Já o controller é representado pelos arquivos js/login.js, js/saldo.js, js/operacoes.js, js/transferencias.js e js/criar-conta.js, os quais escutam as ações do usuário, coletam e validam as entradas dos campos, e decidem o que atualizar na View (exibir alertas de sucesso ou erro). Em contrapartida, a Model não está sendo representada por um arquivo específico, pois o frontend somente consome a model do backend.


## Sprint 2

## 2.1 Funcionalidade adicional: Notificação de saldo baixo

Foi escolhida esta funcionalidade para implementar, na qual, quando o saldo da conta logada fica menor que R$50,00, é gerado um aviso em vermelho no momento, sinalizando o usuário desta informação. Esta é uma funcionalidade útil, pois o aviso em tempo real alerta o cliente a não realizar uma nova compra no débito, evitando que ele acidentalmente use o crédito do cheque especial. Assim, como há altas taxas nessa modalidade, isso previne o endividamento por desatenção, aumentando o nível de confiança no IceiBank.

## 6.4 - Parte B

1. Se o sistema crescesse para 10 agências, o tamanho de cada vetor também cresceria para 10 posições, porque cada posição refere-se à uma agência. Isso representa um problema, porque como esse vetor todo precisa ir junto com cada mensagem trocada pelas agências, o tamanho do cabeçalho das mensagens vai ficando cada vez mais pesado, o que consome mais banda de rede e memória apenas para conseguir transportar esse vetor (relógio) de um lado para o outro.

2. Dado esses vetores, o evento que ocorreu primeiro é o V1, porque o V2 domina ele (é maior ou igual em todas as posições).
V1[3]=V2[3], V1[1]<V2[2],  V1[0]=V2[0]

3. Dado esses vetores, os eventos são concorrentes, ou seja, ocorreram de forma independente, porque nenhum domina o outro completamente.
V1[3]>V2[1], V1[1]<V2[3],  V1[0]=V2[0]

## 7.5 - Parte C

1. No passo 4 da tarefa, o que aconteceu quando a Agência 1 voltou foi que ela recebeu a mensagem que estava na fila do RabbitMQ para ela, tentou processá-la, mas deu erro. Porém, o fato da mensagem não ter sido aplicada com sucesso não tem nada a ver com a mensageria ter falhado, pois ela cumpriu seu papel e entregou a mensagem assim que a agência se reconectou. O erro ocorreu porque, como a agência foi reiniciada, sua memória também foi e ela perdeu o registro da conta 1, que deveria receber o dinheiro. Assim, gerou o erro de "conta não encontrada" que apareceu no terminal.

2. Em relação à Sprint 1, a mensageria tem a vantagem de que a mensagem enviada sempre chegará à agência de destino, mesmo que ela esteja fora do ar no momento, pois ela fica guardada numa fila até que a agência volte. Assim, não ocorre um erro na chamada por este motivo, como ocorria na Sprint 1. Entretanto, continua sendo um problema a questão da consistência, uma vez que o débito na conta de origem é realizado e depois é enviada a mensagem de crédito para a de destino. Porém, a mensagem ser recebida não é garantia de que a operação de crédito foi efetivada, principalmente no cenário da outra agência ter sido reiniciada, em que a conta que deveria receber não existe mais, gerando erro.

3. O consumidor de mensagens (`assinar`) processar créditos sem passar por nenhuma verificação de token JWT é um problema de segurança, porque qualquer um que descobrir e usar minha URL da instância do RabbitMQ (que contém junto a senha) pode publicar uma mensagem na exchange (como colocar dinheiro), mesmo sem ter passado pela verificação de usuário e senha.

## 8.3 - Parte D

1. O relógio vetorial torna possível a análise de concorrência entre eventos devido a ele guardar um vetor de números que corresponde ao relógio, em que cada posição representa o de uma agência. Assim, como cada evento carrega o vetor e incrementa o relógio da agência em que ocorreu, é possível registrar estes dados e comparar os vetores de dois eventos. Se um deles é maior ou igual ao outro em todas as posições, afirma-se que há relação de causa e efeito entre os eventos; senão eles são independentes.

2. No meu teste há os eventos "[agencia-1] CRIAR_CONTA ([5,3,0])  x  [agencia-0] TRANSFERENCIA_DEBITO ([7,0,0])" que o script classificou como concorrentes. Isso faz sentido, visto que são operações isoladas, que não dependem uma da outra para se realizar (criação de contas em agências diferentes) e que não trocam mensagens. Além disso, tem a questão da regra do relógio vetorial, que diz que se nenhum vetor domina o outro completamente, logo, são independentes.

3. Como o algoritmo de comparação de vetores compara todos os pares, isso seria um problema em um sistema real com milhões de eventos, pois causaria muita lentidão, podendo travar a máquina por conta da quantidade de cálculos que seriam feitos toda vez que o script for executado. Para tornar essa análise mais escalável, poderia mudar o script para utilizar uma implementação de grafo de causa e efeito direto, em que um evento, ao ser criado, já recebe uma marcação indicando de qual evento ele descende. Assim, quando precisar saber se existe uma relação entre um evento A e B, basta consultar esta marcação e analisar os eventos "pais".

## Sprint 3

## 2.1 Funcionalidade adicional: Painel de Monitoramento de Saúde das Agências e Disparo Manual de Eleição

Foi implementado um painel interativo de observabilidade e controle das agências em ambas as interfaces de usuário (Web e aplicativo mobile Flutter). A funcionalidade adiciona dois recursos ao sistema: o painel exibe em tempo real o estado individual de cada uma das três agências (Ag. 0, Ag. 1 e Ag. 2), indicando visualmente por meio de marcadores coloridos (verde para online e vermelho para offline) quais instâncias estão ativas na rede, além de destacar qual delas detém a liderança atual.

Também foi incluído um botão na barra superior do frontend Web e do app Flutter que permite à pessoa forçar uma nova rodada do algoritmo de Bully, sem precisar aguardar o ciclo automático do heartbeat. Ao ser acionado, o backend executa iniciarEleicao(), registra o evento ELEICAO_INICIADA com o relógio vetorial atualizado no arquivo de log e renegocia a liderança entre os nós ativos.

## 5.5 - Parte A

1. O algoritmo de Bully sempre escolhe o processo com o maior ID porque ele funciona como uma disputa de força (valentão), em que todos conhecem os IDs uns dos outros, garantindo de forma simples que o nó com maior ID assuma o comando. Se a regra fosse invertida para escolher o menor ID o resultado seria diferente, pois o de menor ID seria o líder, mas seria exatamente igual em como funciona e estaria totalmente correto, desde que todas as agências seguissem a mesma regra de prioridade.

2. Ver mais de uma agência declarar que se tornou líder durante a subida inicial não é um bug, mas um comportamento esperado do algoritmo. Como os processos sobem quase ao mesmo tempo, os nós de menor ID iniciam eleições e, antes de receberem a resposta dos nós maiores, presumem temporariamente que venceram e anunciam a liderança até que o nó de maior ID entre em ação e assuma o controle definitivo. Por isso, o líder que prevaleceu foi a agência 2, com maior id.

3. O endpoint /bully/eleicao não ter nenhuma autenticação, em um sistema real, seria uma grande vulnerabilidade, já que qualquer sistema externo poderia enviar requisições falsas e derrubar ou desestabilizar a liderança da rede do ICEIBank a qualquer momento.

## 6.4 - Parte B

1. Se o intervalo do heartbeat fosse muito curto, como 100 milissegundos, as agências ficariam testando umas às outras o tempo todo, o que sobrecarregaria a rede e geraria um tráfego desnecessário de dados, apesar de detectar quando o líder caiu de forma mais rápida. Por outro lado, se fosse muito longo, como 60 segundos, o sistema demoraria demais para perceber que o líder caiu, deixando o sistema muito lento para reagir a falhas.

2. Esse comportamento de a agência recuperada tomar a liderança de volta é o normal do algoritmo bully. Porém, pode ser indesejável em alguns cenários. Em um sistema real, se uma troca de liderança acontecer exatamente no meio de uma transação bancária importante ou de uma operação crítica, isso pode causar inconsistências, corromper dados ou interromper o atendimento no momento em que a estabilidade era mais necessária.

3. Se a rede estivesse genuinamente lenta e ultrapassasse esse limite de 1 segundo, a agência emissora acharia por engano que a outra agência caiu, mesmo ela estando viva e funcionando corretamente. Isso provocaria falsos alarmes de falha, gerando reeleições desnecessárias e instabilidade na rede por causa de um simples atraso na conexão.

## 7.3 - Parte C

1. Observando a saída do script, a liderança mudou de mãos três vezes durante a tempestade de eleições da parte A, porque, como subi as agência em ordem crescente de id, cada agência que subia sozinha primeiro pensava que era a líder (já que ainda não conhecia as outras) e depois passava o cargo assim que uma agência com um ID maior aparecia e assumia o comando. Entretanto, essas trocas rápidas gera um custo real para o sistema, pois consome recursos de rede com mensagens extras e exige processamento desnecessário até que todas as agências se comuniquem e o algoritmo consiga se estabilizar no nó de maior ID.

## 8.3 - Parte D

1. No aplicativo, a decisão de consultar a rota da agência líder (/bully/lider) foi de ser a cada 2 segundos, utilizando um temporizador automático rodando em segundo plano. O trade-off ao escolher esse intervalo foi equilibrar a resposta rápida da interface a mudanças com o consumo de recursos do dispositivo. Se o tempo de consulta fosse muito curto, o app gastaria muita bateria e dados móveis fazendo requisições sem parar, mas se fosse muito longo, o usuário teria um painel desatualizado enquanto a rede bancária já teria mudado de líder, impactando a consistência. Portanto, escolhi um meio termo, sendo este os dois segundos.

2. Caso o aplicativo faça uma consulta bem no meio das eleições e duas agências respondam líderes diferentes, o app exibirá a resposta da agência que ele conseguiu contatar primeiro na sua lista de tentativas. Mas não é um problema real, pois é uma inconsistência temporária, que se resolve sozinha, já que, como o app faz consultas contínuas, na próxima verificação o algoritmo de Bully no backend já terá terminado de eleger e anunciar o novo líder definitivo. Assim, o painel do aplicativo vai se corrigir automaticamente na tela do usuário.

3. Comparando a arquitetura do app Flutter com a do frontend web do Sprint 1, o que foi reaproveitado foi a lógica de comunicação com o servidor, pois o app consome exatamente a mesma API REST, utiliza o mesmo formato de dados em JSON para enviar e receber informações, e mantém a mesma forma de autenticação, recebendo o token JWT no login e enviando no cabeçalho das próximas requisições.

A diferença foi na forma de construir a interface e gerenciar o comportamento do sistema. Enquanto na web o projeto era baseado em várias páginas HTML separadas com scripts manipulando diretamente os elementos da tela, no mobile a arquitetura precisou ser em formato de componentes visuais (chamados widgets) que controlam seus próprios estados internos. Além disso, no Flutter foi necessário usar um sistema de navegação nativo para empilhar telas e lidar com o temporizador que faz consultas contínuas para atualizar o painel da agência líder, sem congelar a interface do usuário.

## 9.6 - Parte E

1. A agência compara o vetor inteiro em vez de olhar apenas para o saldo porque o valor do saldo pode sofrer alterações e, mesmo assim, acabar voltando exatamente ao que era antes. Por exemplo, se a conta tem 100 reais, alguém deposita 50 e logo depois saca 50, o saldo final continua sendo 100. Se verificasse somente o saldo pareceria que nada mudou, mas a comparação de vetores consegue registrar a relação de causa e efeito, e detectar que houveram mudanças, provando que eventos aconteceram enquanto o aplicativo estava desconectado.

2. Essa simplificação de considerar qualquer avanço no vetor da agência como conflito existe porque o relógio vetorial foi instanciado para ordenar a troca de mensagens globais entre as agências. Como a agência inteira compartilha o mesmo relógio, a transação de uma pessoa faz o vetor avançar para todos. Para que a detecção fosse precisa e isolada, seria necessário que cada conta bancária tivesse o seu próprio relógio vetorial, registrando apenas as movimentações exclusivas daquela conta.

3. Quando uma sincronização é recusada e devolve o status 409, o aplicativo não deve descartar a operação em silêncio e nem tentar forçá-la de novo automaticamente, pois a pessoa pode acabar ficando, por exemplo, com o saldo negativo ao tentar sacar um dinheiro que não tem mais. A escolha ideal de design é usar os dados devolvidos pela agência para atualizar a interface e mostrar um alerta com o saldo real da conta. Dessa forma, informa-se o usuário sobre a mudança e dá a ele a responsabilidade de decidir se a operação pendente ainda faz sentido diante da nova realidade do seu saldo.

## 10.3 - Parte F

1. Para o armazenamento local do aplicativo, a biblioteca escolhida foi o sqflite, que implementa um banco de dados relacional SQLite diretamente no dispositivo móvel. Essa escolha foi feita porque os dados do modo offline-first possuem uma estrutura bem definida e relacional, com uma tabela (contas_cache) que armazena o último saldo e o relógio vetorial conhecidos de cada conta por agência, enquanto outra tabela (operacoes_pendentes) funciona como uma fila ordenada para registrar e remover com segurança cada operação feita sem internet à medida que são sincronizadas. Durante o desenvolvimento, também foram consideradas alternativas como o Hive (banco NoSQL baseado em chave-valor) e o Drift (camada reativa sobre o SQLite), mas o sqflite se mostrou a opção mais direta e padronizada para manipular filas sem adicionar complexidade demais ao projeto.

2. No momento em que a sincronização da tarefa 5 foi recusada pelo backend com o erro 409, a tela do aplicativo exibiu automaticamente um alerta pop-up. Esse alerta informou de maneira clara que houve um conflito, mostrando o vetor que o app conhecia, o vetor atualizado da agência e exibindo o estado real e atual da conta (com o saldo verdadeiro devolvido pelo servidor). Ao mesmo tempo, a operação conflitante foi removida da fila de tentativas automáticas. Essa abordagem de design foi escolhida em vez de um descarte silencioso ou de uma repetição forçada oculta porque, em um sistema bancário, a pessoa usuária precisa saber imediatamente que sua conta foi movimentada por outro meio enquanto estava offline. Assim, ela recebe a responsabilidade e a transparência necessárias para decidir se deve ou não refazer a operação com base no saldo real.

3. O risco que a interface de usuário otimista traz é a ilusão de se ter saldo, em que a pessoa pode olhar para a tela, acreditar que possui um dinheiro disponível e acabar assumindo compromissos financeiros que serão negados depois. Para reduzir esse risco, o design do aplicativo busca ser transparente. Assim, sempre que o saldo é alterado offline, a cor do banner informativo muda de verde para amarelo e textos de aviso como "Saldo provisório" aparecem junto ao valor do dinheiro, além de um banner fixo no topo da tela alertando que existem operações na fila aguardando conexão. Isso garante que o usuário tenha o feedback imediato da sua ação, mas sem confundir um saldo pendente com um saldo oficialmente confirmado pelo banco.

---

## Sprint 4

## 2.1 Funcionalidade adicional: Prazos do 2PC configuráveis por variáveis de ambiente

Foi escolhida esta funcionalidade, em que os prazos do protocolo deixam de ser constantes no código e passam a vir de variáveis de ambiente, repassadas pelo `docker-compose.yml` (valores no arquivo `.env`, modelo em `.env.example`):

| Variável | O que controla | Padrão |
| --- | --- | --- |
| `TIMEOUT_VOTO_MS` | Quanto o coordenador espera o voto de cada participante na fase 1; passou do prazo, o voto conta como NÃO (ABORT) | 2000 |
| `TIMEOUT_ENCAMINHAMENTO_MS` | Quanto uma agência espera ao encaminhar o pedido de transferência para a líder | 15000 |
| `INTERVALO_REENTREGA_MS` | De quanto em quanto tempo o coordenador reentrega decisões ainda não confirmadas | 3000 |
| `INTERVALO_RESOLUCAO_MS` | De quanto em quanto tempo um participante em dúvida consulta o coordenador | 3000 |

Essa funcionalidade é útil, pois os cenários da Parte D dependem de tempo: com o voto de 2 s, o cenário 2 leva alguns segundos para abortar. Com prazos menores, os testes de falha ficam rápidos e, com prazos maiores, uma rede lenta não aborta transferências à toa. 

## 5.10 - Parte A

1. O arquivo é gravado em um temporário e depois renomeado, em vez de sobrescrever o arquivo definitivo diretamente, porque a operação de renomear (rename) no sistema operacional é atômica, ou seja, acontece de uma vez só, sem meio-termo. Assim, se a agência escrevesse direto no arquivo definitivo e caísse no meio do processo (por queda de energia, por exemplo, ou erro no código), o arquivo original ficaria cortado pela metade, vazio ou corrompido com um texto JSON inválido. Na próxima vez que a agência ligasse, ela não conseguiria ler os saldos e perderia todos os dados. Com o temporário e o fsync (que força a gravação física no disco antes de renomear), se a agência cair no meio da escrita, apenas o arquivo .tmp fica incompleto, enquanto o arquivo principal continua intacto com o último estado válido.

2. Se o volume fosse removido do docker-compose.yml e os containers fossem recriados com down e up, o disco interno do container seria zerado e todas as contas e saldos criados anteriormente desapareceriam por completo. Se isso acontecesse com um participante no meio de uma transação 2PC logo após ele votar SIM, ele esqueceria tanto a promessa feita ao coordenador quanto a reserva do dinheiro que estava travada na conta. Portanto, quando o coordenador mandasse a decisão final de COMMIT, esse participante não saberia que transação era aquela (ou não teria mais a reserva garantida), permitindo que o dinheiro fosse gasto duas vezes ou deixando o banco inconsistente, em que uma agência descontou ou creditou o valor e a outra não.

3. Sim, zerar o relógio vetorial ao reiniciar pode violar a causalidade nos logs. Um exemplo seria: a Agência 0 faz um depósito com o relógio em [5, 0, 0], envia uma mensagem para a Agência 1 (que atualiza o relógio dela para [5, 1, 0]) e depois a Agência 0 cai. Quando a Agência 0 reinicia do zero, o relógio dela volta para [0, 0, 0], e ao registrar um novo evento local ele marca [1, 0, 0]. Ao analisar os logs depois, parecerá que esse evento novo ([1, 0, 0]) aconteceu antes da mensagem recebida pela Agência 1 ([5, 1, 0]), invertendo a ordem real em que ocorreu. Uma correção simples seria salvar o vetor atual do relógio dentro do mesmo arquivo estado-agencia.json (no método salvar()) para recuperá-lo ao reiniciar a agência.

4. O principal limite de usar um segredo compartilhado (token fixo) é que todas as agências têm exatamente a mesma permissão e não dá para saber qual agência específica fez a chamada, nem bloquear apenas uma se ela fosse invadida, por exemplo. Além disso, se esse token vazar em algum log ou repositório, qualquer pessoa externa ganha acesso total às rotas financeiras internas, e trocar a senha exige reiniciar todas as agências ao mesmo tempo. Uma solução mais robusta seria isolar as agências em uma rede privada interna (onde portas internas não ficam expostas para a internet), usando TLS mútuo, em que cada agência possui seu próprio certificado digital para provar sua identidade de forma criptografada e individual.

## 6.6 - Parte B

1. O participante grava a promessa em disco antes de responder SIM porque, no momento em que envia esse voto, ele assume um compromisso definitivo de que conseguirá realizar aquela operação quando o coordenador mandar. Se ele respondesse SIM primeiro e caísse antes de salvar no disco, o coordenador receberia o voto positivo e poderia mandar todas as agências efetivarem a transferência (COMMIT). Porém, quando o participante caído reiniciasse, ele não teria nenhum registro da promessa ou da reserva feita, deixando o saldo inconsistente.

2. Uma operação ser idempotente significa que não importa quantas vezes executá-la, ela produz exatamente o mesmo resultado de executá-la uma única vez, sem descontar ou creditar o dinheiro repetidamente. A rede torna isso obrigatório porque mensagens podem atrasar ou falhar no meio do caminho. Se o coordenador manda o aviso de COMMIT e a confirmação de recebimento se perde na rede, ele vai enviar a mesma ordem de novo por segurança. Sem a idempotência, o participante aplicaria o desconto ou o crédito duas vezes na mesma conta do cliente, gerando inconsistência.

3. Depois de votar SIM, o participante não pode abortar a operação sozinho porque, ao votar, ele abriu mão da sua autonomia, como uma promessa ao coordenador. Enquanto o participante espera uma resposta, o coordenador pode já ter recebido o voto SIM de todas as agências, decidido pelo COMMIT e até enviado a ordem para a outra agência creditar o dinheiro na conta de destino. Se o primeiro participante decidisse cancelar por conta própria por causa da demora, ele liberaria o dinheiro na origem enquanto o destino já recebeu o crédito, criando dinheiro do nada e quebrando a integridade do banco.

4. O débito apenas reserva o valor na fase 1 em vez de descontar logo, porque a transação ainda pode ser cancelada se a outra agência falhar (por exemplo, se a conta de destino não existir), evitando ter que desfazer lançamentos reais no saldo a todo momento. Se não existisse essa reserva para "travar" o valor prometido, duas transferências simultâneas de R$ 800, por exemplo, saindo de uma conta com saldo de R$ 1.000 olhariam para o mesmo saldo livre ao mesmo tempo, votariam SIM para ambas e prometeriam R$ 1.600 que o cliente não tem, deixando a conta negativa ou causando falha grave na hora de efetivar o débito na fase 2.

## 7.4 - Parte C

1. O coordenador grava a decisão em disco antes de comunicá-la aos participantes porque esse momento representa o ponto sem volta da transação, garantindo que ele não mude de ideia nem esqueça o que decidiu caso sofra uma falha logo em seguida. Se a ordem fosse inversa, enviando a decisão primeiro para depois gravar, e o coordenador caísse no meio desse intervalo, um dos participantes já teria recebido o aviso e aplicado o COMMIT (movendo o dinheiro), enquanto o coordenador, ao reiniciar sem registro em disco, aplicaria o aborto (ABORT) para a transação pendente. Isso faria com que o outro participante recebesse a ordem de cancelar e devolvesse a reserva, deixando o banco em um estado inconsistente onde o dinheiro foi creditado no destino sem nunca ter sido descontado na origem.

2. O aborto presumido é seguro para transações que estavam na fase 1 quando o coordenador caiu porque, se ele ainda não havia gravado uma decisão em disco, significa que nenhuma ordem de COMMIT foi enviada a qualquer participante e ninguém efetivou a transferência nos saldos. Assim, ao voltar da queda e declarar ABORT, todos os participantes que haviam votado SIM apenas liberam o valor reservado, devolvendo as contas ao estado inicial sem perdas. Por outro lado, presumir COMMIT seria muito inseguro porque o coordenador pode ter caído antes mesmo de receber todos os votos, ou um dos participantes pode ter votado NAO por falta de saldo ou conta inexistente. Então, forçar o COMMIT nessa situação aplicaria uma operação inválida.

3. O fato de uma mesma agência atuar simultaneamente como coordenadora e participante não causa problema algum para o protocolo, pois os papéis são separados dentro da aplicação. No código, o serviço do coordenador (coordenador.js) realiza chamadas HTTP normalmente para as URLs de todos os participantes envolvidos usando config.AGENCIAS. Com isso, quando o participante é ela mesma (por exemplo, a Agência 2), ela apenas faz uma requisição HTTP para a própria URL (http://agencia-2:4002/2pc/preparar), passando pelo seu módulo de participante (participante.js), que grava a promessa em estado.participacoes de forma independente dos registros de estado.coordenacoes. Além disso, se as duas contas da transferência pertencerem à mesma agência, o código diferencia cada participação usando a chave composta ${txId}:${operacao.tipo} (txId:DEBITO e txId:CREDITO), evitando qualquer conflito.

4. Em comparação com a abordagem assíncrona da Sprint 2 que debitava a conta de origem primeiro e só depois publicava a mensagem de crédito no RabbitMQ, o 2PC garante a atomicidade (tudo ou nada). Então, o dinheiro nunca sai de uma conta sem entrar na outra, eliminando o risco de perdas financeiras caso a agência caia ou a fila falhe entre o débito e o envio da mensagem. Entretanto, o 2PC introduz custos de latência e disponibilidade, pois a transferência deixa de ser imediata e precisa aguardar duas etapas de comunicação pela rede e gravações síncronas em disco antes de responder ao cliente, além de tornar o sistema bloqueante, já que, se o coordenador cair após a fase de votação, o saldo reservado fica travado até que ele se recupere.


### Registro dos Cenários de Falha (Parte D)

#### Cenário 1: Participante fora do ar na fase 1

* **O que foi feito:** A `agencia-1` (responsável pela conta de destino `1`) foi parada manualmente via `docker compose stop agencia-1` antes do envio de uma transferência de R$ 100 da conta `0` para a conta `1`. Em seguida, a agência foi religada com `docker compose start agencia-1`.
* **O que se esperava:** Que o coordenador não obtivesse resposta da `agencia-1` dentro do tempo limite (timeout), considerasse o voto como `NAO` e decidisse pelo `ABORT` da transação, liberando o valor reservado na conta de origem.
* **O que se observou:** A transferência foi abortada por timeout (`ABORT`), e a `agencia-0` desfez a reserva de R$ 100 imediatamente.
* **Verificação do invariante:** **Respeitado.** Nenhum valor foi debitado ou creditado, a soma total dos saldos permaneceu inalterada e `reservado` voltou a `0`.

---

#### Cenário 2: Participante cai depois de votar (`participante-apos-votar`)

* **O que foi feito:** Foi configurada a variável `FALHA_2PC_0="participante-apos-votar"` na `agencia-0` (conta `0` com saldo de R$ 1.000 e conta `1` com saldo de R$ 500) e disparada uma transferência de R$ 100 da conta `0` para a conta `1`.
* **O que se esperava:** Que a `agencia-0` gravasse a reserva em disco, votasse `SIM` e caísse antes de responder ao coordenador; que o coordenador decidisse `ABORT` por timeout; e que, ao reiniciar automaticamente, a `agencia-0` consultasse o coordenador e liberasse a reserva.
* **O que se observou:** A transferência retornou `ABORT` (`"Agência não respondeu a tempo."`). Nos logs da `agencia-0`, confirmou-se a queda logo após o voto e a resolução automática após o reinício.
* **Verificação do invariante:** **Respeitado.** A soma dos saldos permaneceu em R$ 1.500 (conta `0` com R$ 1.000 e conta `1` com R$ 500) e nenhuma reserva ficou presa (`reservado: 0`).

---

#### Cenário 3: Coordenador cai antes de decidir (`coordenador-antes-de-decidir`)

* **O que foi feito:** Foi configurada a variável `FALHA_2PC_2="coordenador-antes-de-decidir"` na líder (`agencia-2`) e disparada uma transferência de R$ 100 da conta `0` (R$ 1.000) para a conta `1` (R$ 500).
* **O que se esperava:** Que os participantes votassem `SIM`, o coordenador caísse antes de gravar qualquer decisão e, ao reiniciar automaticamente, aplicasse o aborto presumido (`2PC_ABORTO_PRESUMIDO`), comunicando o `ABORT` aos participantes para liberarem as reservas.
* **O que se observou:** O cliente recebeu erro 503 (`"Coordenador indisponível. Nada foi aplicado; tente novamente."`). Ao reiniciar, a `agencia-2` abortou a transação pendente e enviou o `ABORT` às agências `0` e `1`:
* **Verificação do invariante:** **Respeitado.** A conta `0` manteve o saldo de R$ 1.000 com `reservado: 0`, e a soma total dos saldos seguiu inalterada em R$ 1.500.

---

#### Cenário 4: Coordenador cai depois de decidir COMMIT (`coordenador-apos-decidir`)

* **O que foi feito:** Foi configurada a variável `FALHA_2PC_2="coordenador-apos-decidir"` na líder (`agencia-2`) e disparada uma transferência de R$ 100 da conta `0` (saldo inicial R$ 900) para a conta `1` (saldo inicial R$ 600).
* **O que se esperava:** Que o coordenador gravasse a decisão `COMMIT` em disco antes de cair, o cliente recebesse erro 503 pela queda, mas ao reiniciar automaticamente o coordenador reentregasse o `COMMIT` e concluísse a transferência.
* **O que se observou:** O cliente recebeu a resposta de erro `"Coordenador indisponível. Nada foi aplicado; tente novamente."`, porém, segundos depois, a consulta às contas mostrou que o débito e o crédito foram efetivados pela reentrega automática:
* **Verificação do invariante:** **Respeitado.** O dinheiro saiu de uma conta e entrou na outra sem perdas (soma mantida em R$ 1.500) e sem reservas presas (`reservado: 0`).

---

#### Cenário 5: O bloqueio do 2PC

* **O que foi feito:** Com o reinício automático da `agencia-2` desativado temporariamente e `FALHA_2PC_2="coordenador-antes-de-decidir"` ativo, foi disparada uma transferência de R$ 100 da conta `0` (saldo de R$ 800) para a conta `1`. Após a queda da líder, ela foi mantida fora do ar para observar o comportamento dos participantes.
* **O que se esperava:** Que os participantes ficassem "em dúvida" após votarem `SIM`, registrassem o bloqueio aguardando o coordenador, mantivessem os R$ 100 presos em `reservado` (impedindo o saque total da conta) e só liberassem o valor quando o coordenador voltasse ao ar.
* **O que se observou:** Enquanto a `agencia-2` permaneceu desligada, a `agencia-0` ficou bloqueada tentando consultar o status da transação, mantendo `reservado: 100` (`disponivel: 700`) e recusando um saque de R$ 800 com erro 422 (`Saldo insuficiente`). Ao religar a `agencia-2`, o aborto presumido foi aplicado e a reserva foi liberada.
* **Verificação do invariante:** **Respeitado.** Durante o bloqueio o dinheiro ficou protegido (impedindo gasto duplo) e, após o retorno do coordenador, a reserva foi liberada (`reservado: 0`) mantendo a soma total dos saldos intacta.

## 8.7 - Parte D

1. Isso não gera inconsistência porque o participante que votou SIM apenas reservou o dinheiro em disco, sem alterar definitivamente o saldo da conta, enquanto aguardava a decisão do coordenador. No protocolo 2PC, quem "vence" sempre é o coordenador, pois somente ele tem autoridade para tomar e gravar a decisão final (COMMIT ou ABORT). Quando o participante cai e reinicia, ele percebe que a transação ficou no estado PREPARADO (em dúvida) e sua rotina periódica (resolverEmDuvida) consulta a rota /2pc/status/:txId do coordenador, descobrindo que a decisão foi ABORT e liberando o valor reservado sem prejuízo algum.

2. O dinheiro ficar preso enquanto o coordenador está fora trata-se de uma falha de disponibilidade, e não de segurança. A segurança continua garantida porque nenhum dado é corrompido, o dinheiro não some e o participante impede que o valor reservado seja gasto por outra operação (recusando saques). Porém, a disponibilidade fica comprometida porque o protocolo perde a capacidade de progredir e concluir a operação enquanto o coordenador estiver fora do ar, deixando o cliente impedido de movimentar aquela quantia até que o coordenador se recupere.

3. Para um banco real, deixar o cliente sem saber se o dinheiro saiu ou não após um erro de conexão é inaceitável, pois gera insegurança e risco de o usuário tentar repetir a transferência e acabar pagando duas vezes. Para resolver isso, a API deve oferecer um identificador único da transação (txId) logo no início da requisição (ou associado a uma chave de idempotência enviada pelo cliente) e um endpoint de consulta de status/comprovante (como GET /comprovantes/:txId). Assim, se a conexão cair durante a transferência, o aplicativo do cliente consulta esse endpoint usando o txId para verificar se o resultado final foi COMMIT ou ABORT antes de decidir se deve tentar novamente.

4. Mesmo que o algoritmo de Bully eleja uma nova agência como líder para assumir as próximas transferências, quem resolve as transações que já estavam em andamento continua sendo a líder antiga quando ela voltar ao ar e executar coordenador.recuperar(). O código deste roteiro não transfere a responsabilidade de transações pendentes para a nova líder, pois os participantes guardam o ID fixo do coordenador original (p.coordenador) e só perguntam o status para ele, enquanto a nova líder nem sequer conhece as transações antigas, já que o estado fica gravado no volume privado (dados-<id>) de cada agência. Para que a nova líder pudesse assumir e resolver transações em aberto imediatamente, faltaria armazenar o estado das coordenações em um banco de dados compartilhado e permitir que os participantes consultassem o líder atual eleito pelo Bully em vez do coordenador original.

## 9.3 - Parte E

1. Em um sistema real o crescimento infinito do histórico de transações torna-se um problema, pois esgota o espaço em disco e deixa cada gravação atômica (que reescreve o arquivo estado.json inteiro) e a inicialização dos serviços cada vez mais lentas. Uma política de limpeza adequada seria arquivar ou remover periodicamente apenas as transações já finalizadas (CONCLUIDA, COMMITADO ou ABORTADO) após uma janela de tempo segura, como por exemplo, 24 horas depois de concluídas, que é suficiente para que qualquer reentrega tardia de rede seja feita. O cuidado com o aborto presumido é que o coordenador nunca deve apagar o registro de uma transação em que o resultado final foi COMMIT antes de ter certeza de que todos os participantes já aplicaram a decisão, pois se um participante demorar para se recuperar, consultar o status daquele txId e o coordenador não encontrar o registro por ter sido limpo cedo demais, ele responderá ABORT por presunção, gerando inconsistência entre quem já havia efetivado o débito/crédito e quem recebeu a resposta de cancelamento.

2. O relógio vetorial ajuda a reconstruir a relação de causalidade (causa e efeito) entre mensagens trocadas por agências diferentes quando os relógios físicos das máquinas estão dessincronizados ou quando eventos acontecem em poucos milissegundos. Um exemplo disso seria que, se uma agência cai, reinicia e inicia uma nova eleição de líder enquanto outra agência ainda está tentando entregar um voto ou uma decisão de uma transação anterior, o horário de parede pode mostrar que a decisão foi enviada antes do anúncio do novo líder devido a diferenças de milissegundos nos relógios dos containers, enquanto o relógio vetorial prova exatamente quais eventos cada agência já conhecia no momento em que tomou sua decisão, deixando claro se uma mensagem de ABORT ou de eleição foi causada pela queda ou se ocorreu de forma concorrente.

## 10.7 - Parte F

1. No código da função gerar-comprovante, a idempotência é garantida em duas partes: primeiro, ao salvar o arquivo no S3 com a chave fixa comprovantes/${ev.txId}.json (PutObjectCommand), pois se a mensagem rodar duas vezes, o arquivo apenas é sobrescrito com os mesmos dados sem criar cópias duplicadas; segundo, na gravação no DynamoDB usando a opção ConditionExpression: 'attribute_not_exists(txId)' dentro do PutCommand, que manda o banco só salvar o item se aquele código txId ainda não existir. Um cenário concreto em que a mesma mensagem chega duas vezes acontece quando a Lambda termina de salvar o comprovante no banco, mas uma falha na rede impede que o aviso de conclusão chegue de volta à fila SQS dentro do tempo limite. Assim, a fila acha que a função travou e entrega a mesma mensagem novamente para outra execução da Lambda.

2. Usar batchItemFailures serve para avisar a fila SQS exatamente quais mensagens individuais do lote deram erro, fazendo com que apenas elas voltem para a fila para serem reprocessadas de novo depois. Se a função simplesmente lançasse uma exceção geral no meio do código, a AWS consideraria que o lote inteiro de mensagens falhou e devolveria todas elas para a fila, fazendo com que as mensagens que já tinham sido processadas com sucesso fossem executadas novamente sem necessidade e desperdiçando tempo e processamento.

3. Para um banco real, perder o comprovante de uma transferência que já foi aprovada não é aceitável, pois o cliente precisa ter a prova da operação realizada e o extrato precisa bater com o histórico. O padrão Outbox resolve isso garantindo que o banco nunca salve a decisão sem guardar também o aviso que precisa ser enviado. Com este padrão, no ICEIBank, basta fazer a coordenadora gravar, dentro do mesmo arquivo e na mesma escrita atômica em disco em que registra decisao = 'COMMIT' (ou 'ABORT'), uma marcação como eventoNuvemPendente: true junto com os dados do evento, e um processo em segundo plano ficaria verificando as transações com essa marcação pendente para publicar no SNS e só mudar para false depois que a nuvem confirmar o recebimento.

4. Rodar a coordenação em containers facilita manter o estado vivo na memória e em volumes locais, oferece resposta imediata sem atraso de inicialização e permite controlar o ciclo de vida completo das agências, mas tem um custo fixo (ou seja, sem clientes usando, os servidores continuam ligados) e exige configurar manualmente mais máquinas para crescer. Já rodar o comprovante em serverless escala sozinho de zero a milhares de execuções simultâneas e cobra apenas pelo uso gerando comprovantes, mas dificulta guardar dados locais (exigindo serviços externos como S3 e DynamoDB) e sofre com a latência ao executar uma função que está há muito tempo parada (partida a frio). Fazer o 2PC dentro de uma função serverless seria uma péssima ideia porque ele exige várias rodadas de troca de mensagens síncronas, bloqueios em memória e timers de recuperação rodando sempre. Porém, as funções serverless têm tempo máximo de execução curto, são encerradas logo após responder e não mantêm estado confiável entre chamadas.

5. Um aspecto que se comporta diferente na AWS real é o sistema de permissões (IAM) e as políticas de acesso entre serviços. Enquanto no LocalStack a maioria das coisas funciona por padrão com credenciais falsas e permissões liberadas automaticamente, na AWS real uma Lambda só consegue ler da fila SQS, gravar no S3 e escrever no DynamoDB se criar regras de segurança bem específicas autorizando cada ação exata em um recurso. Se isso não for configurado, tudo falha imediatamente com erro de acesso negado na AWS real.
