package br.iceibank.comprovantes;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

public class ConsultarComprovanteHandler
        implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private static final Pattern TX_ID = Pattern.compile("[A-Za-z0-9._-]{1,100}");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final DynamoDbClient dynamo;
    private final String tabela;

    public ConsultarComprovanteHandler() {
        this(ClientesAws.dynamo(), System.getenv().getOrDefault("TABELA", "comprovantes"));
    }

    ConsultarComprovanteHandler(DynamoDbClient dynamo, String tabela) {
        this.dynamo = dynamo;
        this.tabela = tabela;
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent requisicao, Context contexto) {
        String txId = extrairTxId(requisicao);
        if (txId == null) {
            return resposta(400, Map.of("erro", "Informe o txId"));
        }
        if (!TX_ID.matcher(txId).matches()) {
            return resposta(400, Map.of("erro", "txId com formato inválido"));
        }

        Map<String, AttributeValue> item = dynamo.getItem(GetItemRequest.builder()
                .tableName(tabela)
                .key(Map.of("txId", AttributeValue.fromS(txId)))
                .build()).item();
        if (item == null || item.isEmpty()) {
            return resposta(404, Map.of("erro", "Comprovante nao encontrado"));
        }
        return resposta(200, paraMapa(item));
    }

    private static String extrairTxId(APIGatewayProxyRequestEvent requisicao) {
        if (requisicao.getPathParameters() != null && requisicao.getPathParameters().get("txId") != null) {
            return requisicao.getPathParameters().get("txId");
        }
        if (requisicao.getQueryStringParameters() != null) {
            return requisicao.getQueryStringParameters().get("txId");
        }
        return null;
    }

    private static Map<String, Object> paraMapa(Map<String, AttributeValue> item) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        for (String campo : new String[] {"txId", "resultado", "valor", "idOrigem", "idDestino", "emitidoEm"}) {
            AttributeValue v = item.get(campo);
            if (v == null) {
                continue;
            }
            mapa.put(campo, v.n() != null ? new BigDecimal(v.n()) : v.s());
        }
        return mapa;
    }

    private static APIGatewayProxyResponseEvent resposta(int status, Object corpo) {
        try {
            return new APIGatewayProxyResponseEvent()
                    .withStatusCode(status)
                    .withHeaders(Map.of("content-type", "application/json"))
                    .withBody(MAPPER.writeValueAsString(corpo));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
