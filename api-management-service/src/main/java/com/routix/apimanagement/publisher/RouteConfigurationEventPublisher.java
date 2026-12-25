package com.routix.apimanagement.publisher;

import com.routix.apimanagement.event.RouteConfigurationChangedEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;

@Component
public class RouteConfigurationEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topic;

    public RouteConfigurationEventPublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${routix.kafka.topics.route-configuration-changed}") String topic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(RouteConfigurationChangedEvent event) {

        String key = event.organizationId() + ":" + event.routeId();

        String message = objectMapper.writeValueAsString(event);

        kafkaTemplate.send(topic, key, message);
    }
}