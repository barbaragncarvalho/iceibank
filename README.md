# IceiBank

Sistema bancário distribuído particionado em três agências independentes, desenvolvido em Java com Spring Boot no backend e uma interface web moderna e desacoplada em HTML, CSS e JavaScript no frontend.

O projeto conta com autenticação baseada em JWT (JSON Web Token), sincronização de eventos lógicos via Relógios de Lamport, controle de concorrência e transferências financeiras locais e entre agências.

## Como Executar o Backend (sem Docker)

Antes, defina os segredos (obrigatórios; o backend recusa subir sem eles) no mesmo terminal:

```
$env:TOKEN_INTERNO="um-valor-longo-e-aleatorio"
$env:JWT_SECRET="um-segredo-com-pelo-menos-32-caracteres"
```
(No Linux/macOS: `export TOKEN_INTERNO=...`.) Opcionais: `DATA_DIR` (pasta do estado durável, padrão `data`), `FALHA_2PC` (injeção de falhas), `RABBITMQ_URL`.

O sistema precisa que as três instâncias das agências estejam rodando simultaneamente. Abra três terminais separados na pasta do backend (iceibank/agenciaJava):

Terminal 1 — Agência 0 (Porta 4047):

```
$env:AGENCIA_ID="0"; ./mvnw spring-boot:run
```

Terminal 2 — Agência 1 (Porta 4048):
```
$env:AGENCIA_ID="1"; ./mvnw spring-boot:run
```

Terminal 3 — Agência 2 (Porta 4049):
```
$env:AGENCIA_ID="2"; ./mvnw spring-boot:run
```

## Como Executar o Frontend
Após ter o backend executando, faça:

1. Abra a pasta do projeto no VS Code.

2. Navegue até o diretório frontend/.

3. Clique com o botão direito sobre o arquivo ``index.html`` e selecione Open with Live Server.

Prontinho, basta usar.

## Docker (Sprint 4)

```
cp .env.example .env      # preencha TOKEN_INTERNO e JWT_SECRET
docker compose up --build
```

As agências sobem em `localhost:4000`, `4001` e `4002` (`PORTA_BASE=4000` no compose). Para usar o frontend com o Docker, altere `PORTA_BASE` em `frontend/js/api.js` de 4047 para 4000; no script `transacoes.js`, exporte `PORTA_BASE=4000`. O estado de cada agência fica em um volume (`dados-N`) e sobrevive a reinícios. O compose da versão Node está em `docker-compose.node.yml`.

Injeção de falhas do 2PC: `FALHA_2PC_1=participante-apos-votar docker compose up` (valores: `participante-apos-votar`, `participante-antes-de-aplicar`, `coordenador-antes-de-decidir`, `coordenador-apos-decidir`).

## Nuvem local: SNS, SQS, Lambda, S3, DynamoDB (Parte F)

```
(cd serverless-java && ./mvnw package)         # gera serverless/build/comprovantes-lambda.jar
docker compose --profile nuvem up --build -d
docker compose exec localstack sh /scripts/init-java.sh
```

Copie o ARN do tópico para `SNS_TOPIC_ARN` no `.env` (`arn:aws:sns:us-east-1:000000000000:iceibank-transferencias-concluidas`) e reinicie as agências. Cada transferência concluída gera `comprovantes/{txId}.json` no S3 e um item no DynamoDB. O script imprime a URL do API Gateway para consultar um comprovante por `txId`.