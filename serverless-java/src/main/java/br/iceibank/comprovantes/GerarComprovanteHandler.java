package br.iceibank.comprovantes;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class GerarComprovanteHandler implements RequestHandler<SQSEvent, SQSBatchResponse> {

    private static final Pattern TX_ID = Pattern.compile("[A-Za-z0-9._-]{1,100}");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final S3Client s3;
    private final DynamoDbClient dynamo;
    private final String bucket;
    private final String tabela;

    public GerarComprovanteHandler() {
        this(ClientesAws.s3(), ClientesAws.dynamo(),
                System.getenv().getOrDefault("BUCKET", "iceibank-comprovantes"),
                System.getenv().getOrDefault("TABELA", "comprovantes"));
    }

    GerarComprovanteHandler(S3Client s3, DynamoDbClient dynamo, String bucket, String tabela) {
        this.s3 = s3;
        this.dynamo = dynamo;
        this.bucket = bucket;
        this.tabela = tabela;
    }

    @Override
    public SQSBatchResponse handleRequest(SQSEvent event, Context contexto) {
        List<SQSBatchResponse.BatchItemFailure> falhas = new ArrayList<>();
        for (SQSEvent.SQSMessage mensagem : event.getRecords()) {
            try {
                processar(mensagem.getBody());
            } catch (MensagemInvalidaException e) {
                System.err.println("Mensagem " + mensagem.getMessageId() + " descartada: " + e.getMessage());
            } catch (RuntimeException e) {
                System.err.println("Falha ao processar " + mensagem.getMessageId() + ": " + e);
                falhas.add(new SQSBatchResponse.BatchItemFailure(mensagem.getMessageId())); 
            }
        }
        return new SQSBatchResponse(falhas);
    }

    private void processar(String corpo) {
        JsonNode evento = lerEvento(corpo);
        String txId = evento.get("txId").asText();
        String resultado = evento.get("resultado").asText();
        BigDecimal valor = evento.get("valor").decimalValue();
        int idOrigem = evento.get("idOrigem").asInt();
        int idDestino = evento.get("idDestino").asInt();
        String emitidoEm = evento.hasNonNull("decididaEm") ? evento.get("decididaEm").asText()
                : Instant.now().toString();

        ObjectNode comprovante = ((ObjectNode) evento).deepCopy();
        comprovante.put("emitidoEm", emitidoEm);
        comprovante.put("mensagem", "COMMIT".equals(resultado)
                ? "Transferencia concluida." : "Transferencia nao realizada.");

        s3.putObject(PutObjectRequest.builder()
                        .bucket(bucket)
                        .key("comprovantes/" + txId + ".json")
                        .contentType("application/json")
                        .build(),
                RequestBody.fromString(comprovante.toString()));

        try {
            dynamo.putItem(PutItemRequest.builder()
                    .tableName(tabela)
                    .item(Map.of(
                            "txId", AttributeValue.fromS(txId),
                            "resultado", AttributeValue.fromS(resultado),
                            "valor", AttributeValue.fromN(valor.toPlainString()),
                            "idOrigem", AttributeValue.fromN(String.valueOf(idOrigem)),
                            "idDestino", AttributeValue.fromN(String.valueOf(idDestino)),
                            "emitidoEm", AttributeValue.fromS(emitidoEm)))
                    .conditionExpression("attribute_not_exists(txId)") 
                    .build());
        } catch (ConditionalCheckFailedException jaExiste) {

        }
    }

    private JsonNode lerEvento(String corpo) {
        try {
            JsonNode externo = MAPPER.readTree(corpo);
            JsonNode evento = externo != null && externo.hasNonNull("Message")
                    ? MAPPER.readTree(externo.get("Message").asText()) : externo;
            validar(evento);
            return evento;
        } catch (JsonProcessingException e) {
            throw new MensagemInvalidaException("JSON inválido", e);
        }
    }

    private static void validar(JsonNode evento) {
        if (evento == null || !evento.isObject()) {
            throw new MensagemInvalidaException("a mensagem não é um objeto JSON");
        }
        for (String campo : List.of("txId", "resultado", "valor", "idOrigem", "idDestino")) {
            if (!evento.hasNonNull(campo)) {
                throw new MensagemInvalidaException("campo obrigatório ausente: " + campo);
            }
        }
        if (!TX_ID.matcher(evento.get("txId").asText()).matches()) {
            throw new MensagemInvalidaException("txId com formato inválido");
        }
        if (!evento.get("valor").isNumber() || !evento.get("idOrigem").canConvertToInt()
                || !evento.get("idDestino").canConvertToInt()) {
            throw new MensagemInvalidaException("valor, idOrigem ou idDestino com tipo inválido");
        }
    }
}
