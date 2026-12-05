package br.iceibank.comprovantes;

import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

import java.net.URI;

final class ClientesAws {

    private static final String ENDPOINT = System.getenv("AWS_ENDPOINT_URL");

    private ClientesAws() {
    }

    private static boolean temEndpointLocal() {
        return ENDPOINT != null && !ENDPOINT.isBlank();
    }

    static S3Client s3() {
        S3ClientBuilder construtor = S3Client.builder().httpClient(UrlConnectionHttpClient.create());
        if (temEndpointLocal()) {
            construtor.endpointOverride(URI.create(ENDPOINT)).forcePathStyle(true);
        }
        return construtor.build();
    }

    static DynamoDbClient dynamo() {
        DynamoDbClientBuilder construtor = DynamoDbClient.builder().httpClient(UrlConnectionHttpClient.create());
        if (temEndpointLocal()) {
            construtor.endpointOverride(URI.create(ENDPOINT));
        }
        return construtor.build();
    }
}
