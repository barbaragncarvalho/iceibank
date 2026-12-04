import { DynamoDBClient } from '@aws-sdk/client-dynamodb';
import { DynamoDBDocumentClient, GetCommand } from '@aws-sdk/lib-dynamodb';

const TABELA = process.env.TABELA || 'comprovantes';
const dynamo = DynamoDBDocumentClient.from(new DynamoDBClient({}));

export async function handler(event) {
    const txId = event.pathParameters?.txId || event.queryStringParameters?.txId;
    if (!txId) {
        return { statusCode: 400, headers: { 'content-type': 'application/json' }, body: JSON.stringify({ erro: 'Informe o txId' }) };
    }

    const resp = await dynamo.send(new GetCommand({ TableName: TABELA, Key: { txId } }));
    if (!resp.Item) {
        return { statusCode: 404, headers: { 'content-type': 'application/json' }, body: JSON.stringify({ erro: 'Comprovante nao encontrado' }) };
    }

    return {
        statusCode: 200,
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify(resp.Item),
    };
}