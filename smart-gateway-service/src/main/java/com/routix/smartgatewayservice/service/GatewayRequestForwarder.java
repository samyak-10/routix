package com.routix.smartgatewayservice.service;

import com.routix.smartgatewayservice.exception.DownstreamTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

@Service
public class GatewayRequestForwarder {

    private final RestClient.Builder restClientBuilder;
    private final HttpClient httpClient;

    public GatewayRequestForwarder(RestClient.Builder builder) {

        this.restClientBuilder = builder.clone();

        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public ResponseEntity<byte[]> forwardRequest(
            HttpMethod method,
            String targetUrl,
            HttpHeaders requestHeaders,
            byte[] requestBody,
            Integer responseTimeoutMs
    ) {

        Duration timeout = Duration.ofMillis(
                responseTimeoutMs != null && responseTimeoutMs > 0
                        ? responseTimeoutMs
                        : 30000
        );

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);

        requestFactory.setReadTimeout(timeout);

        RestClient requestClient = restClientBuilder
                .clone()
                .requestFactory(requestFactory)
                .build();

        RestClient.RequestBodySpec requestSpec = requestClient.method(method)
                .uri(targetUrl)
                .headers(headers -> headers.addAll(requestHeaders));

        if (requestBody != null && requestBody.length > 0) {
            requestSpec.body(requestBody);
        }

        try {
            return requestSpec
                    .retrieve()
                    .onStatus(
                            status -> true,
                            (request, response) -> {
                                // Preserve downstream HTTP error responses.
                            }
                    )
                    .toEntity(byte[].class);

        } catch (ResourceAccessException ex) {

            if (ex.getCause() instanceof HttpTimeoutException) {
                throw new DownstreamTimeoutException(
                        "Downstream server did not respond within the configured timeout.",
                        ex
                );
            }

            throw ex;
        }
    }
}