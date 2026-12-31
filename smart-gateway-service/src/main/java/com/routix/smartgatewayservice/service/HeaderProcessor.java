
package com.routix.smartgatewayservice.service;

import com.routix.smartgatewayservice.dto.model.HeaderRoute;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class HeaderProcessor {

    private static final Set<String> HOP_BY_HOP_HEADERS = Set.of(
            "Connection",
            "Keep-Alive",
            "Proxy-Authenticate",
            "Proxy-Authorization",
            "TE",
            "Trailer",
            "Transfer-Encoding",
            "Upgrade"
    );

    public HttpHeaders processRequestHeaders(
            HttpHeaders originalHeaders,
            List<HeaderRoute> headerRules
    ) {
        HttpHeaders processedHeaders = new HttpHeaders();
        processedHeaders.putAll(originalHeaders);

        if (headerRules == null) {
            return processedHeaders;
        }

        for (HeaderRoute rule : headerRules) {
            if (!"REQUEST".equalsIgnoreCase(rule.getDirection())) {
                continue;
            }

            if ("SET".equalsIgnoreCase(rule.getAction())) {
                processedHeaders.set(
                        rule.getHeaderName(),
                        rule.getHeaderValue()
                );
            }
        }

        return processedHeaders;
    }

    public HttpHeaders processResponseHeaders(
            HttpHeaders originalHeaders,
            List<HeaderRoute> headerRules
    ) {
        HttpHeaders processedHeaders = new HttpHeaders();
        processedHeaders.putAll(originalHeaders);

        if (headerRules == null) {
            return processedHeaders;
        }

        for (HeaderRoute rule : headerRules) {
            if (!"RESPONSE".equalsIgnoreCase(rule.getDirection())) {
                continue;
            }

            if ("SET".equalsIgnoreCase(rule.getAction())) {
                processedHeaders.set(
                        rule.getHeaderName(),
                        rule.getHeaderValue()
                );
            }
        }

        return processedHeaders;
    }

    public HttpHeaders filterRequestHeaders(HttpHeaders originalHeaders) {
        HttpHeaders filteredHeaders = new HttpHeaders();
        filteredHeaders.putAll(originalHeaders);

        removeHopByHopHeaders(filteredHeaders);

        filteredHeaders.remove(HttpHeaders.HOST);
        filteredHeaders.remove(HttpHeaders.CONTENT_LENGTH);

        return filteredHeaders;
    }

    public HttpHeaders filterResponseHeaders(HttpHeaders originalHeaders) {
        HttpHeaders filteredHeaders = new HttpHeaders();
        filteredHeaders.putAll(originalHeaders);

        removeHopByHopHeaders(filteredHeaders);

        return filteredHeaders;
    }

    private void removeHopByHopHeaders(HttpHeaders headers) {

        // Connection can dynamically nominate additional
        // hop-by-hop headers that must also be removed.
        List<String> connectionHeaders =
                headers.getOrEmpty(HttpHeaders.CONNECTION);

        for (String connectionValue : connectionHeaders) {
            for (String headerName : connectionValue.split(",")) {
                String trimmedName = headerName.trim();

                if (!trimmedName.isEmpty()) {
                    headers.remove(trimmedName);
                }
            }
        }

        // Remove the standard hop-by-hop headers.
        for (String headerName : HOP_BY_HOP_HEADERS) {
            headers.remove(headerName);
        }
    }
}
