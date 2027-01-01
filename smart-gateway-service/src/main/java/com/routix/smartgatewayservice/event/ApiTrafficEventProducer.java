
package com.routix.smartgatewayservice.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class ApiTrafficEventProducer {

    private static final Logger logger =
            LoggerFactory.getLogger(ApiTrafficEventProducer.class);

    private final KafkaTemplate<String, ApiTrafficEvent> kafkaTemplate;

    @Value("${routix.kafka.topic.api-traffic}")
    private String topic;

    public ApiTrafficEventProducer(
            KafkaTemplate<String, ApiTrafficEvent> kafkaTemplate
    ) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(ApiTrafficEvent event) {
        try {
            kafkaTemplate.send(topic, event)
                    .whenComplete((result, exception) -> {
                        if (exception != null) {
                            logger.error(
                                    "Failed to publish API traffic event to Kafka",
                                    exception
                            );
                        }
                    });
        } catch (Exception exception) {
            logger.error(
                    "Unable to send API traffic event to Kafka",
                    exception
            );
        }
    }
}
